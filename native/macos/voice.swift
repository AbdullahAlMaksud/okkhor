import AVFoundation
import Speech

func send(_ line: String) {
    print(line.components(separatedBy: .newlines).joined(separator: " "))
    fflush(stdout)
}

enum Failure: Error { case failed }

@available(macOS 26, *)
func transcribe(_ module: SpeechTranscriber, file: String?, stop: AsyncStream<Void>) async throws {
    let analyzer = SpeechAnalyzer(modules: [module])
    let engine = AVAudioEngine()
    let source = try file.map { try AVAudioFile(forReading: URL(fileURLWithPath: $0)) }
    if source == nil, !(await AVCaptureDevice.requestAccess(for: .audio)) {
        return send("error microphone")
    }
    let format = source?.processingFormat ?? engine.inputNode.outputFormat(forBus: 0)
    guard format.sampleRate > 0, format.channelCount > 0,
          let target = await SpeechAnalyzer.bestAvailableAudioFormat(compatibleWith: [module]),
          let converter = AVAudioConverter(from: format, to: target) else { throw Failure.failed }
    converter.primeMethod = .none
    let (input, feed) = AsyncStream<AnalyzerInput>.makeStream()
    try await analyzer.start(inputSequence: input)
    let results = Task {
        var text = ""
        for try await result in module.results {
            let draft = text + String(result.text.characters)
            if result.isFinal { text = draft }
            send("draft " + draft)
        }
        return text
    }

    func convert(_ buffer: AVAudioPCMBuffer) throws {
        let frames = ceil(Double(buffer.frameLength) * target.sampleRate / format.sampleRate)
        guard let output = AVAudioPCMBuffer(pcmFormat: target,
            frameCapacity: AVAudioFrameCount(frames) + 32) else { throw Failure.failed }
        var supplied = false
        let status = converter.convert(to: output, error: nil) { _, state in
            if supplied {
                state.pointee = .noDataNow
                return nil
            }
            supplied = true
            state.pointee = .haveData
            return buffer
        }
        if status == .error { throw Failure.failed }
        if output.frameLength > 0 { feed.yield(AnalyzerInput(buffer: output)) }
    }

    if let source {
        guard let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: 4096)
            else { throw Failure.failed }
        while source.framePosition < source.length {
            try source.read(into: buffer)
            if buffer.frameLength == 0 { break }
            try convert(buffer)
        }
    } else {
        let node = engine.inputNode
        node.installTap(onBus: 0, bufferSize: 2048, format: format) { buffer, _ in
            do { try convert(buffer) }
            catch { send("error failed"); _exit(1) }
        }
        try engine.start()
        send("listening")
        let timer = Task {
            try await Task.sleep(for: .seconds(60))
            stopInput.finish()
        }
        for await _ in stop { break }
        timer.cancel()
        engine.stop()
        node.removeTap(onBus: 0)
    }
    feed.finish()
    try await analyzer.finalizeAndFinishThroughEndOfInput()
    send("final " + (try await results.value))
}

@available(macOS 26, *)
func run(_ args: [String]) async throws {
    let status = args == ["--status"]
    guard SpeechTranscriber.isAvailable,
          let locale = await SpeechTranscriber.supportedLocale(equivalentTo: Locale(identifier: "bn-BD"))
        else { return send(status ? "unsupported" : "error unsupported") }
    let module = SpeechTranscriber(locale: locale, transcriptionOptions: [],
                                   reportingOptions: [.volatileResults], attributeOptions: [])
    let state = await AssetInventory.status(forModules: [module])
    if state == .unsupported { return send(status ? "unsupported" : "error unsupported") }
    if status { return send(state == .installed ? "ready" : "download") }
    if args == ["--install"] {
        send("progress 0")
        if let request = try await AssetInventory.assetInstallationRequest(supporting: [module]) {
            let observation = request.progress.observe(\.fractionCompleted) { progress, _ in
                send("progress \(max(0, min(100, Int(progress.fractionCompleted * 100))))")
            }
            try await request.downloadAndInstall()
            observation.invalidate()
        }
        return send("progress 100")
    }
    guard state == .installed else { return send("error download") }
    guard args.isEmpty || (args.count == 2 && args.first == "--file") else { throw Failure.failed }
    try await transcribe(module, file: args.last, stop: commands)
}

let args = Array(CommandLine.arguments.dropFirst())
let (commands, stopInput) = AsyncStream<Void>.makeStream()
var info = stat()
if args.isEmpty || (fstat(0, &info) == 0 && info.st_mode & S_IFMT == S_IFIFO) {
    DispatchQueue.global().async {
        while let line = readLine() {
            if line == "stop" { stopInput.finish() }
        }
        _exit(0)
    }
}
if #available(macOS 26, *) {
    do { try await run(args) }
    catch { send(args == ["--status"] ? "unsupported" : "error failed") }
} else {
    send(args == ["--status"] ? "unsupported" : "error unsupported")
}

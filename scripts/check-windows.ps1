# Exercise the keyboard packages and optional voice bundle on a disposable Windows runner only.
$ErrorActionPreference = 'Stop'
if ($env:GITHUB_ACTIONS -ne 'true') { throw 'Requires a clean Actions runner' }
$dir = "$env:LOCALAPPDATA\Programs\Okkhor"
if (Test-Path $dir) { throw 'Expected a fresh Windows profile' }
function Run-Package([string]$file, [string]$argument) {
    $p = Start-Process -FilePath $file -ArgumentList $argument -Wait -PassThru
    if ($p.ExitCode -ne 0) { throw "$file returned $($p.ExitCode)" }
}
Run-Package '.\build\Okkhor-Portable-x64.exe' '/CHECK'
if (Test-Path $dir) { throw 'Portable created a persistent installation' }
Run-Package '.\build\Okkhor-Setup-x64.exe' '/S'
Set-Content "$dir\keep.txt" 'user file'
Set-Content "$dir\notices\keep.txt" 'user file'
if ((Test-Path "$dir\whisper") -or (Test-Path "$dir\OkkhorVoice.exe")) {throw 'Voice files in core'}
# Simulate an upgrade from the old bundled runtime.
New-Item "$dir\whisper" -ItemType Directory | Out-Null
Set-Content "$dir\whisper\keep.dll" 'user file'
Set-Content "$dir\whisper\whisper-cli.exe" 'legacy'
Set-Content "$dir\notices\whisper.cpp.txt" 'legacy'
Run-Package '.\build\Okkhor-Setup-x64.exe' '/S'
Run-Package "$dir\Okkhor.exe" '--check-package'
if (Test-Path "$dir\whisper\whisper-cli.exe") { throw 'Stale voice runtime' }
$folder = Join-Path $env:RUNNER_TEMP 'OkkhorFolderTest'
Expand-Archive -LiteralPath .\build\Okkhor-Folder-x64.zip -DestinationPath $folder
Run-Package "$folder\Okkhor\Okkhor.exe" '--check-package'
if (Test-Path "$folder\Okkhor\whisper") {throw 'Voice files in ZIP'}
$voice = "$env:LOCALAPPDATA\Okkhor\voice-v1"
$voiceKey = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\OkkhorVoice'
if (Test-Path $voice) {throw 'Expected a clean voice install'}
Run-Package .\build\Okkhor-Voice-x64.exe '/S'
Run-Package "$voice\OkkhorVoice.exe" '--check-package'
Run-Package "$dir\Okkhor.exe" '--check-voice'
Run-Package "$folder\Okkhor\Okkhor.exe" '--check-voice'
Set-Content "$voice\whisper\keep.txt" 'user file'
Run-Package .\build\Okkhor-Voice-x64.exe '/S'
if ((Get-ItemProperty $voiceKey).InstallLocation -ne $voice) {throw 'Voice registration failed'}
foreach ($file in 'OkkhorVoice.exe','whisper\whisper-cli.exe','whisper\ggml-base.dll','whisper\ggml.dll','whisper\ggml-cpu.dll','whisper\whisper.dll','whisper\SDL2.dll'){
    if ((Get-FileHash "$voice\$file").Hash -ne (Get-FileHash "build\$file").Hash){throw "Voice mismatch $file"}
}
Run-Package "$voice\Uninstall.exe" '/S'
if ((Test-Path $voiceKey) -or (Test-Path "$voice\OkkhorVoice.exe") -or (Get-Content "$voice\whisper\keep.txt") -ne 'user file') {throw 'Voice uninstall failed'}
Run-Package "$dir\Okkhor.exe" '--check-package'
foreach ($file in 'Okkhor.exe','OkkhorPhonetic.exe','WebView2Loader.dll') {
    if ((Get-FileHash "$dir\$file").Hash -ne (Get-FileHash "build\$file").Hash) { throw "$file mismatch" }
}
$shortcut = Join-Path ([Environment]::GetFolderPath('Programs')) 'Okkhor.lnk'
$key = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\Okkhor'
if (!(Test-Path $shortcut) -or !(Test-Path $key) -or (Get-ItemProperty $key).InstallLocation -ne $dir) {
    throw 'Missing installer registration'
}
Run-Package "$dir\Uninstall.exe" '/S'
if ((Test-Path "$dir\Okkhor.exe") -or (Test-Path $shortcut) -or (Test-Path $key)) {
    throw 'Uninstall verification failed'
}
foreach ($file in 'keep.txt','notices\keep.txt','whisper\keep.dll') {
    if ((Get-Content "$dir\$file") -ne 'user file') { throw "Uninstall removed $file" }
}

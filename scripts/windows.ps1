# Run with PowerShell 7, Node 22+, GNU Rust, and LLVM-MinGW on PATH.
param([switch]$TestUI,[switch]$Cuda)
$ErrorActionPreference='Stop'
Set-Location (Join-Path $PSScriptRoot '..')
$tools=Join-Path $env:LOCALAPPDATA 'OkkhorBuild'
New-Item -ItemType Directory -Force $tools | Out-Null
if(Test-Path "$tools\cargo\bin\cargo.exe"){
    $env:RUSTUP_HOME="$tools\rustup"
    $env:CARGO_HOME="$tools\cargo"
    $llvm=(Get-ChildItem $tools -Directory -Filter 'llvm-mingw*' | Select-Object -First 1).FullName
    $env:PATH="$tools\cargo\bin;$llvm\bin;$env:PATH"
}
$env:CARGO_TARGET_DIR="$tools\target"
$env:RUSTFLAGS="-C link-self-contained=yes -C linker=rust-lld -C linker-flavor=ld.lld"
function Assert-BuildResult { if ($LASTEXITCODE) { throw "Build failed with code $LASTEXITCODE" } }
if(!(Test-Path node_modules)){npm.cmd ci;Assert-BuildResult}
npm.cmd run build
Assert-BuildResult
cargo test --release --locked --workspace
Assert-BuildResult
if($TestUI){
    if(Get-Process Okkhor -ErrorAction SilentlyContinue){throw "Exit Okkhor from the system tray before running tests."}
    cargo build --release --locked -p okkhor-desktop --features smoke
    Assert-BuildResult
    $test=Start-Process -FilePath "$tools\target\release\okkhor-desktop.exe" -PassThru
    if(!$test.WaitForExit(60000) -or $test.ExitCode -ne 0){throw "WebView smoke test failed"}
    Write-Output "WebView smoke test passed"
}
cargo build --release --locked --workspace
Assert-BuildResult
& "$PSScriptRoot\phonetic.ps1"
Copy-Item "$tools\target\release\okkhor-desktop.exe" build\Okkhor.exe
Copy-Item "$tools\target\release\okkhor-voice.exe" build\OkkhorVoice.exe
Copy-Item "$tools\target\release\WebView2Loader.dll" build
New-Item -ItemType Directory -Force build\notices | Out-Null
Copy-Item node_modules\react\LICENSE build\notices\react.txt
Copy-Item node_modules\lucide-react\LICENSE build\notices\lucide.txt
Copy-Item engine\LICENSE-jatiya.txt build\notices\jatiya.txt
Copy-Item engine\tests\LICENSE-okkhor.txt build\notices\okkhor.txt
Copy-Item node_modules\@fontsource-variable\noto-serif-bengali\LICENSE build\notices\noto.txt
Copy-Item node_modules\@fontsource-variable\noto-serif\LICENSE build\notices\noto-serif.txt
Copy-Item ingit\data\LICENSE-upodesh.txt build\notices\upodesh.txt
curl.exe -fsSL https://raw.githubusercontent.com/ggml-org/whisper.cpp/v1.8.2/LICENSE -o build\notices\whisper.cpp.txt
Assert-BuildResult
function Install-WhisperRuntime([string]$name,[string]$sha,[string]$destination){
    $path=Join-Path $tools "$name.zip"
    if(!(Test-Path $path) -or (Get-FileHash $path).Hash -ne $sha){
        curl.exe -fLsS --retry 2 "https://github.com/ggml-org/whisper.cpp/releases/download/v1.8.2/$name.zip" -o $path
        Assert-BuildResult
    }
    if((Get-FileHash $path).Hash -ne $sha){throw "Whisper archive digest mismatch"}
    $dir=Join-Path $tools $name
    New-Item -ItemType Directory -Force $dir,$destination | Out-Null
    tar.exe -xf $path -C $dir
    Assert-BuildResult
    Copy-Item "$dir\Release\*.dll","$dir\Release\whisper-cli.exe" $destination
}
Install-WhisperRuntime 'whisper-bin-x64' 'B1514EBC099765E39FA37EB780B92A140A94C86BB0B3B3D98226B38825979732' 'build\whisper'
if($Cuda){
    Install-WhisperRuntime 'whisper-cublas-12.4.0-bin-x64' '54A3C012E6C567E2E8BED874CDF49C55F018EC8D90BB5D5271568AA573291B2D' "$env:LOCALAPPDATA\Okkhor\cuda"
}
& "$PSScriptRoot\portable.ps1"
& "$PSScriptRoot\windows-folder.ps1"

param([string]$Target=$env:CARGO_TARGET_DIR,[string]$OutDir='build')
$ErrorActionPreference='Stop'
if(!$Target){$Target='target'}
New-Item -ItemType Directory -Force $OutDir | Out-Null
$libs=@("$Target\release\libokkhor_engine.a",'-lole32','-loleaut32','-luuid','-lgdi32','-luserenv','-lws2_32','-lntdll','-lbcrypt','-ladvapi32','-lshell32','-lsynchronization','-luser32')
& g++ -std=c++17 -O2 -static native/windows/phonetic_test.cpp @libs -o "$Target\release\phonetic-test.exe"
if($LASTEXITCODE){throw 'Phonetic test build failed'}
& "$Target\release\phonetic-test.exe"
if($LASTEXITCODE){throw 'Phonetic test failed'}
& g++ -std=c++17 -O2 -static -s -mwindows -municode native/windows/phonetic.cpp @libs -o "$OutDir\OkkhorPhonetic.exe"
if($LASTEXITCODE){throw 'Phonetic input build failed'}

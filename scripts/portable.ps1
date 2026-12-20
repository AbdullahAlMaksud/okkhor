# Both launchers embed the same release binaries. No local settings or models.
$ErrorActionPreference='Stop'
Set-Location (Join-Path $PSScriptRoot '..')
$nsis = Join-Path $env:ProgramFiles 'NSIS\makensis.exe'
if (!(Test-Path $nsis)) { $nsis = Join-Path ([Environment]::GetFolderPath('ProgramFilesX86')) 'NSIS\makensis.exe' }
if (!(Test-Path $nsis)) { $nsis = (Get-Command makensis.exe).Source }
$version = (Get-Content package.json -Raw | ConvertFrom-Json).version
node scripts/windows-art.mjs
if ($LASTEXITCODE) { throw "Could not render the Windows setup artwork" }
foreach ($mode in 'Portable','Setup','Voice') {
    $script = if ($mode -eq 'Voice') { 'native/windows/voice.nsi' } else { 'native/windows/package.nsi' }
    & $nsis /V2 "/DVERSION=$version" "/D$mode" $script
    if ($LASTEXITCODE) { throw "NSIS $mode failed" }
    Get-FileHash "build\Okkhor-$mode-x64.exe"
}

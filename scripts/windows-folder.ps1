# Build a one-time extraction alternative from the same explicit NSIS payload.
# Run after scripts/windows.ps1 with PowerShell 7.
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$build = Join-Path $root 'build'
$archive = Join-Path $build 'Okkhor-Folder-x64.zip'
$version = (Get-Content "$root/package.json" -Raw | ConvertFrom-Json).version
$files = foreach ($line in Get-Content "$root/native/windows/package.nsi") {
    if ($line -match '^\s*!insertmacro \$\{action\} "([^"]*)" "([^"]+)"$') {
        ($Matches[1] + $Matches[2]).Replace('\', '/')
    }
}
foreach ($name in 'Okkhor.exe','OkkhorPhonetic.exe','WebView2Loader.dll','notices/jatiya.txt') {
    if ($name -notin $files) { throw "Missing payload item $name" }
}
foreach ($name in $files) {
    if ($name -notmatch '^(?:notices/)?[\w.+-]+\.(?:exe|dll|txt)$' -or
        !(Test-Path -LiteralPath (Join-Path $build $name) -PathType Leaf)) {
        throw "Unexpected or missing payload item $name"
    }
}
$zip = [IO.Compression.ZipFile]::Open($archive + '.partial', 'Create')
try {
    foreach ($name in $files) {
        [void][IO.Compression.ZipFileExtensions]::CreateEntryFromFile(
            $zip, (Join-Path $build $name), "Okkhor/$name", 'Optimal')
    }
    $writer = [IO.StreamWriter]::new($zip.CreateEntry('Okkhor/README.txt').Open(), [Text.UTF8Encoding]::new($true))
    try {
        $writer.WriteLine(@"
অক্ষর $version • Windows x64

সব ফাইল একসঙ্গে Extract All দিয়ে খুলুন। খাতায় লেখা থাকলে সংরক্ষণ করে ট্রে থেকে পুরোনো অক্ষর বন্ধ করুন।
খাতা খুলতে Okkhor.exe চালান। WebView2 Runtime লাগবে।
শুধু ট্রেতে চালু করতে এই ফোল্ডারে PowerShell থেকে চালান
.\Okkhor.exe --portable --hidden

ভয়েস টাইপিংয়ের জন্য আলাদা Okkhor-Voice-x64.exe ইনস্টল করুন।
লেখার খাতায় লেআউটের পাশের কী-ম্যাপ বোতাম থেকে জাতীয় বেছে নিন।
সেটিংস ও ব্যক্তিগত অভিধান Windows প্রোফাইলে থাকে। ফোল্ডার সরানোর আগে ট্রে থেকে অ্যাপ বন্ধ করুন।
"@)
    } finally { $writer.Dispose() }
} finally { $zip.Dispose() }
Move-Item -LiteralPath ($archive + '.partial') -Destination $archive -Force
Get-FileHash -LiteralPath $archive

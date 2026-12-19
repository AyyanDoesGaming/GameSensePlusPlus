param([Parameter(Mandatory=$true)][string]$Package)
$ErrorActionPreference='Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$source=(Resolve-Path -LiteralPath $Package).Path
if ((Split-Path $source -Leaf) -ne "GameSense++" -or !(Test-Path -LiteralPath "$source\Readme-Windows.txt")) {throw "Expected a fresh portable GameSense++ folder from Build.ps1."}
if (!(Split-Path $source -Parent).StartsWith((Join-Path $PWD "build\portable-"),[System.StringComparison]::OrdinalIgnoreCase)) {throw "Only package a clean build."}
$dest=Split-Path $source -Parent
$zip=Join-Path $dest 'GameSensePlusPlus-Windows-x64.zip'
$test=Join-Path $dest 'Unpacked test'
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::CreateFromDirectory($source,$zip,[IO.Compression.CompressionLevel]::Optimal,$true)
[IO.Compression.ZipFile]::ExtractToDirectory($zip,$test)
$unpacked=Join-Path $test 'GameSense++'
foreach($f in Get-ChildItem -LiteralPath $source -Recurse -File) {
    $copy=Join-Path $unpacked $f.FullName.Substring($source.Length+1)
    if((Get-FileHash -LiteralPath $f.FullName).Hash -ne (Get-FileHash -LiteralPath $copy).Hash){throw "Extracted file differs from source."}
}
$p=Start-Process -FilePath "$unpacked\GameSense++.exe" -WorkingDirectory $unpacked -ArgumentList '--package-check' -WindowStyle Hidden -PassThru
if(!$p.WaitForExit(25000) -or $p.ExitCode -ne 0){throw "Packaged app failed to start or render skins."}
Get-FileHash -LiteralPath $zip | Format-List Path,Hash

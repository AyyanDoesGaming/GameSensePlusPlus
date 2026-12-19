param(
    [Parameter(Mandatory=$true)][string]$Msi,
    [string]$OutputDirectory
)
# Compile a standalone Windows launcher around our per-user MSI. Test extraction
# only. No installation or network access is needed to build the wrapper.
$ErrorActionPreference = 'Stop'
$package = Get-Item -LiteralPath $Msi
if ($package.Name -ne 'GameSensePlusPlus-Setup-x64.msi') { throw 'Expected the GameSense++ Windows MSI from Installer.ps1.' }
if (!$OutputDirectory) { $OutputDirectory = $package.DirectoryName }
$out = (New-Item -ItemType Directory -Path $OutputDirectory -Force).FullName
$stage = Join-Path "$PSScriptRoot\..\build\tools\setup" ([Guid]::NewGuid().ToString('N'))
$stage = (New-Item -ItemType Directory -Path $stage -Force).FullName
$exe = Join-Path $stage 'GameSensePlusPlus-Setup-x64.exe'
$icon = (Resolve-Path -LiteralPath "$PSScriptRoot\..\src\main\resources\icon.ico").Path
$expected = (Get-FileHash -LiteralPath $package.FullName -Algorithm SHA256).Hash
Set-Content -LiteralPath "$stage\sha256.txt" -Encoding Ascii -Value $expected
& "$env:windir\Microsoft.NET\Framework64\v4.0.30319\csc.exe" /nologo /target:winexe /platform:x64 /optimize+ /r:System.Windows.Forms.dll "/win32icon:$icon" "/resource:$($package.FullName),installer.msi" "/resource:$stage\sha256.txt,sha256.txt" "/out:$exe" "$PSScriptRoot\Setup.cs"
if ($LASTEXITCODE) { throw 'Setup launcher compilation failed.' }
$check = Start-Process -FilePath $exe -ArgumentList @('--extract',('"' + $stage + '"')) -WindowStyle Hidden -Wait -PassThru
if ($check.ExitCode) { throw "Setup extraction failed with code $($check.ExitCode)." }
$extracted = Join-Path $stage $package.Name
if ((Get-FileHash -LiteralPath $extracted -Algorithm SHA256).Hash -ne $expected) { throw 'Extracted MSI differs from the source.' }
$release = Join-Path $out 'GameSensePlusPlus-Setup-x64.exe'
Copy-Item -LiteralPath $exe -Destination $release -Force
if ((Get-FileHash -LiteralPath $exe).Hash -ne (Get-FileHash -LiteralPath $release).Hash) { throw 'Release executable copy failed verification.' }
Remove-Item -LiteralPath $extracted,$exe,"$stage\sha256.txt"
Remove-Item -LiteralPath $stage
Write-Output $release

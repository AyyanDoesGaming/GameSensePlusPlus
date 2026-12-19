param(
    [Parameter(Mandatory=$true)][string]$Package,
    [string]$Version = '2.1.0'
)
# Build a per-user MSI from the release folder. Never read the user's live
# settings, modify the portable copy, or run the resulting installer.
$ErrorActionPreference = 'Stop'
if (![IO.Path]::IsPathRooted($Package)) { throw 'Package must be an absolute path.' }
$root = (Get-Item -LiteralPath $Package).FullName.TrimEnd('\')
$out = Join-Path (Split-Path -Parent $root) 'GameSensePlusPlus-Setup-x64.msi'
$icon = (Resolve-Path -LiteralPath "$PSScriptRoot\..\src\main\resources\icon.ico").Path
if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw 'Use a three-part MSI version.' }
foreach ($required in 'GameSense++.exe','app\GameSense++.cfg','runtime\bin\server\jvm.dll','voice\Voice.exe','SpotifySession.exe','AudioMeter.exe','LICENSE') {
    if (!(Test-Path -LiteralPath "$root\$required" -PathType Leaf)) { throw "Missing $required" }
}
$work = Join-Path $PSScriptRoot '..\build\tools\msi'
New-Item -Path $work -ItemType Directory -Force | Out-Null
$work = (Resolve-Path -LiteralPath $work).Path
$zip = "$work\wix3141.zip"
if (!(Test-Path -LiteralPath $zip)) {
    Invoke-WebRequest 'https://api.nuget.org/v3-flatcontainer/wix/3.14.1/wix.3.14.1.nupkg' -OutFile $zip -UseBasicParsing
}
if ((Get-FileHash -LiteralPath $zip -Algorithm SHA256).Hash -ne '15D50463C73DCE31FBEA5440AC33AF47E92D54D4188166D207E9E39577B8FE0F') {
    throw 'WiX 3.14.1 package checksum mismatch.'
}
$stage = Join-Path $work ([Guid]::NewGuid().ToString('N'))
Expand-Archive -LiteralPath $zip -DestinationPath $stage
$tools = "$stage\tools"
function Escape-WixText([string]$Value) {
    return [Security.SecurityElement]::Escape($Value).Replace('$','$$')
}
function Get-ComponentHash([string]$Relative) {
    $sha = [Security.Cryptography.SHA256]::Create()
    try {
        $bytes = $sha.ComputeHash([Text.Encoding]::UTF8.GetBytes("GameSense++/x64/" + $Relative.ToLowerInvariant()))
        return [BitConverter]::ToString($bytes,0,16).Replace('-','')
    } finally { $sha.Dispose() }
}
$registry = 'Software\GameSensePlusPlus\Installer'
function Write-WixFolder([string]$Folder,[string]$DirId) {
    $relative = $Folder.Substring($root.Length)
    $hash = Get-ComponentHash $relative
    $guid = ([Guid]::ParseExact($hash,'N')).ToString('D')
    $items = @(Get-ChildItem -LiteralPath $Folder -Force | Sort-Object Name)
    if ($items | Where-Object { $_.Attributes -band [IO.FileAttributes]::ReparsePoint }) {
        throw 'Reparse points are not permitted in a release package.'
    }
    # A per-user registry key path keeps each component in the current user context.
    "<Component Id='C$hash' Guid='$guid' Win64='yes'>"
    "<RegistryValue Root='HKCU' Key='$registry' Name='$hash' Type='integer' Value='1' KeyPath='yes'/>"
    "<RemoveFolder Id='Remove$hash' On='uninstall'/>"
    if ($DirId -eq 'INSTALLDIR') {
        foreach ($location in 'DesktopFolder','ProgramMenuFolder') {
            "<Shortcut Id='Shortcut$location' Directory='$location' Name='GameSense++' Target='[INSTALLDIR]GameSense++.exe' Arguments='--panel' WorkingDirectory='INSTALLDIR' Icon='Player.ico'/>"
        }
    }
    foreach ($file in $items | Where-Object {!$_.PSIsContainer}) {
        $fileId = Get-ComponentHash ($file.FullName.Substring($root.Length))
        "<File Id='F$fileId' Name='$(Escape-WixText $file.Name)' Source='$(Escape-WixText $file.FullName)'/>"
    }
    '</Component>'
    foreach ($child in $items | Where-Object {$_.PSIsContainer}) {
        $id = 'D' + (Get-ComponentHash ($child.FullName.Substring($root.Length)))
        "<Directory Id='$id' Name='$(Escape-WixText $child.Name)'>"
        Write-WixFolder $child.FullName $id
        '</Directory>'
    }
}
$tree = (Write-WixFolder $root 'INSTALLDIR') -join [Environment]::NewLine
$refs = ([regex]::Matches($tree,"<Component Id='(\w+)'") | ForEach-Object { "<ComponentRef Id='$($_.Groups[1].Value)'/>" }) -join "`n"
$xml = @"
<?xml version="1.0" encoding="UTF-8"?>
<Wix xmlns="http://schemas.microsoft.com/wix/2006/wi">
  <Product Name="GameSense++" Id="*" Language="1033" Version="$Version" Manufacturer="GameSense++ contributors" UpgradeCode="6EFB5B72-0D5B-4D6D-AEFF-B82A8A44AB70">
    <Package InstallerVersion="500" InstallScope="perUser" InstallPrivileges="limited" Compressed="yes"/>
    <MajorUpgrade DowngradeErrorMessage="A newer GameSense++ is already installed."/>
    <MediaTemplate EmbedCab="yes" CompressionLevel="medium"/>
    <Icon Id="Player.ico" SourceFile="$(Escape-WixText $icon)"/>
    <Property Id="ARPPRODUCTICON" Value="Player.ico"/>
    <Property Id="MSIDISABLERMRESTART" Value="1"/>
    <Directory Id="TARGETDIR" Name="SourceDir">
      <Directory Id="DesktopFolder"/>
      <Directory Id="ProgramMenuFolder"/>
      <Directory Id="LocalAppDataFolder">
          <Directory Id="INSTALLDIR" Name="GameSense++">
            $tree
          </Directory>
      </Directory>
    </Directory>
    <Feature Id="Player" Title="GameSense++" Level="1">$refs</Feature>
    <CustomAction Id="CleanupOwnedStartup" FileKey="F$(Get-ComponentHash '\voice\Voice.exe')" ExeCommand="--startup-clean" Execute="deferred" Return="ignore" Impersonate="yes" />
    <InstallExecuteSequence>
        <Custom Action="CleanupOwnedStartup" Before="RemoveFiles">REMOVE="ALL" AND NOT UPGRADINGPRODUCTCODE</Custom>
    </InstallExecuteSequence>
    <UIRef Id="WixUI_Minimal"/>
    <WixVariable Id="WixUILicenseRtf" Value="$(Escape-WixText "$stage\license.rtf")"/>
  </Product>
</Wix>
"@
$license = (Get-Content -LiteralPath "$root\LICENSE" -Raw).Replace('\','\\').Replace('{','\{').Replace('}','\}') -replace '\r?\n','\par '
$rtf = '{\rtf1\ansi\deff0{\fonttbl{\f0 Segoe UI;}}\f0\fs20 Please exit GameSense++ in the system tray before updating or uninstalling. Turn off Windows startup under Profiles before uninstalling. Settings, cached lyrics and personal files are retained.\par\par ' + $license + '}'
[IO.File]::WriteAllText("$stage\license.rtf",$rtf,[Text.Encoding]::ASCII)
[IO.File]::WriteAllText("$stage\setup.wxs",$xml,[Text.Encoding]::UTF8)
& "$tools\candle.exe" -nologo -arch x64 -out "$stage\setup.wixobj" "$stage\setup.wxs"
if ($LASTEXITCODE) { throw 'WiX compilation failed.' }
& "$tools\light.exe" -nologo -ext "$tools\WixUIExtension.dll" -spdb -out "$stage\setup.msi" "$stage\setup.wixobj"
if ($LASTEXITCODE) { throw 'WiX linking failed.' }
Copy-Item -LiteralPath "$stage\setup.msi" -Destination $out -Force
Write-Output $out

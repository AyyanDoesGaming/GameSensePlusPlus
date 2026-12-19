$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$zip = 'build/tools/webview.zip'
New-Item -ItemType Directory -Force -Path build/tools/voice | Out-Null
if (!(Test-Path $zip)) {
    Invoke-WebRequest https://api.nuget.org/v3-flatcontainer/microsoft.web.webview2/1.0.4402.50/microsoft.web.webview2.1.0.4402.50.nupkg -OutFile $zip -UseBasicParsing
}
if ((Get-FileHash $zip).Hash -ne 'CE932A5FC2E49A050839434EEC3D31F8FF0B7CB8E2FFCC79CB541B256F4B1F2B') { throw 'WebView2 SDK checksum mismatch' }
Expand-Archive -LiteralPath $zip -DestinationPath build/tools/wv -Force
$lib = 'build/tools/wv/lib/net462/Microsoft.Web.WebView2'
Copy-Item "$lib.Core.dll","$lib.WinForms.dll",build/tools/wv/runtimes/win-x64/native/WebView2Loader.dll,windows/Voice.js,build/tools/wv/NOTICE.txt,build/tools/wv/LICENSE.txt build/tools/voice
& "$env:windir\Microsoft.NET\Framework64\v4.0.30319\csc.exe" /nologo /platform:x64 /out:build\tools\voice\Voice.exe "/r:$lib.Core.dll" "/r:$lib.WinForms.dll" windows\Voice.cs
if ($LASTEXITCODE) { throw 'Voice helper compilation failed' }

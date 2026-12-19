$ErrorActionPreference = "Stop"
Set-Location (Split-Path -Parent $PSScriptRoot)
$fx = "$env:windir\Microsoft.NET\Framework64\v4.0.30319"
$win = "$env:windir\System32\WinMetadata"
New-Item -ItemType Directory -Force -Path build\tools | Out-Null
$package = "build\tools\NAudio.zip"
if (!(Test-Path $package)) {
    Invoke-WebRequest "https://api.nuget.org/v3-flatcontainer/naudio/1.10.0/naudio.1.10.0.nupkg" -OutFile $package -UseBasicParsing
}
if ((Get-FileHash $package).Hash -ne "E4A80EED41DAD794695F9C114432DE4667D20BDFA80825AA94D159708CF29217") {
    throw "NAudio package checksum mismatch"
}
Expand-Archive -LiteralPath $package -DestinationPath build\tools\naudio -Force
Copy-Item build\tools\naudio\lib\net35\NAudio.dll build\tools -Force
& "$fx\csc.exe" /nologo /main:SpotifySession /r:build\tools\NAudio.dll /out:build\tools\SpotifySession.exe "/r:$fx\System.Runtime.dll" "/r:$fx\System.Runtime.InteropServices.WindowsRuntime.dll" "/r:$fx\System.Runtime.WindowsRuntime.dll" "/r:$win\Windows.Foundation.winmd" "/r:$win\Windows.Media.winmd" "/r:$win\Windows.Storage.winmd" /r:System.Drawing.dll windows\SpotifySession.cs windows\AudioMeter.cs
if ($LASTEXITCODE) { throw "Spotify helper compilation failed" }
& "$fx\csc.exe" /nologo /out:build\tools\AudioMeter.exe /r:build\tools\NAudio.dll windows\AudioMeter.cs
if ($LASTEXITCODE) { throw "Audio helper compilation failed" }
& .\windows\BuildVoice.ps1
.\gradlew.bat test installDist
if ($LASTEXITCODE) { throw "Gradle build failed" }
$dest = "build\portable-" + (Get-Date -Format yyyyMMdd-HHmmss)
jpackage.exe --type app-image --name GameSense++ --dest $dest --input build\install\gamesense-essentials\lib --main-jar gamesense-essentials-2.0.0.jar --main-class eu.tricht.gamesense.MainKt --icon src\main\resources\icon.ico --java-options "-Djava.locale.providers=HOST,CLDR" --java-options "-Xms12m" --java-options "-Xmx160m" --java-options "-XX:+UseSerialGC" --java-options "-XX:TieredStopAtLevel=1" --java-options "-XX:ActiveProcessorCount=2" --java-options "-XX:MinHeapFreeRatio=15" --java-options "-XX:MaxHeapFreeRatio=35" --add-modules java.desktop,java.logging,java.datatransfer,jdk.localedata,jdk.httpserver,jdk.crypto.ec,jdk.unsupported,java.sql,java.naming,java.management,java.net.http
if ($LASTEXITCODE) { throw "Packaging failed" }
Copy-Item build\tools\SpotifySession.exe "$dest\GameSense++"
Copy-Item build\tools\AudioMeter.exe,build\tools\NAudio.dll,windows\NAudio-license.txt "$dest\GameSense++"
Copy-Item src\main\resources\jacob-1.18-x64.dll "$dest\GameSense++\runtime\bin"
Copy-Item LICENSE "$dest\GameSense++"
New-Item -ItemType Directory -Path "$dest\GameSense++\voice","$dest\GameSense++\extension" | Out-Null
foreach ($file in @("Voice.exe","Voice.js","Microsoft.Web.WebView2.Core.dll","Microsoft.Web.WebView2.WinForms.dll","WebView2Loader.dll","LICENSE.txt","NOTICE.txt")) {
    Copy-Item -LiteralPath "build\tools\voice\$file" -Destination "$dest\GameSense++\voice"
}
Copy-Item extension\manifest.json,extension\worker.js,extension\tracker.js "$dest\GameSense++\extension"
Copy-Item windows\Readme-Windows.txt "$dest\GameSense++"
Copy-Item windows\notices "$dest\GameSense++" -Recurse
Write-Output (Resolve-Path "$dest\GameSense++\GameSense++.exe").Path


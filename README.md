<div align="center">

![GameSense++ • Music, OLED and Voice](docs/banner.png)

[![Download the GameSense++ installer for Windows x64](docs/download.png)](https://github.com/AyyanDoesGaming/GameSensePlusPlus/releases/latest/download/GameSensePlusPlus-Setup-x64.exe)

**[Portable ZIP](https://github.com/AyyanDoesGaming/GameSensePlusPlus/releases/latest/download/GameSensePlusPlus-Windows-x64.zip)  ·  [All releases](https://github.com/AyyanDoesGaming/GameSensePlusPlus/releases)  ·  [Setup guide](windows/Readme-Windows.txt)  ·  [Report a bug](https://github.com/AyyanDoesGaming/GameSensePlusPlus/issues)**

</div>

## Press play

GameSense++ is a retro Windows mini player for Spotify. Follow a song word by word, see who’s speaking in Discord, or send lyrics and audio bars to your SteelSeries OLED. The desktop player works independently of the OLED.

1. Exit older copies from the system tray. Run **GameSensePlusPlus-Setup-x64.exe** and launch **GameSense++** from Start. The installer includes Java and is unsigned.
2. Start Spotify desktop. Choose a skin in the setup wizard and enable lyrics if you want them.
3. Open **Mini player**. Hold **Skin** for the gallery, click **Lyrics** to expand, and use the lightning bolt to pin the player. Double-click the title bar for compact mode.

## Choose your player

| Vampire | Retro Terminal |
| :---: | :---: |
| ![Silver bat and red karaoke display](docs/vampire.png) | ![Beige CRT player with lime lyrics](docs/terminal.png) |
| **Midnight Aquarium** | **Old School Hip-Hop** |
| ![Aquarium skin](docs/aquarium.png) | ![Turntable and speakers](docs/hiphop.png) |

The gallery includes 16 animated skins. Screenshots use sample playback, lyrics and voice participants.

## Inside the Tools tab

| Open | What you can do |
| --- | --- |
| **Skin Studio** | Pick colors, type, borders, animation speed and speaking rings. Share a small `.gsppskin` file with a friend. |
| **Music settings** | Adjust synchronization by song. Assign skins to artists and genres, or tag an artist yourself. |
| **Spotify queue** | Read upcoming tracks with your own Spotify Web API client ID. The [setup guide](windows/Readme-Windows.txt) lists the callback address. Regular playback needs no API setup. |
| **Games and hardware** | Assign a profile to a game executable. GameSense++ restores your previous settings on exit. Optional OLED sensors include CPU load and supported NVIDIA readings. Extra temperatures and FPS need local sensor sources. |
| **Setup wizard** | Revisit the first-run choices without resetting your profiles. |
| **Updates** | Opt into daily GitHub checks. Review release notes, approve a download, and confirm installation after the SHA-256 check. |
| **Feedback and errors** | Save the most recent uncaught app error locally if desired. Review it before sharing it in a public issue. |

## Connect your desk

- **SteelSeries GG** — Enable Engine and choose a visualizer. Draw a custom screen with OLED designer, or use Bass pulse and assign artwork to an artist.
- **Discord** — Connect the StreamKit Voice widget with Discord desktop and WebView2. A speaking avatar lights up. You can hide participants on each display independently.
- **Grubhub** — The optional Edge extension follows an individual order tab after you click its button.
- **Performance** — Gaming mode reduces animation work. The tracker under Display → Advanced remains off until you explicitly start it.

## Your data

Settings stay on your Windows account. When lyrics are enabled, a cache miss sends track metadata to LRCLIB. Some songs lack timed lyrics and some word timings are estimates. The optional queue uses read-only Spotify authorization. Keep your Discord widget URL private. Update checks contact GitHub. Crash reports are never sent automatically.

## Build from source

Use Windows x64, a JDK 17 with `jpackage`, Windows media metadata, .NET Framework 4.x and PowerShell. Run these commands from the project root. The scripts download build dependencies and verify helper package checksums.

```powershell
.\windows\Build.ps1
$build = Get-ChildItem build -Directory -Filter 'portable-*' | Sort-Object Name -Descending | Select-Object -First 1
$package = Join-Path $build.FullName 'GameSense++'
.\windows\Share.ps1 -Package $package
.\windows\Installer.ps1 -Package $package
.\windows\Setup.ps1 -Msi (Join-Path $build.FullName 'GameSensePlusPlus-Setup-x64.msi')
```

For a fork, change the repository in `panel/Release.kt` before distributing updates. Keep the release version, Gradle version, installer version, packaged JAR name and tag in sync.

Based on [GameSense Essentials by Michael van Tricht](https://github.com/mtricht/gamesense-essentials). [MIT license](LICENSE) · [Third-party notices](windows/notices/Components.txt). Independent project, unaffiliated with SteelSeries, Spotify, Discord or Grubhub.

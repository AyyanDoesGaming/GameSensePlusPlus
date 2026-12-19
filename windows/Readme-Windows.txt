GameSense++ 2.0.1   |   Windows 10 / 11, 64-bit
=========================================
A skinnable Spotify mini player with synchronized lyrics, Discord voice
activity and optional SteelSeries OLED effects. Java is included.
Based on https://github.com/mtricht/gamesense-essentials

FIRST RUN
---------
1. Exit any running copy of GameSense++ or GameSense Essentials from its
   tray menu. Run GameSensePlusPlus-Setup-x64.exe and follow the installer.
   It installs for your Windows account in %LOCALAPPDATA%\GameSense++.
   This community build is unsigned. Only use a copy you trust.
2. Open GameSense++ from Start. Play a track in Spotify desktop, enable
   live synced lyrics under Integrations and click Mini player.
3. Follow the first-run wizard, or reopen it from Tools > Setup wizard.
   Hold Skin to see the gallery. Pick a skin and click Lyrics to expand.
   Use Fold to collapse it. Try Vampire, Midnight Tokyo or Retro Terminal.

You only need one download. The EXE contains the MSI. For portable use,
extract the entire ZIP to a permanent folder and run GameSense++.exe.
Keep the app, runtime, voice and helper files together.

PLAYER CONTROLS
---------------
Lightning bolt     Pin or unpin the window. A colored dot means pinned.
Title bar          Drag to move. Double-click for compact mode or restore.
Skin               Click to cycle. Hold for static previews of all 16 skins.
Lyrics             Expand, then drag the lower grip to change the height.
Word by word       Highlight the current word. Classic follows whole lines.
Progress bar       Click to seek. Spotify must support Windows controls.
Three right keys   Shuffle, repeat, control panel. Repeat cycles from off
                   to repeat all to repeat one (1 inside the arrows).
Discord gear       Configure voice activity and display preferences.
Close              Hide the window. Double-click the tray icon to reopen
                   the panel. Right-click the tray icon for Exit.

PERSONALIZE
-----------
Display > Match text to skin changes the player fonts and colors.
Profiles saves skins, player layout, OLED settings and effects. Configure
window snapping, animation, cover transitions and launch at sign-in here.
Gaming mode pauses animated artwork and limits OLED refresh to 10 FPS.
Display > Advanced contains clock settings and the optional performance
tracker. Tracking starts off. Closing its window clears the minute of
CPU and memory history and stops sampling.

TOOLS
-----
Skin Studio    Set colors, a font, borders, speed and speaking rings for
               a skin. Export or import a .gsppskin file to share a style.
Music settings Adjust lyric timing for the current track by up to 30 s.
               Negative values display earlier. Artist rules override
               genre rules. Use Tag when Spotify omits the genre.
Spotify queue  Optional read-only queue. Create your own Spotify Web API
               app and register http://127.0.0.1:47832/callback, then
               paste its public client ID and connect. The access token
               stays in memory. No client secret is required. This setup
               is unnecessary for playback, lyrics and visualizers.
Games          Save a profile in Profiles. Under Games and hardware,
               match it to an executable and enable detection. Matching
               games activate gaming mode. Exiting restores your setup.
Hardware       Optional OLED readings include CPU and supported NVIDIA
               GPU data. For extra temperatures use LibreHardwareMonitor
               at 127.0.0.1:8085. FPS requires a live single-game
               PresentMon CSV. Missing readings display as --.
Updates        Optional daily checks query GitHub Releases. Review the
               notes and approve the download. Setup runs only after
               its size and SHA-256 match GitHub and you approve again.
               Portable users should replace their files from the ZIP.
Feedback       Opt in to keep the last uncaught error on this computer.
               Review, copy and paste it into a GitHub issue if desired.
               Nothing is sent automatically.

Project        https://github.com/AyyanDoesGaming/GameSensePlusPlus

OPTIONAL CONNECTIONS
--------------------
SteelSeries   Start SteelSeries GG with Engine and an OLED device connected.
Choose Visualizers > Lyrics + visualizer. Browse Artwork for Bass pulse
presets or use OLED designer to create a layout. The app retries if GG
is unavailable. Audio bars use the default Windows playback output.

Discord   Open Discord desktop. With Microsoft Edge WebView2 Runtime
installed, open https://streamkit.discord.com/overlay and choose Install
for OBS. Authorize in Discord, choose Voice and select a server and channel.
Keep names and avatars visible and turn off Show Speaking Users Only.
Paste the Voice widget URL into the player's Discord settings and connect.
Keep the link private. Green rings show speakers. Display controls the
OLED and player rows separately. When neither needs Discord the helper
goes on standby. Enable reconnect in Profiles for automatic resume.
Disable keeps the saved link. Disconnect removes it.

Grubhub   In Edge open edge://extensions, enable Developer mode and choose
Load unpacked. Select the extension folder beside GameSense++.exe. Enable
Grubhub tracking under Integrations. Open the individual order page and
click the extension. Leave the tab open. Click again to stop, or re-enable
after a refresh. Only the stage and ETA go to this PC on port 47831.
Check the order page for confirmation. English status text is supported.

TROUBLESHOOTING AND PRIVACY
---------------------------
No window? Check hidden tray icons. Exit older copies before updating.
No bars? Check the Windows or Sonar default output.
No lyrics? Check Spotify desktop and the live lyrics switch. Some songs
lack timed lyrics. Word timing is estimated when only line timing exists.
On a cache miss the app sends track title, artist, album and duration to
LRCLIB. Integrations > Lyrics cache lets you clear or limit storage from
0 to 500 MB. Zero disables disk caching. Default is 25 MB for up to 500
songs or 30 days under %LOCALAPPDATA%\GameSensePlus\lyrics.
Missing artwork? Keep imported files in their original locations.

To remove the app, disable startup in Profiles and exit from the tray.
Use Settings > Apps > Installed apps > GameSense++ > Uninstall, or remove
the portable folder. Settings and cached lyrics remain on your account.
Share the original setup EXE with friends. Keep your widget URL, local
settings, personal artwork and cached lyrics private.

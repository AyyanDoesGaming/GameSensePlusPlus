GameSense++ 2.1.0   |   After Dark   |   Windows 10 / 11, 64-bit
================================================================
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

AFTER DARK   /   CONTROL PANEL > TOOLS
--------------------------------------
After Dark     Try album colors, CRT scanlines, phosphor glow, curved
               glass and bass pulses. Start a song with cover art, check
               the default audio output and click Apply. Gaming mode
               pauses CRT and bass effects.
Desktop        Show transparent lyrics or Discord speaking avatars over
overlays       a windowed or borderless game. Position the overlays, then
               lock them for click-through. Return here to unlock them.
               Exclusive fullscreen can hide overlays. For lyrics, enable
               synced lyrics. For speakers, connect Discord first.
Skin Studio    Choose a base, then customize colors, type, borders and
               speaking rings. Add rain, snow, stardust or fireflies.
               Artwork accepts PNG or JPEG and crops to 187 x 78. Use
               a transparent 548 x 219 PNG for trim. Controls stay clear.
               Source images must fit 12 MB and 24 megapixels, with each
               side at most 8192 pixels. Apply before switching bases.
               Export packs the artwork and trim into a .gsppskin file.
               Import a pack, check its preview, then click Apply.
Listening      Save current lyric keeps a synced line and song timestamp
library        under Favorite lyrics. Save now playing PNG creates a
               1200 x 630 card with the track, artist, art and skin.
               Review exported pictures and skin packs before sharing.
               Record listening statistics starts off. Enable it for
               play counts, time and top artists by day, week, 30 days
               or all history. Totals and favorites stay in local files
               under %LOCALAPPDATA%\GameSensePlus\library. Clear history
               removes totals only. Remove favorite lyrics separately.
               Tools > Save now-playing card skips straight to PNG export.
Music settings Adjust lyric timing for the current track by up to 30 s.
               Negative values display earlier. Artist rules override
               genre rules. Use Tag when Spotify omits the genre.
Spotify queue  Optional read-only queue. Create your own Spotify Web API
               app and register http://127.0.0.1:47832/callback, then
               paste its public client ID and connect. The access token
               stays in memory. No client secret is required. This setup
               is unnecessary for playback, lyrics and visualizers.
Updates        Optional daily checks query GitHub Releases. Review the
               notes and approve the download. Setup runs only after
               its size and SHA-256 match GitHub and you approve again.
               Portable users should replace their files from the ZIP.
Feedback       Opt in to keep the last uncaught error on this computer.
               Review, copy and paste it into a GitHub issue if desired.
               Nothing is sent automatically.

Project        https://github.com/AyyanDoesGaming/GameSensePlusPlus

GAME PROFILES   /   OPTIONAL
-----------------------------
1. Save a setup in Profiles. Open Tools > Game profiles.
   Browse to the game's EXE, choose a profile or Gaming mode only, and
   click Add / update. Enable automatic detection and click Apply.
2. For a quieter session, check Focus mode before adding that rule.
   Focus hides the player and desktop overlays and keeps music and voice
   off the OLEDs. The first matching rule wins. Exit all matching games
   to restore your previous setup. Matching uses executable names locally.
3. The separate hardware switch shows CPU usage and supported NVIDIA GPU
   readings. Extra temperatures need a local LibreHardwareMonitor server
   at 127.0.0.1:8085. FPS needs a live single-game PresentMon CSV.
   Missing readings display as --.

OLED GAME DATA   /   INSIDE GAME PROFILES
------------------------------------------
CS2    Choose Save CS2 config and keep the generated name
       gamestate_integration_gamesenseplus.cfg. Place it in the game's
       game\csgo\cfg folder. Enable CS2 match stats, click Apply and
       restart CS2. Your own kills, deaths and assists appear during play.
       The file contains a private token. CS2 sends match data to the
       local listener at 127.0.0.1:47833. Disable the counter to stop
       listening. Remove the config to stop CS2 sending updates.

Steam  Enable achievement alerts. Enter your 17-digit SteamID64, one to
       five comma-separated App IDs and a personal Steam Web API key
       from https://steamcommunity.com/dev/apikey. Never use a publisher
       key. Your game details must be public. Click Apply. Steam receives
       these IDs and your key over HTTPS once a minute. The first check
       establishes a baseline. Later checks show newly earned achievements.
       Windows protects the stored key for your user account. To remove
       it, turn off alerts, check Forget stored key and click Apply.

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
OLED and player rows separately. When the OLEDs, mini player and desktop
overlay no longer need Discord, its helper goes on standby. Enable
reconnect in Profiles for automatic resume.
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

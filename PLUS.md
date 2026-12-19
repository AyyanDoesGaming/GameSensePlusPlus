# GameSense++ for Windows

Run GameSense++.exe with SteelSeries GG. Exit the original GameSense Essentials before launching this copy so the apps do not compete for the displays. Keep the app, runtime and SpotifySession.exe together. To go back, exit Plus from its tray menu and launch the original shortcut.

## Control Panel

The **Tools** tab includes Skin Studio, Music settings, Spotify queue, Games and hardware, Setup wizard, Updates and Feedback. See the [Windows guide](windows/Readme-Windows.txt) for setup and privacy details.

**Display → Match text to skin** lets player text follow the active skin. This setting starts enabled and is saved with each profile.

Open **Display → Advanced** to adjust the clock, clock icon, periodic display and standard refresh interval. The tray has the same controls under **Display → Advanced**. Use **Customize** in the tray for profiles, startup, appearance and the OLED designer.

Use **Integrations** in the panel or tray to switch Spotify lyrics, Discord voice and Grubhub tracking on or off independently. **Display → Discord voice participants** controls visibility on both OLEDs and in the mini player separately. Hiding participants also hides speaking indicators and join or leave notices on that display. Discord stays connected. Turning off **Discord voice** stops the app's WebView2 helper and keeps the saved widget link.

Open **Integrations → Lyrics cache** in the panel to see disk usage. Set a limit from 0 to 500 MB and click **Apply limit**. The default is 25 MB. Lowering the limit removes older files as needed. Zero clears and disables disk caching. **Clear cache** removes saved files once and keeps your limit. The current track remains in memory until playback changes. Files under `%LOCALAPPDATA%\GameSensePlus\lyrics` contain readable lyrics and timings for up to 500 tracks for 30 days.

**Appearance** switches among nine palettes, selects or restores a portrait and controls the OLED boot animation. Choose a local portrait and keep the file in place. The panel crops around the center to fit.

**Mini player** controls Spotify desktop. Drag the title bar to reposition it. Click the progress strip to seek and click the lightning bolt to pin it on top. The minus button toggles compact mode. The three right-hand buttons control shuffle, repeat and the control panel. Shuffle and repeat depend on the controls Spotify exposes to Windows.

Click **Skin** to cycle through 16 skins or hold it to preview and select one. The player loads artwork on demand. In the standard and lyrics views the frame and controls match the theme, from Vampire's winged bat and silver scrollwork to Retro Terminal's worn beige casing. The elapsed time, track name, audio bars and progress strip follow playback.

Double-click the title bar to toggle the compact strip. **Lyrics** opens a themed display with the surrounding lines. Drag the bottom grip to change its height. **Panel** toggles the control panel. Window positions, pin and player size are remembered.

Gaming mode pauses cover crossfades and background animation and reduces audio analysis and OLED frequency. With song transitions enabled, the standard and expanded views blend consecutive Spotify covers when both are available.

Switch between Word by word and Classic in the lyrics header or the tray's Karaoke style menu. Classic follows entire lines and restores two-line paging on the OLEDs. The selected style is saved in your profile.

Karaoke uses embedded word timestamps where available and estimates word positions from line duration otherwise. The OLED highlights the current word in Lyrics + visualizer mode. Profiles lets you save, replace, load and delete named setups. It also controls animation, snapping, Windows sign-in and Discord reconnection. Startup and connection settings are shared across profiles.

Artwork → Hip-hop adds 12 designs. In Bass pulse mode, select a preset and choose Save for artist while Spotify plays to match that exact artist credit locally. Clear artist removes the rule. A manual selection takes priority until the artist changes.

Open **Integrations → Voice settings** or click the Discord gear to connect a StreamKit Voice widget. Leave names and avatars visible and Show Speaking Users Only off. The app follows the selected channel. Close the player to keep the OLED integration running. Disconnect stops the widget and forgets its link. Automatic reconnection requires both **Discord voice** and the reconnect option in **Profiles**. Mute and deafen indicators depend on which states the widget exposes.

This feature uses Microsoft Edge WebView2 and Discord's rendered widget. Keep Discord desktop running. Widget changes and connection issues can interrupt updates. A green ring marks each speaker. Click the row to page through larger groups. The first active speaker takes over the OLED until speech stops. Orders and volume take priority. Avatars fall back to initials. Voice activity comes from the widget without microphone capture.

**OLED designer** opens a 128 × 40 canvas. Add text, icons, the current song, artist or clock. Use Move to drag layers. Draw and Erase edit individual pixels. Save and display replaces the one saved design and shows it on both displays. Use visualizer returns to the previous mode. Edits remain in the draft until you save or quit.

Double-click the GameSense++ tray icon or choose **Open Control Panel** from its right-click menu. The **GameSense++ Control Panel** desktop shortcut launches the app with `--panel`. A second launch brings the existing panel forward. Press Escape or use the red X to close the window while keeping the tray app running. Use **Exit** on the tray menu to quit.

The **Visualizers**, **Display**, **Integrations**, and **Artwork** tabs share their settings with the tray menu. The OLED preview mirrors the last graphic sent to SteelSeries GG. Text-only events use a local approximation of the device font. The colored thumbnails and meters belong to the panel. Device graphics stay monochrome.

## Bass pulse artwork

Open **Artwork** or click **Browse presets** under **Visualizers**. Hover to preview a design in the panel. Click to send it to both OLEDs, activate Bass pulse and save your selection. The same designs are available under **Music visualizers → Bass pulse artwork** in the tray. When audio stops, the chosen artwork stays visible at a fixed size. Volume and Grubhub alerts briefly take priority, then the artwork returns.

Browse **Classic** or **Hip-hop** for 12 designs each. Type a name in **Search** to filter both collections. Choose **Classic rings** to return to the original design. **Choose logo** lets you use a local image instead. The file picker remembers your last custom image when you switch to a built-in design.

## Music visualizers

Right-click the GameSense++ icon in the Windows notification area and open **Music visualizers**. One mode is selected at a time. The app remembers the selection.

| Mode | Display |
| --- | --- |
| Off (standard display) | Returns to the original clock, song text and enabled lyric display |
| Spectrum analyzer | 32 frequency bars with falling peak indicators |
| Audio waveform | A waveform centered on a rising zero crossing |
| Mirror visualizer | Symmetric bars above and below the center line |
| Bass pulse | A built-in design or custom logo that grows with the bass |
| Lyrics + visualizer | Two lines of Spotify lyrics above a miniature spectrum |
| Vinyl record | Spinning record, track text and progress, with rotation paused when Spotify pauses |

**Full spectrum during lyric gaps** switches Lyrics + visualizer to full-screen bars when there is audio and no active timed lyric. Gaps are inferred from the timestamps. Disable this option to keep the mini spectrum with song information. **Live Spotify lyrics (LRCLIB)** controls the network lookup independently.

**Bass-reactive keyboard RGB** is a separate switch. It maps bass energy to a violet-to-cyan gradient on the keyboard. Disable this, choose **Off** and close the mini player to stop audio analysis entirely. **Live status** shows the capture, graphics and lighting state.

The audio helper uses WASAPI loopback on the default Windows multimedia output. It responds to all sound on that output, including games. It does not record to disk. If the bars are still, check that Spotify is routed to the default output in Windows or Sonar. For logos, a white symbol on a black or transparent background works best.

## Spotify

Right-click the tray icon to toggle **Integrations → Live Spotify lyrics (LRCLIB)** or check **Live status**. Windows reports playback position from Spotify desktop. On cache misses the app sends the title, artist, album and duration to [LRCLIB](https://lrclib.net/docs) to look up synced lyrics. A track without a usable timeline or synced lyrics falls back to the standard song or clock display. Long lines wrap to two rows of 14 characters per page. Volume changes interrupt the display for one second.

## Grubhub

1. Turn on **Integrations → Grubhub tracking** in the tray. In Edge open the individual live tracking page for your current order, even if you ordered by phone.
2. Open the Extensions menu and select **Grubhub for GameSense**. Leave the tab open. Click again to stop. After a reload, click again to resume.
3. The ON badge indicates a successful local update. A question mark means no recognized status or ETA. An exclamation mark indicates a connection or page error. Hover over the extension for details.

The extension reads the English page text on demand and sends only a predefined status and formatted ETA over loopback to port 47831. It never sends the page, order URL, address, credentials or order number. Browser tab suspension or changes to Grubhub's wording can delay or prevent updates. Check the official tracking page for confirmation.

An update appears for seven seconds, then briefly every 45 seconds. A delivered or canceled notice lasts 12 seconds. The display drops stale data after 95 seconds. Track one order at a time.

At `edge://extensions`, enable Developer mode and choose Load unpacked. Select the `extension` folder beside GameSense++.exe and keep it in place.

## Development

On Windows with a full JDK 17 and the .NET Framework 4.x compiler, run `./windows/Build.ps1` in PowerShell. The script tests and builds a portable app under build. Use `node src/test/tracker.cjs` for the browser parser tests. Set GES_LIVE_TEST to 1 to include the live Spotify test with an actively playing track. That test performs an actual LRCLIB lookup.

Settings for Plus live in a separate Java Preferences node. On first run it imports clock, volume and song preferences from the old dev.tricht version and uses a 100 ms refresh interval. Launching with `--live-test` enables both features and writes a short diagnostic file in the Windows temporary directory with HTTP status codes and frame change flags.

The build downloads and verifies NAudio 1.10.0 (Mark Heath and contributors, Microsoft Public License). Its license is included next to the executable. The display renderer targets 20 updates per second. Set GES_LIGHT_TEST to 1 before running the tests to exercise a short keyboard color ramp through GG. The test stops the lighting effect when it finishes. Run AudioMeter.exe with no arguments for a two-second output measurement.

using System;
using System.Diagnostics;
using System.Linq;
using System.Text;
using System.Threading;
using Windows.Media;
using Windows.Media.Control;
using Windows.Storage.Streams;
using System.Drawing;
using System.IO;

// One line per sample, over a private pipe to the tray app. Never inspect other
// players' titles. Close automatically if our parent exits or stops reading.
class SpotifySession {
    static T Wait<T>(Windows.Foundation.IAsyncOperation<T> action) {
        for (int i = 0; i < 200 && action.Status == Windows.Foundation.AsyncStatus.Started; i++)
            Thread.Sleep(10);
        if (action.Status == Windows.Foundation.AsyncStatus.Started) {
            action.Cancel();
            throw new TimeoutException("Media session unavailable");
        }
        try { return action.GetResults(); }
        finally { action.Close(); }
    }
    static string Field(string s) {
        return Convert.ToBase64String(Encoding.UTF8.GetBytes(s ?? ""));
    }

    // Metadata can include large thumbnail handles. Keep only encoded fields,
    // refreshing on track changes or periodically if a player misses an event.
    static GlobalSystemMediaTransportControlsSession observed;
    static volatile bool dirty = true;
    static string fields;
    static string genres="";
    static string sentArtwork;
    static string Thumbnail(IRandomAccessStreamReference source) {
        if (source==null) return null;
        using (var stream=Wait(source.OpenReadAsync())) {
            if(stream.Size==0 || stream.Size>6000000) return null;
            using(var reader=new DataReader(stream.GetInputStreamAt(0))) {
                uint length=Wait<uint>(reader.LoadAsync((uint)stream.Size));
                if(length!=stream.Size) return null;
                byte[] data=new byte[length];
                reader.ReadBytes(data);
                using(var input=new MemoryStream(data))
                using(var image=Image.FromStream(input))
                using(var small=new Bitmap(image,128,128))
                using(var output=new MemoryStream()){
                    small.Save(output,System.Drawing.Imaging.ImageFormat.Jpeg);
                    return Convert.ToBase64String(output.ToArray());
                }
            }
        }
    }
    static long lastDuration;
    static readonly Stopwatch ageOfFields = new Stopwatch();
    static void Changed(GlobalSystemMediaTransportControlsSession sender, MediaPropertiesChangedEventArgs args) {
        dirty = true;
    }
    static void Observe(GlobalSystemMediaTransportControlsSession session) {
        if (ReferenceEquals(observed, session)) return;
        if (observed != null) {
            try { observed.MediaPropertiesChanged -= Changed; }
            catch (System.Runtime.InteropServices.COMException) { /* session closed */ }
        }
        observed = null;
        dirty = true;
        fields = null;
        if (session != null) session.MediaPropertiesChanged += Changed;
        observed = session;
    }
    static string Sample(GlobalSystemMediaTransportControlsSessionManager manager) {
        foreach (var s in manager.GetSessions().Where(x =>
            x.SourceAppUserModelId.StartsWith("Spotify", StringComparison.OrdinalIgnoreCase))) {
            var state = s.GetPlaybackInfo();
            bool paused = state.PlaybackStatus == GlobalSystemMediaTransportControlsSessionPlaybackStatus.Paused;
            if (!paused && state.PlaybackStatus != GlobalSystemMediaTransportControlsSessionPlaybackStatus.Playing)
                continue;
            var t = s.GetTimelineProperties();
            var duration = (long)t.EndTime.TotalMilliseconds;
            if (duration <= 0) continue;
            Observe(s);
            string artwork=null;
            if (dirty || fields == null || lastDuration != duration || ageOfFields.ElapsedMilliseconds > 10000) {
                dirty = false;
                fields = null;
                var info = Wait(s.TryGetMediaPropertiesAsync());
                if (String.IsNullOrWhiteSpace(info.Title) || String.IsNullOrWhiteSpace(info.Artist)) continue;
                fields = String.Join("\t", Field(info.Title), Field(info.Artist), Field(info.AlbumTitle), duration.ToString());
                try { genres = Field(String.Join("\n",info.Genres)); } catch { genres=""; }
                if(fields!=sentArtwork) {
                    try { artwork=Thumbnail(info.Thumbnail); } catch { /* Cover art is optional. */ }
                }
                ageOfFields.Restart();
                lastDuration = duration;
            }
            var age = DateTimeOffset.UtcNow - t.LastUpdatedTime;
            var pos = t.Position.TotalMilliseconds + (paused ? 0 : Math.Max(0, age.TotalMilliseconds) * (state.PlaybackRate ?? 1));
            if (pos > duration + 2000) continue;
            if(artwork!=null) sentArtwork=fields;
            return String.Join("\t", fields, ((long)pos).ToString(), paused ? "paused" : "playing") +
                "\t" + (artwork ?? "") + "\t" + state.AutoRepeatMode + "\t" + state.IsShuffleActive + "\t" + genres;
        }
        Observe(null);
        return "-";
    }

    static void Main(string[] args) {
        var manager = Wait(GlobalSystemMediaTransportControlsSessionManager.RequestAsync());
        if (args.Length == 0) {
            string line=Sample(manager);
            var columns=line.Split('\t');
            Console.WriteLine("Windows media sessions OK. Spotify playing: " + line.Contains("\tplaying") + " artwork: " + (columns.Length>=7 && columns[6].Length>0));
            return;
        }
        if (args[0] == "--control") {
            var target = manager.GetSessions().FirstOrDefault(x => x.SourceAppUserModelId.StartsWith("Spotify", StringComparison.OrdinalIgnoreCase));
            bool ok = false;
            if (target != null) {
                switch (args[1]) {
                    case "previous": ok = Wait(target.TrySkipPreviousAsync()); break;
                    case "next": ok = Wait(target.TrySkipNextAsync()); break;
                    case "toggle": ok = Wait(target.TryTogglePlayPauseAsync()); break;
                    case "shuffle":
                        var shuffle = target.GetPlaybackInfo();
                        if (shuffle.Controls.IsShuffleEnabled)
                            ok = Wait(target.TryChangeShuffleActiveAsync(!(shuffle.IsShuffleActive ?? false)));
                        break;
                    case "repeat":
                        var repeat = target.GetPlaybackInfo();
                        if (!repeat.Controls.IsRepeatEnabled) break;
                        var mode = repeat.AutoRepeatMode ?? MediaPlaybackAutoRepeatMode.None;
                        var next = mode == MediaPlaybackAutoRepeatMode.None ? MediaPlaybackAutoRepeatMode.List :
                            mode == MediaPlaybackAutoRepeatMode.List ? MediaPlaybackAutoRepeatMode.Track :
                            MediaPlaybackAutoRepeatMode.None;
                        if(args.Length>2 && args[2]!="0") {
                            if(args[2]=="Track") next=MediaPlaybackAutoRepeatMode.Track;
                            else if(args[2]=="List") next=MediaPlaybackAutoRepeatMode.List;
                            else if(args[2]=="None") next=MediaPlaybackAutoRepeatMode.None;
                            else break;
                        }
                        ok = Wait(target.TryChangeAutoRepeatModeAsync(next));
                        break;
                    case "seek": ok = Wait(target.TryChangePlaybackPositionAsync(long.Parse(args[2])*10000)); break;
                    case "probe": ok = true; break;
                }
            }
            Environment.ExitCode = ok ? 0 : 1;
            return;
        }
        var parent = Process.GetProcessById(int.Parse(args[0]));
        if (args.Length>1) {
            var audio = new Thread(() => {
                while(!parent.HasExited) {
                    try { AudioMeter.Capture(args,true); } catch(Exception) { }
                    if(parent.HasExited)return;
                    Console.WriteLine("@");
                    Thread.Sleep(1500);
                }
            });
            audio.IsBackground=true;
            audio.Start();
        }
        while (!parent.HasExited) {
            string line;
            try { line = Sample(manager); } catch (Exception) { line = "-"; }
            Console.WriteLine(line);
            Thread.Sleep(line == "-" ? 1200 : line.Contains("\tpaused\t") ? 700 : 400);
        }
    }
}

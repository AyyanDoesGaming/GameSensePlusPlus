using System;
using System.Diagnostics;
using System.Threading;
using NAudio.CoreAudioApi;
using NAudio.Dsp;
using NAudio.Wave;

// Only render endpoints are used. Send 32 frequency bands, bass, level and
// 128 scope pixels to the tray process. No audio files or network connections.
sealed class AudioMeter {
    const int Size = 4096;
    readonly float[] ring = new float[Size];
    readonly float[] window = new float[Size];
    readonly Complex[] spectrum = new Complex[Size];
    readonly int[] bounds = new int[33];
    readonly int rate;
    int cursor;
    double reference = 0.0001;
    readonly object gate = new object();
    readonly Stopwatch sinceData = Stopwatch.StartNew();
    readonly byte[] packet = new byte[162];
    readonly bool floating;

    AudioMeter(WaveFormat format) {
        rate = format.SampleRate;
        floating = format.Encoding == WaveFormatEncoding.IeeeFloat ||
            (format is WaveFormatExtensible && ((WaveFormatExtensible)format).SubFormat ==
                new Guid("00000003-0000-0010-8000-00aa00389b71"));
        if (!(floating && format.BitsPerSample == 32) &&
            !(format.Encoding == WaveFormatEncoding.Pcm && format.BitsPerSample == 16))
            throw new NotSupportedException(format.ToString());
        for (int i = 0; i < Size; i++)
            window[i] = (float)(0.5 - 0.5 * Math.Cos(2 * Math.PI * i / Size));
        for (int i = 0; i <= 32; i++)
            bounds[i] = Math.Max(i == 0 ? 1 : bounds[i-1]+1,
                (int)(Size * 30.0 * Math.Pow(500.0, i / 32.0) / rate));
    }

    void Input(object sender, WaveInEventArgs e) {
        var fmt = ((WasapiLoopbackCapture)sender).WaveFormat;
        lock (gate) {
            for (int i = 0; i < e.BytesRecorded; i += fmt.BlockAlign) {
                double sum = 0;
                for (int c = 0; c < Math.Min(2, fmt.Channels); c++)
                    sum += floating ? BitConverter.ToSingle(e.Buffer, i + c * 4)
                                    : BitConverter.ToInt16(e.Buffer, i + c * 2) / 32768.0;
                ring[cursor] = (float)(sum / Math.Min(2, fmt.Channels));
                cursor = (cursor + 1) % Size;
            }
            sinceData.Restart();
        }
    }

    static byte Clamp(double v) { return (byte)Math.Max(0, Math.Min(255, v)); }

    byte[] Analyze() {
        double power = 0;
        int stride = Math.Max(1, Math.Min(14, rate / 8000));
        lock (gate) {
            if (sinceData.ElapsedMilliseconds > 180) Array.Clear(ring, 0, Size);
            for (int i = 0; i < Size; i++) {
                float s = ring[(cursor + i) % Size];
                spectrum[i].X = s * window[i];
                spectrum[i].Y = 0;
                power += s * s;
            }
            double rms = Math.Sqrt(power / Size);
            reference = Math.Max(0.00003, Math.Max(rms, reference * 0.975));
            packet[33] = rms < 0.000006 ? (byte)0 : Clamp(255 * Math.Sqrt(rms / reference));
            // Anchor the oscilloscope near an upward crossing to reduce jitter.
            int start = Size - 128 * stride;
            while (start > Size - 180 * stride &&
                !(ring[(cursor + start) % Size] >= 0 && ring[(cursor + start - 1) % Size] < 0)) start--;
            for (int x = 0; x < 128; x++)
                packet[34 + x] = Clamp(128 + 116 * Math.Tanh(ring[(cursor + start + x*stride) % Size] / reference * 0.8));
        }
        if (power < Size * 0.000006 * 0.000006) {
            Array.Clear(packet,0,34);
            for (int i=34;i<packet.Length;i++) packet[i]=128;
            return packet;
        }
        FastFourierTransform.FFT(true, 12, spectrum);
        double bass = 0;
        for (int i = 0; i < 32; i++) {
            double energy = 0;
            for (int j = bounds[i]; j < Math.Min(Size/2, bounds[i+1]); j++) {
                double p = spectrum[j].X * spectrum[j].X + spectrum[j].Y * spectrum[j].Y;
                energy += p;
                if (j * rate / Size <= 155) bass += p;
            }
            double level = Math.Sqrt(energy) / reference;
            packet[i] = Clamp(255 * Math.Log(1 + 80 * level) / Math.Log(32));
        }
        packet[32] = Clamp(Math.Sqrt(bass) / reference * 630);
        return packet;
    }

    static void Main(string[] args) { Capture(args,false); }
    public static void Capture(string[] args,bool mixed) {
        var probe = args.Length == 0;
        using (var parent = probe ? Process.GetCurrentProcess() : Process.GetProcessById(int.Parse(args[0])))
        using (var devices = new MMDeviceEnumerator())
        using (var output = devices.GetDefaultAudioEndpoint(DataFlow.Render, Role.Multimedia))
        using (var capture = new WasapiLoopbackCapture(output)) {
            if (output.FriendlyName.IndexOf("Microphone", StringComparison.OrdinalIgnoreCase) >= 0) return;
            var meter = new AudioMeter(capture.WaveFormat);
            var stopped = new ManualResetEventSlim();
            capture.DataAvailable += meter.Input;
            capture.RecordingStopped += (s,e) => stopped.Set();
            capture.StartRecording();
            int active = 0, maxBass = 0;
            int period = args.Length > 1 && args[1] == "--gaming" ? 80 : 40;
            int silent = 0;
            for (int frame = 0; !stopped.Wait(period); frame++) {
                if (frame % (2000 / period) == 0) {
                    if (parent.HasExited) break;
                    using (var current = devices.GetDefaultAudioEndpoint(DataFlow.Render, Role.Multimedia))
                        if (current.ID != output.ID) break;
                }
                var data = meter.Analyze();
                if (probe) {
                    if (data[33] > 0) active++;
                    maxBass = Math.Max(maxBass, data[32]);
                    if (frame == 49) {
                        Console.WriteLine("Active frames: {0}/50. Peak bass: {1}/255. Rate: {2} Hz.", active, maxBass, meter.rate);
                        break;
                    }
                } else {
                    silent = data[33] == 0 ? silent+1 : 0;
                    if(silent<3 || silent%Math.Max(1,240/period)==0)
                        Console.WriteLine((mixed?"@":"")+Convert.ToBase64String(data));
                    if(silent>10) Thread.Sleep(60);
                }
            }
            capture.StopRecording();
            stopped.Wait(1000);
        }
    }
}

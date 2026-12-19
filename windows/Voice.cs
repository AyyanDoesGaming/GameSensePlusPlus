using System;
using System.IO;
using System.Text;
using System.Diagnostics;
using System.Text.RegularExpressions;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

class Voice : Form {
    readonly WebView2 view = new WebView2();
    readonly Timer timer = new Timer { Interval = 1000 };
    readonly string url;
    readonly Process owner;
    readonly bool test;
    static bool Allowed(string s) {
        return Regex.IsMatch(s, @"^https://streamkit\.discord\.com/overlay/voice/[0-9]+/[0-9]+/?(\?[^#\s]*)?$");
    }

    Voice(string arg) {
        test = arg == "--test";
        if (!test) {
            owner = Process.GetProcessById(int.Parse(arg));
            url = Console.ReadLine();
            if (url == null || !Allowed(url)) throw new ArgumentException();
        }
        Text = "GameSense++ Discord voice";
        ShowInTaskbar = false;
        Opacity = 0;
        Width = 400;
        Height = 720;
        view.Dock = DockStyle.Fill;
        Controls.Add(view);
        timer.Tick += (s,e) => { if (owner != null && owner.HasExited) Close(); };
        timer.Start();
        Shown += LoadWidget;
    }
    protected override bool ShowWithoutActivation { get { return true; } }
    async void LoadWidget(object sender, EventArgs ev) {
        try {
            var dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"GameSensePlus","Widget");
            var env = await CoreWebView2Environment.CreateAsync(null, dir);
            await view.EnsureCoreWebView2Async(env);
            var browser = view.CoreWebView2;
            // Keep widget messages live even when the native host is hidden.
            try { browser.MemoryUsageTargetLevel = CoreWebView2MemoryUsageTargetLevel.Low; }
            catch (NotImplementedException) { /* Older WebView2 runtime. */ }
            browser.NewWindowRequested += (s,e) => e.Handled = true;
            browser.PermissionRequested += (s,e) => e.State = CoreWebView2PermissionState.Deny;
            browser.NavigationStarting += (s,e) => { if (!test && !Allowed(e.Uri)) e.Cancel = true; };
            browser.WebMessageReceived += (s,e) => {
                if (!test && !Allowed(e.Source)) return;
                string data;
                try { data = e.TryGetWebMessageAsString(); } catch { return; }
                if (data == null || data.Length > 800000 || !data.StartsWith("[") || data.Contains("\n") || data.Contains("\r")) return;
                Console.WriteLine(data);
                if (test && data.Contains("\"talking\":true")) Close();
            };
            browser.NavigationCompleted += async (s,e) => {
                try {
                    if (!e.IsSuccess || (!test && !Allowed(browser.Source))) { Close(); return; }
                    await browser.ExecuteScriptAsync(File.ReadAllText(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"Voice.js")));
                } catch { Close(); }
            };
            if (test) browser.NavigateToString("<ul><li><img class='Voice_avatar'><span class='Voice_name'>Mio</span></li></ul><script>setTimeout(()=>document.querySelector('img').classList.add('Voice_speaking'),600)</script>");
            else browser.Navigate(url);
        } catch (Exception e) { Console.Error.WriteLine(e.Message); Close(); }
    }
    [STAThread] static void Main(string[] args) {
        if (args.Length == 1 && args[0].StartsWith("--startup-")) {
            using (var key = Microsoft.Win32.Registry.CurrentUser.CreateSubKey(@"Software\Microsoft\Windows\CurrentVersion\Run")) {
                var exe = Path.GetFullPath(Path.Combine(AppDomain.CurrentDomain.BaseDirectory,@"..\GameSense++.exe"));
                if (!File.Exists(exe)) { Environment.ExitCode = 2; return; }
                string cmd = "\"" + exe + "\" --startup";
                if (args[0] == "--startup-on") key.SetValue("GameSense++",cmd);
                if ((args[0] == "--startup-off" || args[0] == "--startup-clean") &&
                    String.Equals(key.GetValue("GameSense++") as string,cmd,StringComparison.OrdinalIgnoreCase))
                    key.DeleteValue("GameSense++",false);
                if (args[0] == "--startup-check") Environment.ExitCode = (key.GetValue("GameSense++") as string)==cmd ? 0 : 1;
            }
            return;
        }
        Console.OutputEncoding = new UTF8Encoding(false);
        var form = new Voice(args[0]);
        if (args.Length > 1 && args[1] == "--probe") {
            var timeout = new Timer { Interval = 11000 };
            timeout.Tick += (s,e) => form.Close();
            timeout.Start();
        }
        Application.Run(form);
    }
}

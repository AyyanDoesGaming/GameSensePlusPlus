using System;
using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.Reflection;
using System.Security.Cryptography;
using System.Windows.Forms;

[assembly: AssemblyTitle("GameSense++ Setup")]
[assembly: AssemblyProduct("GameSense++")]
[assembly: AssemblyDescription("GameSense++ for Windows x64")]

internal static class Setup
{
    const string Name = "GameSensePlusPlus-Setup-x64.msi";

    // Keep a read lock on the verified package until Windows Installer returns.
    static FileStream Extract(string target)
    {
        Assembly self = Assembly.GetExecutingAssembly();
        using (Stream source = self.GetManifestResourceStream("installer.msi"))
        using (FileStream output = new FileStream(target, FileMode.CreateNew, FileAccess.Write))
            source.CopyTo(output);
        FileStream package = File.OpenRead(target);
        try {
            using (var sha = SHA256.Create())
            using (var digest = new StreamReader(self.GetManifestResourceStream("sha256.txt"))) {
                string actual = BitConverter.ToString(sha.ComputeHash(package)).Replace("-", "");
                if (!String.Equals(actual, digest.ReadToEnd().Trim(), StringComparison.OrdinalIgnoreCase))
                    throw new InvalidDataException("The setup file is damaged. Please download a fresh copy.");
            }
            return package;
        } catch {
            package.Dispose();
            throw;
        }
    }

    [STAThread]
    static int Main(string[] args)
    {
        string temp = null;
        try {
            if (args.Length != 0) {
                if (args.Length != 2 || args[0] != "--extract") return 87;
                string destination = Directory.CreateDirectory(args[1]).FullName;
                using (Extract(Path.Combine(destination, Name))) return 0;
            }
            temp = Path.Combine(Path.GetTempPath(), "GameSensePlusPlus-" + Guid.NewGuid().ToString("N"));
            Directory.CreateDirectory(temp);
            string path = Path.Combine(temp, Name);
            var install = new ProcessStartInfo(Path.Combine(Environment.SystemDirectory, "msiexec.exe"),
                                               "/i \"" + path + "\" /norestart");
            install.WorkingDirectory = temp;
            install.UseShellExecute = false;
            using (Extract(path))
            using (Process process = Process.Start(install)) {
                process.WaitForExit();
                int result = process.ExitCode;
                if (result == 3010) {
                    MessageBox.Show("GameSense++ is installed. Restart Windows to finish setup.", "GameSense++ Setup");
                } else if (result != 0 && result != 1602) {
                    throw new Win32Exception(result, new Win32Exception(result).Message +
                        " (Windows Installer " + result + ")\n\nExit GameSense++ from the notification area before updating.");
                }
                return result;
            }
        } catch (Exception error) {
            if (args.Length == 0)
                MessageBox.Show(error.Message, "GameSense++ Setup", MessageBoxButtons.OK, MessageBoxIcon.Error);
            else
                Console.Error.WriteLine(error.Message);
            var windows = error as Win32Exception;
            return windows == null ? 1 : windows.NativeErrorCode;
        } finally {
            if (temp != null) {
                try {
                    File.Delete(Path.Combine(temp, Name));
                    Directory.Delete(temp);
                } catch (IOException) { }
                  catch (UnauthorizedAccessException) { }
            }
        }
    }
}

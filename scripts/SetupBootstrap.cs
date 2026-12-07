/*
 * Учебное описание ZerdeAI (RU).
 * C#-оболочка самораспаковывающегося установщика. Читает payload и запускает сценарий установки.
 * Пояснения добавлены в копию исходников; исполняемые выражения сохранены.
 */
using System;
using System.Diagnostics;
using System.IO;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Text;

[assembly: AssemblyTitle("ZerdeAI Setup")]
[assembly: AssemblyProduct("ZerdeAI")]
[assembly: AssemblyVersion("2.5.0.0")]
[assembly: AssemblyFileVersion("2.5.0.0")]
[assembly: AssemblyInformationalVersion("2.5.0-review.1")]

internal static class SetupBootstrap
{
    [DllImport("user32.dll", CharSet = CharSet.Unicode)]
    private static extern int MessageBox(IntPtr owner, string text, string caption, uint type);

    [STAThread]
    private static int Main()
    {
        string work = Path.Combine(Path.GetTempPath(), "ZerdeAI-Setup-" + Guid.NewGuid().ToString("N"));
        string stage = "create temporary work folder";
        try
        {
            Directory.CreateDirectory(work);
            stage = "extract setup resources";
            Extract("ZerdeAI_Installer", Path.Combine(work, "Install-ZerdeAI.ps1"));
            Extract("ZerdeAI_Payload", Path.Combine(work, "payload.zip"));
            string ps = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.System), @"WindowsPowerShell\v1.0\powershell.exe");
            if (!File.Exists(ps)) throw new FileNotFoundException("Windows PowerShell was not found.", ps);
            stage = "launch setup window";
            ProcessStartInfo start = new ProcessStartInfo(ps,
                "-NoLogo -NoProfile -STA -ExecutionPolicy Bypass -File \"" + Path.Combine(work, "Install-ZerdeAI.ps1") + "\"");
            start.WorkingDirectory = work;
            start.UseShellExecute = false;
            start.CreateNoWindow = true;
            start.RedirectStandardOutput = true;
            start.RedirectStandardError = true;
            using (Process process = new Process())
            {
                var stdout = new StringBuilder();
                var stderr = new StringBuilder();
                process.StartInfo = start;
                process.OutputDataReceived += delegate(object sender, DataReceivedEventArgs e) { AppendBounded(stdout, e.Data); };
                process.ErrorDataReceived += delegate(object sender, DataReceivedEventArgs e) { AppendBounded(stderr, e.Data); };
                if (!process.Start()) throw new InvalidOperationException("Windows PowerShell did not start.");
                // Drain both pipes concurrently; sequential ReadToEnd can deadlock
                // when one pipe fills while the other is being read.
                process.BeginOutputReadLine();
                process.BeginErrorReadLine();
                process.WaitForExit();
                if (process.ExitCode != 0)
                {
                    string report = "PowerShell exit code: " + process.ExitCode + Environment.NewLine + stdout.ToString() + Environment.NewLine + stderr.ToString();
                    string log = WriteErrorLog(report);
                    MessageBox(IntPtr.Zero, "Установщик ZerdeAI завершился с ошибкой. " + (log.Length == 0 ? "Не удалось записать журнал." : "Подробности: " + log), "ZerdeAI", 0x10);
                }
                return process.ExitCode;
            }
        }
        catch (Exception ex)
        {
            string log = WriteErrorLog(stage + Environment.NewLine + ex);
            MessageBox(IntPtr.Zero, "Не удалось открыть установщик ZerdeAI. Этап: " + stage + ". " + (log.Length == 0 ? "Не удалось записать журнал." : "Подробности: " + log), "ZerdeAI", 0x10);
            return 2;
        }
        finally
        {
            try { if (Directory.Exists(work)) Directory.Delete(work, true); } catch { }
        }
    }

    private static void AppendBounded(StringBuilder buffer, string line)
    {
        if (line == null) return;
        lock (buffer)
        {
            const int limit = 65536;
            if (buffer.Length >= limit) return;
            int remaining = limit - buffer.Length;
            if (line.Length > remaining) line = line.Substring(0, remaining);
            buffer.Append(line);
            if (buffer.Length < limit) buffer.AppendLine();
        }
    }

    private static string WriteErrorLog(string text)
    {
        try
        {
            string directory = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "ZerdeAI", "SetupLogs");
            Directory.CreateDirectory(directory);
            string path = Path.Combine(directory, "ZerdeAI_Setup.error.log");
            File.WriteAllText(path, text, new UTF8Encoding(true));
            return path;
        }
        catch { return ""; }
    }

    private static void Extract(string resource, string destination)
    {
        using (Stream input = Assembly.GetExecutingAssembly().GetManifestResourceStream(resource))
        {
            if (input == null) throw new InvalidOperationException("В установщике отсутствует компонент " + resource + ".");
            if (resource == "ZerdeAI_Installer")
            {
                using (StreamReader reader = new StreamReader(input, new UTF8Encoding(false), true))
                    File.WriteAllText(destination, reader.ReadToEnd(), new UTF8Encoding(true));
                return;
            }
            using (FileStream output = File.Create(destination)) input.CopyTo(output);
        }
    }
}

// Single-file launcher: unpacks the embedded Tasktics app image once per version, then runs it.
using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Reflection;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Windows.Forms;

static class PortableLauncher
{
    const string Resource = "Tasktics.app.zip";

    [STAThread]
    static int Main(string[] args)
    {
        try
        {
            string version = Assembly.GetExecutingAssembly().GetName().Version.ToString(3);
            string root = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                "Tasktics", "portable-" + version);
            string game = Path.Combine(root, "Tasktics", "Tasktics.exe");
            string marker = Path.Combine(root, ".ready");
            if (!File.Exists(marker) || !File.Exists(game))
            {
                Unpack(root, marker, version);
            }
            var start = new ProcessStartInfo(game, string.Join(" ", args.Select(Quote)))
            {
                UseShellExecute = false,
                WorkingDirectory = Path.GetDirectoryName(game)
            };
            using (Process process = Process.Start(start))
            {
                process.WaitForExit();
                return process.ExitCode;
            }
        }
        catch (Exception error)
        {
            MessageBox.Show("Tasktics belum bisa dibuka.\n\n" + error.Message, "Tasktics",
                MessageBoxButtons.OK, MessageBoxIcon.Error);
            return 1;
        }
    }

    static void Unpack(string root, string marker, string version)
    {
        string staging = root + ".tmp-" + Guid.NewGuid().ToString("N");
        Exception failure = null;
        using (var splash = new Form())
        {
            splash.FormBorderStyle = FormBorderStyle.None;
            splash.StartPosition = FormStartPosition.CenterScreen;
            splash.ClientSize = new Size(320, 72);
            splash.BackColor = Color.FromArgb(0xED, 0xF4, 0xEF);
            splash.ShowInTaskbar = true;
            splash.Text = "Tasktics";
            splash.Controls.Add(new Label
            {
                Text = "Menyiapkan Tasktics, sebentar ya...",
                Dock = DockStyle.Fill,
                TextAlign = ContentAlignment.MiddleCenter,
                Font = new Font("Segoe UI", 11f),
                ForeColor = Color.FromArgb(0x1C, 0x28, 0x22)
            });
            splash.Shown += async (sender, e) =>
            {
                try
                {
                    await Task.Run(() =>
                    {
                        using (Stream data = Assembly.GetExecutingAssembly().GetManifestResourceStream(Resource))
                        using (var archive = new ZipArchive(data, ZipArchiveMode.Read))
                        {
                            archive.ExtractToDirectory(staging);
                        }
                        if (Directory.Exists(root))
                        {
                            Directory.Delete(root, true);
                        }
                        Directory.Move(staging, root);
                        File.WriteAllText(marker, version);
                    });
                }
                catch (Exception error)
                {
                    failure = error;
                }
                splash.Close();
            };
            Application.Run(splash);
        }
        if (Directory.Exists(staging))
        {
            Directory.Delete(staging, true);
        }
        if (failure != null)
        {
            throw failure;
        }
    }

    static string Quote(string argument)
    {
        if (argument.Length > 0 && argument.IndexOfAny(new[] { ' ', '\t', '"' }) < 0)
        {
            return argument;
        }
        // Windows argument rules: backslashes only need doubling before a quote or the closing quote.
        string escaped = Regex.Replace(argument, @"(\\*)""", @"$1$1\""");
        return "\"" + Regex.Replace(escaped, @"(\\+)$", @"$1$1") + "\"";
    }
}

using System.Diagnostics;
using System.Drawing;
using System.Globalization;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Windows.Forms;

namespace PhoneBox.Agent;

/// <summary>Local interactive controls only. No web API, automatic elevation, or remote grant.</summary>
internal static class WindowsRemoteAccess
{
    private static Form? active;

    internal static void Show(string settingsUrl, CultureInfo culture)
    {
        if (active is { IsDisposed: false }) { active.Activate(); return; }
        bool pt = culture.TwoLetterISOLanguageName == "pt";
        string L(string p, string e) => pt ? p : e;
        var form = new Form
        {
            Text = "PhoneBox — " + L("Acesso remoto", "Remote access"),
            StartPosition = FormStartPosition.CenterScreen, MinimumSize = new Size(540, 500),
            ClientSize = new Size(680, 560), AutoScaleMode = AutoScaleMode.Dpi
        };
        active = form;
        form.FormClosed += (_, _) => active = null;
        var stack = new FlowLayoutPanel
        {
            Dock = DockStyle.Fill, FlowDirection = FlowDirection.TopDown, WrapContents = false,
            AutoScroll = true, Padding = new Padding(16)
        };
        form.Controls.Add(stack);
        void Label(string value, bool heading = false)
        {
            var label = new Label { Text = value, AutoSize = true, MaximumSize = new Size(570, 0), Margin = new Padding(4, 7, 4, 5) };
            if (heading) label.Font = new Font(SystemFonts.MessageBoxFont!, FontStyle.Bold);
            stack.Controls.Add(label);
        }
        void Button(string value, Action action)
        {
            var button = new Button { Text = value, AutoSize = true, MinimumSize = new Size(340, 36), TextAlign = ContentAlignment.MiddleLeft };
            button.Click += (_, _) => { try { action(); } catch (Exception ex) { MessageBox.Show(form, ex.Message, "PhoneBox", MessageBoxButtons.OK, MessageBoxIcon.Warning); } };
            stack.Controls.Add(button);
        }
        Label(L("1. Conexão privada", "1. Private network"), true);
        var address = new Label { AutoSize = true, MaximumSize = new Size(570, 0), Margin = new Padding(4) };
        void Refresh() {
            string[] ips;
            try { ips = TailscaleAddresses(); }
            catch (NetworkInformationException) { ips = []; }
            address.Text = ips.Length == 0 ? L("Tailscale: nenhum IPv4 ativo detectado.", "Tailscale: no active IPv4 detected.") : "Tailscale IPv4: " + string.Join(", ", ips);
        }
        stack.Controls.Add(address);
        Refresh();
        Button(L("Atualizar endereço da VPN", "Refresh VPN address"), Refresh);
        Button(L("Abrir / instalar Tailscale", "Open / install Tailscale"), () => OpenInstalled("Tailscale", "tailscale-ipn.exe", "https://tailscale.com/download/windows"));
        Button(L("Configurar pareamento PhoneBox", "Configure PhoneBox pairing"), () => Shell(settingsUrl));
        Label(L("2. Área de trabalho", "2. Desktop"), true);
        Label(L("No RustDesk, autorize a sessão e as permissões de teclado, mouse e arquivos. Prefira confirmação local. O PhoneBox não altera senhas nem habilita acesso desassistido.", "In RustDesk, authorize sessions and keyboard, mouse and file permissions. Prefer local confirmation. PhoneBox does not change passwords or enable unattended access."));
        Button(L("Abrir / instalar RustDesk", "Open / install RustDesk"), () => OpenInstalled("RustDesk", "rustdesk.exe", "https://github.com/rustdesk/rustdesk/releases/latest"));
        Label(L("3. Arquivos online", "3. Online files"), true);
        Label(L("Use uma pasta específica e uma conta sem privilégios. O assistente do Windows permite escolher a pasta e conceder ou revogar permissões. Restrinja a rede ao dispositivo VPN autorizado.", "Use a dedicated folder and a non-administrator account. The Windows wizard lets you choose a folder and grant or revoke access. Restrict the network to the authorized VPN device."));
        Button(L("Criar compartilhamento (assistente Windows)", "Create share (Windows wizard)"), () => SystemTool("shrpubw.exe"));
        Button(L("Gerenciar / revogar compartilhamentos", "Manage / revoke shares"), () => {
            var file = Path.Combine(Environment.SystemDirectory, "fsmgmt.msc");
            if (!File.Exists(file)) throw new FileNotFoundException(L("Console não disponível nesta edição. Use as propriedades da pasta.", "Console unavailable on this edition. Use folder properties."));
            Shell(file);
        });
        Button(L("Abrir configurações do Firewall", "Open firewall settings"), () => SystemTool("wf.msc"));
        Button(L("Ver ferramenta de configuração SMB restrita", "View restricted SMB setup tool"), () => {
            var script = Path.Combine(AppContext.BaseDirectory, "windows-remote-files.ps1");
            if (!File.Exists(script)) throw new FileNotFoundException(L("Script não incluído neste pacote. Consulte o guia.", "Script not included in this package. See guide."));
            var start = new ProcessStartInfo(Path.Combine(Environment.SystemDirectory, "notepad.exe")) { UseShellExecute = false };
            start.ArgumentList.Add(script);
            using var process = Process.Start(start);
        });
        Button(L("Guia de acesso remoto e revogação", "Remote access and revocation guide"), () => Shell("https://github.com/socrateslever1/phonebox/blob/main/docs/ACESSO-REMOTO.md"));
        form.Show();
    }

    internal static string[] TailscaleAddresses() => NetworkInterface.GetAllNetworkInterfaces()
        .Where(n => n.OperationalStatus == OperationalStatus.Up && (n.Name + " " + n.Description).Contains("Tailscale", StringComparison.OrdinalIgnoreCase))
        .SelectMany(n => n.GetIPProperties().UnicastAddresses)
        .Select(a => a.Address).Where(IsTailscaleV4).Select(a => a.ToString()).Distinct().ToArray();

    internal static bool IsTailscaleV4(IPAddress address)
    {
        if (address.AddressFamily != AddressFamily.InterNetwork) return false;
        var bytes = address.GetAddressBytes();
        return bytes[0] == 100 && bytes[1] is >= 64 and <= 127;
    }

    private static void Shell(string target)
    {
        using var p = Process.Start(new ProcessStartInfo(target) { UseShellExecute = true });
    }

    private static void SystemTool(string name)
    {
        var path = Path.Combine(Environment.SystemDirectory, name);
        if (!File.Exists(path)) throw new FileNotFoundException("Windows component unavailable: " + name);
        Shell(path);
    }

    private static void OpenInstalled(string folder, string executable, string website)
    {
        var roots = new[] { Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles),
            Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86) };
        var path = roots.Where(r => !string.IsNullOrWhiteSpace(r)).Select(r => Path.Combine(r, folder, executable)).FirstOrDefault(File.Exists);
        Shell(path ?? website);
    }
}

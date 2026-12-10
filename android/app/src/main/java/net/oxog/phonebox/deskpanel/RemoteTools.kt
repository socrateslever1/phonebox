package net.oxog.phonebox.deskpanel

/** Fixed local launch targets: never use a package, URI, or secret supplied by the agent or a widget. */
internal enum class RemoteTools(val packageId: String, val packageLabel: String, val pt: String, val en: String, val website: String) {
    DESKTOP("com.carriez.flutter_hbb", "RustDesk", "Área de trabalho · RustDesk", "Remote desktop · RustDesk", "https://github.com/rustdesk/rustdesk/releases/latest"),
    FILES("me.zhanghai.android.files", "Material Files", "Arquivos · Material Files", "Remote files · Material Files", "https://github.com/zhanghai/MaterialFiles"),
    NETWORK("com.tailscale.ipn", "Tailscale", "Rede privada · Tailscale", "Private network · Tailscale", "https://tailscale.com/download/android");
}

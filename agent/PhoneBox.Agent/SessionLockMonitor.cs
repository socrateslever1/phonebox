using System.Runtime.InteropServices;

namespace PhoneBox.Agent;

/// <summary>Follows the current macOS console session while the option is enabled.</summary>
public sealed class SessionLockMonitor(ConfigStore cfg, AdbReverse adb, ILogger<SessionLockMonitor> log) : BackgroundService
{
    protected override async Task ExecuteAsync(CancellationToken ct)
    {
        var warned = false;
        while (!ct.IsCancellationRequested)
        {
            try
            {
                if (cfg.Get().Display.FollowComputerLock && OperatingSystem.IsMacOS())
                {
                    var available = await adb.SyncSessionAsync(ct);
                    if (!available && !warned)
                    {
                        log.LogWarning("Lock sync is unavailable; start the agent in the macOS GUI session");
                    }
                    warned = !available;
                }
                else
                {
                    await adb.ResetSessionAsync(ct);
                    warned = false;
                }
                await Task.Delay(TimeSpan.FromSeconds(1), ct);
            }
            catch (OperationCanceledException) when (ct.IsCancellationRequested) { return; }
            catch (Exception ex)
            {
                log.LogWarning(ex, "Could not follow the macOS session lock");
                await Task.Delay(TimeSpan.FromSeconds(5), ct);
            }
        }
    }
}

/// <summary>Reads the caller's window-server session. An absent lock key means unlocked.</summary>
internal static class MacSessionLock
{
    public static bool? IsLocked()
    {
        if (!OperatingSystem.IsMacOS()) return null;
        var session = CGSessionCopyCurrentDictionary();
        if (session == IntPtr.Zero) return null;
        try
        {
            var onConsole = GetBoolean(session, "kCGSSessionOnConsoleKey");
            var locked = GetBoolean(session, "CGSSessionScreenIsLocked");
            return onConsole == false || locked == true;
        }
        finally { CFRelease(session); }
    }

    private static bool? GetBoolean(IntPtr dictionary, string name)
    {
        var key = CFStringCreateWithCString(IntPtr.Zero, name, 0x08000100); // UTF-8
        if (key == IntPtr.Zero) return null;
        try
        {
            var value = CFDictionaryGetValue(dictionary, key);
            return value == IntPtr.Zero || CFGetTypeID(value) != CFBooleanGetTypeID()
                ? null : CFBooleanGetValue(value) != 0;
        }
        finally { CFRelease(key); }
    }

    [DllImport("/System/Library/Frameworks/CoreGraphics.framework/CoreGraphics")]
    private static extern IntPtr CGSessionCopyCurrentDictionary();
    [DllImport("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation", CharSet = CharSet.Ansi)]
    private static extern IntPtr CFStringCreateWithCString(IntPtr allocator, string text, uint encoding);
    [DllImport("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation")]
    private static extern IntPtr CFDictionaryGetValue(IntPtr dictionary, IntPtr key);
    [DllImport("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation")]
    private static extern nint CFGetTypeID(IntPtr value);
    [DllImport("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation")]
    private static extern nint CFBooleanGetTypeID();
    [DllImport("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation")]
    private static extern byte CFBooleanGetValue(IntPtr value);
    [DllImport("/System/Library/Frameworks/CoreFoundation.framework/CoreFoundation")]
    private static extern void CFRelease(IntPtr value);
}

/// <summary>
/// Whether the computer session is locked, for the Dekko standby page (adapted from
/// Aryan-Techie/phonebox-dekko, MIT). Windows: the input desktop is "Winlogon" while locked and
/// "Default" while unlocked. macOS reuses <see cref="MacSessionLock"/>. Null where unknown (Linux),
/// so the panel simply never enters standby there instead of guessing.
/// </summary>
internal static class ComputerLock
{
    public static bool? IsLocked()
    {
        if (OperatingSystem.IsMacOS()) return MacSessionLock.IsLocked();
        if (!OperatingSystem.IsWindows()) return null;
        var desktop = OpenInputDesktop(0, false, 0x0001 /* DESKTOP_READOBJECTS */);
        if (desktop == IntPtr.Zero) return null;
        try
        {
            var name = new char[64];
            if (!GetUserObjectInformation(desktop, 2 /* UOI_NAME */, name, name.Length * 2, out _)) return null;
            var text = new string(name).TrimEnd('\0');
            return text.Equals("Winlogon", StringComparison.OrdinalIgnoreCase) ? true
                : text.Equals("Default", StringComparison.OrdinalIgnoreCase) ? false : null;
        }
        finally { CloseDesktop(desktop); }
    }

    [DllImport("user32.dll")]
    private static extern IntPtr OpenInputDesktop(uint flags, bool inherit, uint access);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)]
    private static extern bool GetUserObjectInformation(IntPtr handle, int index, char[] info, int length, out int needed);
    [DllImport("user32.dll")]
    private static extern bool CloseDesktop(IntPtr handle);
}

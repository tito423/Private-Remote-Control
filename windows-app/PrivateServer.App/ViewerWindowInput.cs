using System.Runtime.InteropServices;
using System.Windows.Interop;

namespace PrivateServer.App;

internal sealed class ViewerWindowInput : IDisposable
{
    private const int ClipboardUpdate = 0x031d;
    private readonly HwndSource _source;
    private readonly HostBridge _host;
    private readonly HookProc _processKey;
    private readonly IntPtr _keyboard;
    private readonly bool _clipboardRegistered;
    private readonly HashSet<int> _captured = [];
    private int _winKey;
    private bool _winUsed;

    public ViewerWindowInput(HwndSource source, HostBridge host)
    {
        _source = source;
        _host = host;
        _processKey = ProcessKey;
        _clipboardRegistered = AddClipboardFormatListener(source.Handle);
        _source.AddHook(ProcessMessage);
        _keyboard = SetWindowsHookEx(13, _processKey, GetModuleHandle(null), 0);
    }

    private IntPtr ProcessMessage(IntPtr hwnd, int message, IntPtr wParam, IntPtr lParam, ref bool handled)
    {
        if (message == ClipboardUpdate) _host.LocalClipboardChanged();
        return IntPtr.Zero;
    }

    private IntPtr ProcessKey(int code, IntPtr wParam, IntPtr lParam)
    {
        if (code < 0) return CallNextHookEx(_keyboard, code, wParam, lParam);
        int key = Marshal.ReadInt32(lParam);
        int flags = Marshal.ReadInt32(lParam, 8);
        if ((flags & 0x10) == 0) // Ignore injected input.
        {
            bool up = (flags & 0x80) != 0;
            bool focused = _host.CanCaptureViewerKeys && GetForegroundWindow() == _source.Handle;
            if (up && _captured.Remove(key))
            {
                if (key == _winKey)
                {
                    _winKey = 0;
                    if (focused && !_winUsed) Send(key, 0);
                }
                return new IntPtr(1);
            }
            if (!up && focused)
            {
                if (key is 91 or 92)
                {
                    if (_captured.Add(key) && _winKey == 0) { _winKey = key; _winUsed = false; }
                    return new IntPtr(1);
                }
                bool alt = (flags & 0x20) != 0;
                bool winChord = _winKey != 0 && key != 16 && key != 17 && key != 18 &&
                    (key < 160 || key > 165);
                if (winChord || key == 44 || (key == 9 && alt))
                {
                    if (_captured.Add(key))
                    {
                        _winUsed |= winChord;
                        int mod = (GetAsyncKeyState(16) < 0 ? 1 : 0) | (GetAsyncKeyState(17) < 0 ? 2 : 0) |
                            (alt ? 4 : 0) | (winChord ? 8 : 0);
                        Send(key, mod);
                    }
                    return new IntPtr(1);
                }
            }
        }
        return CallNextHookEx(_keyboard, code, wParam, lParam);
    }

    private void Send(int key, int mod) =>
        _source.Dispatcher.BeginInvoke(() => _ = _host.SendViewerKeyAsync(key, mod));

    public void Dispose()
    {
        if (_keyboard != IntPtr.Zero) UnhookWindowsHookEx(_keyboard);
        _source.RemoveHook(ProcessMessage);
        if (_clipboardRegistered) RemoveClipboardFormatListener(_source.Handle);
    }

    private delegate IntPtr HookProc(int code, IntPtr wParam, IntPtr lParam);
    [DllImport("user32.dll")] private static extern bool AddClipboardFormatListener(IntPtr handle);
    [DllImport("user32.dll")] private static extern bool RemoveClipboardFormatListener(IntPtr handle);
    [DllImport("user32.dll")] private static extern IntPtr SetWindowsHookEx(int id, HookProc callback, IntPtr module, uint thread);
    [DllImport("user32.dll")] private static extern bool UnhookWindowsHookEx(IntPtr hook);
    [DllImport("user32.dll")] private static extern IntPtr CallNextHookEx(IntPtr hook, int code, IntPtr wp, IntPtr lp);
    [DllImport("user32.dll")] private static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] private static extern short GetAsyncKeyState(int key);
    [DllImport("kernel32.dll", CharSet = CharSet.Unicode)] private static extern IntPtr GetModuleHandle(string? module);
}

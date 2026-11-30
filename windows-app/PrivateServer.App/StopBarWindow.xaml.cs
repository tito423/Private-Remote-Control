using System.Runtime.InteropServices;
using System.Windows;
using System.Windows.Input;
using System.Windows.Interop;
using System.Windows.Media;

namespace PrivateServer.App;

/// <summary>
/// Non-disableable always-on-top stop bar displayed whenever any remote control session is active (§3).
/// Uses WS_EX_NOACTIVATE + WS_EX_TOOLWINDOW so it never steals focus and stays above all windows.
/// </summary>
public partial class StopBarWindow : Window
{
    private const int GwlExStyle = -20;
    private const int WsExToolWindow = 0x00000080;
    private const int WsExNoActivate = 0x08000000;
    private const string StopBarProperty = "PrivateServer.Desktop.StopBar";

    [DllImport("user32.dll")]
    private static extern int GetWindowLong(IntPtr hWnd, int nIndex);

    [DllImport("user32.dll")]
    private static extern int SetWindowLong(IntPtr hWnd, int nIndex, int dwNewLong);

    [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern bool SetProp(IntPtr window, string name, IntPtr value);
    [DllImport("user32.dll", CharSet = CharSet.Unicode)] private static extern IntPtr RemoveProp(IntPtr window, string name);
    [DllImport("user32.dll")] private static extern bool SetWindowPos(IntPtr window, IntPtr after, int x, int y,
        int width, int height, uint flags);

    private string _sessionId = "";
    private bool _viewOnly;
    private bool _collapsed;
    private readonly Func<string, Task> _onStop;
    private readonly Func<string, bool, Task> _onToggleViewOnly;

    public StopBarWindow(Func<string, Task> onStop, Func<string, bool, Task> onToggleViewOnly)
    {
        InitializeComponent();
        _onStop = onStop;
        _onToggleViewOnly = onToggleViewOnly;
        Loaded += (_, _) => PositionTopCenter();
        IsVisibleChanged += (_, _) =>
        {
            if (IsVisible) RaiseAboveCurtain();
        };
    }

    protected override void OnSourceInitialized(EventArgs e)
    {
        base.OnSourceInitialized(e);
        var hwnd = new WindowInteropHelper(this).Handle;
        var ex = GetWindowLong(hwnd, GwlExStyle);
        SetWindowLong(hwnd, GwlExStyle, ex | WsExNoActivate | WsExToolWindow);
        SetProp(hwnd, StopBarProperty, new IntPtr(1));
    }

    private void RaiseAboveCurtain()
    {
        var hwnd = new WindowInteropHelper(this).Handle;
        if (hwnd != IntPtr.Zero)
            SetWindowPos(hwnd, new IntPtr(-1), 0, 0, 0, 0, 0x0001 | 0x0002 | 0x0010);
    }

    protected override void OnClosed(EventArgs e)
    {
        var hwnd = new WindowInteropHelper(this).Handle;
        if (hwnd != IntPtr.Zero) RemoveProp(hwnd, StopBarProperty);
        base.OnClosed(e);
    }

    public void UpdateSession(string sessionId, string deviceName, bool viewOnly, bool trusted, string language = "ar")
    {
        _sessionId = sessionId;
        _viewOnly = viewOnly;
        bool isEn = string.Equals(language, "en", StringComparison.OrdinalIgnoreCase);
        FlowDirection = isEn ? System.Windows.FlowDirection.LeftToRight : System.Windows.FlowDirection.RightToLeft;

        TitleText.Text = isEn
            ? $"Remote Session Active · {deviceName}"
            : $"جلسة تحكم نشطة · {deviceName}";
        SubtitleText.Text = viewOnly
            ? (isEn ? "View-Only Mode (input blocked)" : "وضع العرض فقط (الإدخال مقفول)")
            : (isEn ? (trusted ? "Live Control · Trusted device" : "Live Control · Approved") : (trusted ? "تحكم مباشر · جهاز موثوق" : "تحكم مباشر · بموافقة"));

        ViewOnlyButton.Content = viewOnly
            ? (isEn ? "Allow Control" : "سماح بالتحكم")
            : (isEn ? "View Only" : "عرض بس");
        StopButton.Content = isEn ? "Stop Now" : "إيقاف فوري";

        StatusDot.Fill = new SolidColorBrush(viewOnly ? ColorFromHex("#F5C875") : ColorFromHex("#D8F99A"));
        RootBorder.BorderBrush = new SolidColorBrush(viewOnly ? ColorFromHex("#8CF5C875") : ColorFromHex("#75D8F99A"));
        PositionTopCenter();
        if (IsVisible) RaiseAboveCurtain();
    }

    private void PositionTopCenter()
    {
        UpdateLayout();
        var area = SystemParameters.WorkArea;
        Left = area.Left + Math.Max(12, (area.Width - ActualWidth) / 2);
        Top = area.Top + 10;
    }

    private static System.Windows.Media.Color ColorFromHex(string hex)
        => (System.Windows.Media.Color)System.Windows.Media.ColorConverter.ConvertFromString(hex);

    private void RootBorder_MouseLeftButtonDown(object sender, MouseButtonEventArgs e)
    {
        if (e.ButtonState == MouseButtonState.Pressed)
            DragMove();
    }

    private async void ViewOnlyButton_Click(object sender, RoutedEventArgs e)
    {
        if (string.IsNullOrEmpty(_sessionId)) return;
        ViewOnlyButton.IsEnabled = false;
        try { await _onToggleViewOnly(_sessionId, !_viewOnly); }
        finally { ViewOnlyButton.IsEnabled = true; }
    }

    private async void StopButton_Click(object sender, RoutedEventArgs e)
    {
        if (string.IsNullOrEmpty(_sessionId)) return;
        StopButton.IsEnabled = false;
        try { await _onStop(_sessionId); }
        finally { StopButton.IsEnabled = true; }
    }

    private void CollapseButton_Click(object sender, RoutedEventArgs e)
    {
        _collapsed = !_collapsed;
        SubtitleText.Visibility = _collapsed ? Visibility.Collapsed : Visibility.Visible;
        ViewOnlyButton.Visibility = _collapsed ? Visibility.Collapsed : Visibility.Visible;
        CollapseButton.Content = _collapsed ? "⊞" : "⊟";
        PositionTopCenter();
    }
}

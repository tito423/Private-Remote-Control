using System.Diagnostics;
using System.IO;
using System.Windows;
using System.Windows.Controls;
using PrivateServer.Core;

namespace PrivateServer.App;

internal static class KeyStoreDialog
{
    internal static bool Retry(string language, string store, int hresult)
    {
        string entry = $"{DateTimeOffset.UtcNow:O} Windows device key unavailable (HRESULT 0x{hresult:X8}).";
        Trace.TraceError(entry);
        try
        {
            string log = Path.Combine(store, "key-store-startup.log");
            File.WriteAllText(log, entry + Environment.NewLine);
            DeviceIdentity.ApplyOwnerOnlyAcl(log);
        }
        catch (IOException) { }
        catch (UnauthorizedAccessException) { }

        bool english = string.Equals(language, "en", StringComparison.OrdinalIgnoreCase);
        var content = new StackPanel { Margin = new Thickness(24) };
        content.Children.Add(new TextBlock
        {
            Text = english
                ? "Windows’ local security key store (CNG / DPAPI) is temporarily unavailable. Sign in to Windows and select Retry, or close the app and try again later."
                : "مخزن مفاتيح الأمان المحلي في ويندوز (CNG / DPAPI) غير متاح مؤقتًا. سجّل الدخول إلى ويندوز واختر «إعادة المحاولة»، أو أغلق التطبيق وحاول لاحقًا.",
            FontSize = 15,
            TextWrapping = TextWrapping.Wrap,
        });
        var buttons = new StackPanel
        {
            Orientation = System.Windows.Controls.Orientation.Horizontal,
            HorizontalAlignment = System.Windows.HorizontalAlignment.Right,
            Margin = new Thickness(0, 20, 0, 0),
        };
        content.Children.Add(buttons);
        var dialog = new Window
        {
            Title = english ? "Windows security key unavailable" : "مفتاح أمان ويندوز غير متاح",
            Width = 460,
            SizeToContent = SizeToContent.Height,
            ResizeMode = ResizeMode.NoResize,
            WindowStartupLocation = WindowStartupLocation.CenterScreen,
            FlowDirection = english ? System.Windows.FlowDirection.LeftToRight : System.Windows.FlowDirection.RightToLeft,
            Content = content,
        };
        var retry = new System.Windows.Controls.Button
        {
            Content = english ? "Retry" : "إعادة المحاولة", IsDefault = true, MinWidth = 96, Padding = new Thickness(12, 5, 12, 5),
        };
        retry.Click += (_, _) => dialog.DialogResult = true;
        var close = new System.Windows.Controls.Button
        {
            Content = english ? "Close" : "إغلاق", IsCancel = true, MinWidth = 96,
            Margin = new Thickness(8, 0, 0, 0), Padding = new Thickness(12, 5, 12, 5),
        };
        buttons.Children.Add(retry);
        buttons.Children.Add(close);
        return dialog.ShowDialog() == true;
    }
}

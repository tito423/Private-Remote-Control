using System;
using System.Drawing;
using System.Runtime.InteropServices;
using System.Windows.Forms;

internal static class PointerWindow
{
    [DllImport("user32.dll")] private static extern bool SetProcessDpiAwarenessContext(IntPtr value);

    [STAThread]
    private static void Main()
    {
        SetProcessDpiAwarenessContext(new IntPtr(-4));
        Rectangle screen = Screen.PrimaryScreen.Bounds;
        Point original = Cursor.Position;
        using (var window = new Form {
            FormBorderStyle = FormBorderStyle.None, StartPosition = FormStartPosition.Manual,
            Bounds = screen, TopMost = true, ShowInTaskbar = false, BackColor = Color.FromArgb(25,41,36),
        })
        {
            window.Paint += (sender, args) => {
                using (var font = new Font("Segoe UI",28,FontStyle.Bold))
                    args.Graphics.DrawString("Private Remote Control",font,Brushes.White,56,60);
                using (var font = new Font("Segoe UI",16))
                    args.Graphics.DrawString("Pointer test screen",font,Brushes.White,60,115);
            };
            window.Shown += (sender, args) => {
                Cursor.Position = new Point(screen.Left + screen.Width / 2,screen.Top + screen.Height / 2);
                Console.WriteLine("{{\"left\":{0},\"top\":{1},\"width\":{2},\"height\":{3}}}",
                    screen.Left,screen.Top,screen.Width,screen.Height);
            };
            try { Application.Run(window); }
            finally { Cursor.Position = original; }
        }
    }
}

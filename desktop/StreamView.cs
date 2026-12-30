using System;
using System.Drawing;

// The part of the monitor the phone is zoomed into. The stream then carries only that
// part, at up to its own pixels, so zooming sharpens text instead of enlarging a small
// frame, and the frame never grows past the size the whole monitor is sent at.
internal static class StreamView
{
    // The phone zooms up to 5x; 20x leaves room without allowing a degenerate crop.
    internal const double MinSpan = 0.05;
    // A view this close to the whole monitor is the whole monitor.
    private const double WholeSpan = 0.995;
    // Zoomed frames are small, so they can afford the quality that keeps text edges clean.
    internal const long DetailJpegQuality = 88L;

    /// <summary>Validates a phone view in monitor fractions; null means the whole monitor.</summary>
    internal static RectangleF? Parse(double x, double y, double width, double height)
    {
        if (!IsFraction(x) || !IsFraction(y) || !IsFraction(width) || !IsFraction(height)) return null;
        if (width >= WholeSpan && height >= WholeSpan) return null;
        width = Math.Max(MinSpan, width);
        height = Math.Max(MinSpan, height);
        x = Math.Min(x, 1 - width);
        y = Math.Min(y, 1 - height);
        return new RectangleF((float)x, (float)y, (float)width, (float)height);
    }

    /// <summary>The view in capture pixels, kept inside the monitor.</summary>
    internal static Rectangle Crop(Size monitor, RectangleF view)
    {
        int width = Clamp((int)Math.Round(view.Width * monitor.Width), 1, monitor.Width);
        int height = Clamp((int)Math.Round(view.Height * monitor.Height), 1, monitor.Height);
        int left = Clamp((int)Math.Round(view.X * monitor.Width), 0, monitor.Width - width);
        int top = Clamp((int)Math.Round(view.Y * monitor.Height), 0, monitor.Height - height);
        return new Rectangle(left, top, width, height);
    }

    /// <summary>The crop at its own pixels, shrunk only when it is larger than the full-frame size.</summary>
    internal static Size Output(Rectangle crop, Size limit)
    {
        double scale = Math.Min(1.0, Math.Min((double)limit.Width / crop.Width, (double)limit.Height / crop.Height));
        return new Size(Math.Max(1, (int)(crop.Width * scale)), Math.Max(1, (int)(crop.Height * scale)));
    }

    private static bool IsFraction(double value)
    {
        return !Double.IsNaN(value) && value >= 0 && value <= 1;
    }

    private static int Clamp(int value, int min, int max)
    {
        return Math.Max(min, Math.Min(max, value));
    }
}

// Draws the zoomed part of a capture at its stream size. Owned by one capture loop, so
// the bitmap is reused while the view keeps its size.
internal sealed class DetailFrame : IDisposable
{
    // The stream's own arrow, in monitor pixels, matching the whole-monitor frame.
    private const int ArrowWidth = 18, ArrowHeight = 22;
    private Bitmap image;
    private Graphics draw;

    internal Bitmap Render(Bitmap capture, Rectangle crop, Size size, Point? cursor)
    {
        if (image == null || image.Size != size)
        {
            Dispose();
            image = new Bitmap(size.Width, size.Height, System.Drawing.Imaging.PixelFormat.Format24bppRgb);
            draw = Graphics.FromImage(image);
            draw.InterpolationMode = System.Drawing.Drawing2D.InterpolationMode.HighQualityBicubic;
            draw.PixelOffsetMode = System.Drawing.Drawing2D.PixelOffsetMode.Half;
        }
        draw.DrawImage(capture, new Rectangle(Point.Empty, size), crop, GraphicsUnit.Pixel);
        if (cursor.HasValue && crop.Contains(cursor.Value))
        {
            double scale = (double)size.Width / crop.Width;
            System.Windows.Forms.Cursors.Arrow.DrawStretched(draw, new Rectangle(
                (int)((cursor.Value.X - crop.X) * scale), (int)((cursor.Value.Y - crop.Y) * scale),
                Math.Max(1, (int)(ArrowWidth * scale)), Math.Max(1, (int)(ArrowHeight * scale))));
        }
        return image;
    }

    public void Dispose()
    {
        if (draw != null) draw.Dispose();
        if (image != null) image.Dispose();
        draw = null;
        image = null;
    }
}

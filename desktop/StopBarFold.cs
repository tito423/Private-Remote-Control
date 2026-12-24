using System;

/// <summary>
/// Decides when the stop bar is open and when it folds into a thin line at the top edge. The line always stays
/// visible, but it no longer covers the buttons of the window being controlled. Shared by both stop bars.
/// </summary>
internal sealed class StopBarFold
{
    internal static readonly TimeSpan ShownAtStart = TimeSpan.FromSeconds(5);
    internal static readonly TimeSpan ShownAfterLeaving = TimeSpan.FromSeconds(1.5);
    /// <summary>A pointer passing by on its way to a window does not open the bar.</summary>
    internal static readonly TimeSpan HoverBeforeOpening = TimeSpan.FromSeconds(0.4);

    private DateTime foldAt;
    private DateTime? hoverSince;

    internal bool Open { get; private set; }

    internal StopBarFold(DateTime now) { Restart(now); }

    internal void Restart(DateTime now)
    {
        Open = true;
        hoverSince = null;
        foldAt = now + ShownAtStart;
    }

    /// <summary>Call a few times a second. Returns whether the bar is open now.</summary>
    internal bool Update(bool pointerOver, DateTime now)
    {
        if (!pointerOver)
        {
            hoverSince = null;
            if (now >= foldAt) Open = false;
            return Open;
        }
        if (hoverSince == null) hoverSince = now;
        if (now - hoverSince.Value >= HoverBeforeOpening) Open = true;
        if (Open && foldAt < now + ShownAfterLeaving) foldAt = now + ShownAfterLeaving;
        return Open;
    }
}

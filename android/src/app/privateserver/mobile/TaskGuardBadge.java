package app.privateserver.mobile;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;
import static app.privateserver.mobile.Design.*;

final class TaskGuardBadge extends FrameLayout {
    TaskGuardBadge(Context context) {
        super(context);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        bind(TasksApi.Guard.NONE);
    }

    void bind(TasksApi.Guard guard) {
        removeAllViews();
        if (guard == TasksApi.Guard.NONE) {
            setVisibility(GONE);
            setContentDescription(null);
            return;
        }
        boolean connection = guard == TasksApi.Guard.CONNECTION;
        int orange = light ? 0xffa34700 : 0xffff9b50;
        Icon icon = new Icon(getContext(), connection ? "shield" : "lock", connection ? orange : INK);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(icon, new LayoutParams(-1, -1));
        setContentDescription(getContext().getString(connection
            ? R.string.tasks_guard_connection : R.string.tasks_guard_critical));
        setVisibility(VISIBLE);
    }
}

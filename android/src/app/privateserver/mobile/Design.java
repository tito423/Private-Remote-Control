package app.privateserver.mobile;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.View;

final class Design {
    static int BG = Color.rgb(16, 22, 18), SURFACE = Color.rgb(24, 33, 27);
    static int RAISED = Color.rgb(32, 43, 35), LINE = Color.rgb(48, 64, 52);
    static int INK = Color.rgb(244, 249, 238), MUTED = Color.rgb(169, 188, 173);
    static int LIME = Color.rgb(216, 249, 154), GOLD = Color.rgb(245, 200, 117);
    static int SKY = Color.rgb(164, 205, 240), PINK = Color.rgb(242, 172, 200);
    static int LAVENDER = Color.rgb(200, 185, 246), DARK = Color.rgb(27, 43, 23);
    static int RED = Color.rgb(255, 167, 155);
    static boolean light;
    /** True when one of the ten named colour themes is active (not plain dark/light/system). */
    static boolean themed;

    /**
     * The ten named themes, the same set as the text-Qur'an themes in Rafeeq Al-Darb:
     * id, page, text, accent, isLight. Text/page pairs were measured there at 4.5:1 or more.
     */
    static final Object[][] THEMES = {
        {"classic",   0xFFF8F4E9, 0xFF241C0E, 0xFFB08D2A, true},
        {"night",     0xFF10293F, 0xFFEFE6D0, 0xFFD4AF37, false},
        {"sepia",     0xFFEFE0C4, 0xFF3B2A15, 0xFF97701C, true},
        {"madinah",   0xFFE7F0E4, 0xFF13301F, 0xFF1F7A4C, true},
        {"charcoal",  0xFF121212, 0xFFEDE4D3, 0xFFC8A951, false},
        {"azure",     0xFF0B1A2E, 0xFFD8E6F5, 0xFF77B7E8, false},
        {"emerald",   0xFF07281C, 0xFFF0E2BA, 0xFFD9BA63, false},
        {"parchment", 0xFFE8DCC0, 0xFF463A20, 0xFF8B6A22, true},
        {"rose",      0xFFF6E9E6, 0xFF3A2226, 0xFF9C5560, true},
        {"contrast",  0xFF000000, 0xFFFFFFFF, 0xFFFFD34D, false},
    };

    static Object[] namedTheme(String id) {
        for (Object[] theme : THEMES) if (theme[0].equals(id)) return theme;
        return null;
    }

    /** WCAG contrast ratio between two opaque colours. */
    static double contrast(int a, int b) {
        double la = Color.luminance(a), lb = Color.luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** Mixes {@code b} into {@code a}; amount 0 = a, 1 = b. */
    static int mix(int a, int b, float amount) {
        return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * amount),
            Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * amount),
            Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * amount));
    }

    /** Applies the palette and matching system bars to an activity. */
    static void applyTheme(android.app.Activity activity) {
        applyTheme((Context) activity);
        android.view.Window window = activity.getWindow();
        window.setStatusBarColor(BG);
        window.setNavigationBarColor(BG);
        View decor = window.getDecorView();
        decor.setBackgroundColor(BG);
        int lightBars = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        int flags = decor.getSystemUiVisibility();
        decor.setSystemUiVisibility(light ? flags | lightBars : flags & ~lightBars);
    }

    /** Picks the dark or light palette from the saved theme; call before building any view. */
    static void applyTheme(Context context) {
        AppSettings.init(context);
        light = AppSettings.light(context);
        if (light) {
            BG = Color.rgb(242, 245, 238); SURFACE = Color.rgb(255, 255, 255);
            RAISED = Color.rgb(232, 238, 227); LINE = Color.rgb(208, 219, 203);
            INK = Color.rgb(20, 30, 22); MUTED = Color.rgb(88, 104, 92);
            LIME = Color.rgb(176, 226, 96); GOLD = Color.rgb(166, 112, 16);
            SKY = Color.rgb(34, 104, 166); PINK = Color.rgb(170, 60, 112);
            LAVENDER = Color.rgb(102, 82, 182); DARK = Color.rgb(20, 36, 16);
            RED = Color.rgb(186, 48, 36);
        } else {
            BG = Color.rgb(16, 22, 18); SURFACE = Color.rgb(24, 33, 27);
            RAISED = Color.rgb(32, 43, 35); LINE = Color.rgb(48, 64, 52);
            INK = Color.rgb(244, 249, 238); MUTED = Color.rgb(169, 188, 173);
            LIME = Color.rgb(216, 249, 154); GOLD = Color.rgb(245, 200, 117);
            SKY = Color.rgb(164, 205, 240); PINK = Color.rgb(242, 172, 200);
            LAVENDER = Color.rgb(200, 185, 246); DARK = Color.rgb(27, 43, 23);
            RED = Color.rgb(255, 167, 155);
        }
        Object[] theme = namedTheme(AppSettings.theme());
        themed = theme != null;
        if (themed) {
            int page = (int) theme[1], text = (int) theme[2], accent = (int) theme[3];
            BG = page;
            SURFACE = mix(page, text, 0.05f);
            RAISED = mix(page, text, 0.10f);
            LINE = mix(page, text, 0.22f);
            INK = text;
            MUTED = mix(text, page, light ? 0.25f : 0.30f);
            LIME = accent;
            GOLD = accent;
            // Text drawn on the accent: whichever of page or text reads better on it
            // (dark accents such as Madinah green need the light page colour).
            DARK = contrast(text, accent) >= contrast(page, accent) ? text : page;
        }
    }

    static int dp(Context context, float amount) {
        return Math.round(amount * context.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable shape(Context context, int fill, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(context, radius));
        if (stroke != 0) drawable.setStroke(dp(context, 1), stroke);
        return drawable;
    }

    static void button(View view, int fill, int radius, int stroke) {
        Context context = view.getContext();
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x257AA588),
            shape(context, fill, radius, stroke), shape(context, Color.WHITE, radius, 0)));
    }

    static class Icon extends View {
        private final String name;
        private final int tint;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Icon(Context context, String name, int tint) {
            super(context);
            this.name = name;
            this.tint = tint;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override protected void onDraw(Canvas canvas) {
            float size = Math.min(getWidth(), getHeight());
            canvas.save();
            canvas.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
            canvas.scale(size / 24, size / 24);
            if ("back".equals(name) && getLayoutDirection() == LAYOUT_DIRECTION_LTR) {
                canvas.translate(24, 0);
                canvas.scale(-1, 1);
            }
            drawIcon(canvas, paint, name, tint);
            canvas.restore();
        }
    }

    static void drawIcon(Canvas canvas, Paint paint, String name, int tint) {
        paint.setColor(tint);
        paint.setStrokeWidth(1.65f);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        switch (name) {
            case "folder":
                paint.setStyle(Paint.Style.FILL);
                poly(canvas, paint, 2,7, 2,5, 10,5, 13,8, 22,8, 22,19, 2,19, 2,7);
                paint.setColor(tint & 0x00ffffff | 0x8c000000);
                canvas.drawRoundRect(2, 4, 22, 19, 2, 2, paint);
                break;
            case "home":
                poly(canvas, paint, 3,11, 12,3, 21,11);
                poly(canvas, paint, 5,10, 5,21, 10,21, 10,15, 14,15, 14,21, 19,21, 19,10);
                break;
            case "computer":
                canvas.drawRoundRect(3, 4, 21, 17, 2, 2, paint);
                poly(canvas, paint, 9,21, 12,17, 15,21);
                canvas.drawLine(7,21,17,21,paint);
                break;
            case "disk":
                poly(canvas,paint,3,13, 6,5, 18,5, 21,13);
                canvas.drawRoundRect(2.5f,12,21.5f,20,2,2,paint);
                canvas.drawLine(6,16,12,16,paint);
                canvas.drawCircle(17.5f,16,0.9f,paint);
                break;
            case "phone":
                canvas.drawRoundRect(6, 2, 18, 22, 2.5f, 2.5f, paint);
                canvas.drawLine(10,18,14,18,paint);
                break;
            case "transfer":
                poly(canvas, paint, 3,8, 20,8, 16,4);
                poly(canvas, paint, 21,16, 4,16, 8,20);
                break;
            case "upload":
            case "download":
                poly(canvas, paint, 4,15, 4,21, 20,21, 20,15);
                if ("upload".equals(name)) { poly(canvas, paint, 7,9,12,4,17,9); canvas.drawLine(12,4,12,16,paint); }
                else { poly(canvas, paint, 7,11,12,16,17,11); canvas.drawLine(12,4,12,16,paint); }
                break;
            case "trash":
                poly(canvas, paint, 6,7, 7,21, 17,21, 18,7);
                poly(canvas, paint, 4,7, 20,7);
                poly(canvas, paint, 9,7, 9,3, 15,3, 15,7);
                canvas.drawLine(10,11,10,17,paint);
                canvas.drawLine(14,11,14,17,paint);
                break;
            case "settings":
                canvas.drawCircle(12,12,3,paint);
                for (int spoke = 0; spoke < 8; spoke++) {
                    canvas.save(); canvas.rotate(spoke * 45,12,12);
                    canvas.drawLine(12,4,12,2.5f,paint); canvas.restore();
                }
                canvas.drawCircle(12,12,8,paint);
                break;
            case "more":
                paint.setStyle(Paint.Style.FILL);
                for (int index = 0; index < 3; index++) canvas.drawCircle(5 + index * 7,12,1.5f,paint);
                break;
            case "search":
                canvas.drawCircle(10,10,6,paint);
                canvas.drawLine(15,15,21,21,paint);
                break;
            case "plus":
                canvas.drawLine(12,5,12,19,paint); canvas.drawLine(5,12,19,12,paint);
                break;
            case "back":
                poly(canvas, paint, 8,5, 15,12, 8,19);
                break;
            case "image":
                canvas.drawRoundRect(3,4,21,20,2,2,paint);
                poly(canvas, paint, 4,17, 10,11, 14,15, 17,12, 20,16);
                canvas.drawCircle(15,8,1,paint);
                break;
            case "video":
                canvas.drawRoundRect(3,5,21,19,2,2,paint);
                poly(canvas, paint, 10,9, 15,12, 10,15, 10,9);
                break;
            case "audio":
                poly(canvas, paint, 9,17, 9,6, 20,3, 20,14);
                canvas.drawOval(3,15,9,20,paint);
                canvas.drawOval(14,12,20,17,paint);
                break;
            case "play":
                paint.setStyle(Paint.Style.FILL);
                poly(canvas, paint, 8,4, 20,12, 8,20, 8,4);
                break;
            case "pause":
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(6,4,10.5f,20,1.2f,1.2f,paint);
                canvas.drawRoundRect(13.5f,4,18,20,1.2f,1.2f,paint);
                break;
            case "next":
                paint.setStyle(Paint.Style.FILL);
                poly(canvas, paint, 5,5, 15,12, 5,19, 5,5);
                canvas.drawRoundRect(16.5f,5,19.5f,19,1,1,paint);
                break;
            case "prev":
                paint.setStyle(Paint.Style.FILL);
                poly(canvas, paint, 19,5, 9,12, 19,19, 19,5);
                canvas.drawRoundRect(4.5f,5,7.5f,19,1,1,paint);
                break;
            case "grid":
                canvas.drawRoundRect(3,3,10,10,1.5f,1.5f,paint);
                canvas.drawRoundRect(14,3,21,10,1.5f,1.5f,paint);
                canvas.drawRoundRect(3,14,10,21,1.5f,1.5f,paint);
                canvas.drawRoundRect(14,14,21,21,1.5f,1.5f,paint);
                break;
            case "list":
                canvas.drawLine(4,6,20,6,paint);
                canvas.drawLine(4,12,20,12,paint);
                canvas.drawLine(4,18,20,18,paint);
                break;
            case "sort":
                canvas.drawLine(4,6,18,6,paint);
                canvas.drawLine(4,12,14,12,paint);
                canvas.drawLine(4,18,10,18,paint);
                break;
            case "lock":
                canvas.drawRoundRect(5,11,19,21,2,2,paint);
                canvas.drawArc(8,4,16,12,180,180,false,paint);
                canvas.drawLine(8,8,8,11,paint);
                canvas.drawLine(16,8,16,11,paint);
                break;
            case "unlock":
                canvas.drawRoundRect(5,11,19,21,2,2,paint);
                canvas.drawArc(8,4,16,12,180,150,false,paint);
                canvas.drawLine(8,8,8,11,paint);
                break;
            case "share":
                canvas.drawCircle(17.5f,5.5f,2.6f,paint);
                canvas.drawCircle(6.5f,12,2.6f,paint);
                canvas.drawCircle(17.5f,18.5f,2.6f,paint);
                canvas.drawLine(8.8f,10.7f,15.2f,6.8f,paint);
                canvas.drawLine(8.8f,13.3f,15.2f,17.2f,paint);
                break;
            case "pip":
                canvas.drawRoundRect(3,4,21,20,2,2,paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(11,11,19,18,1.5f,1.5f,paint);
                break;
            case "rotate":
                canvas.drawArc(4,4,20,20,40,260,false,paint);
                poly(canvas, paint, 16,3, 20,7, 15,9);
                break;
            case "refresh":
                canvas.drawArc(4.5f,4.5f,19.5f,19.5f,30,285,false,paint);
                poly(canvas, paint, 17.3f,2.9f, 17.3f,6.7f, 13.5f,6.7f);
                break;
            case "subtitles":
                canvas.drawRoundRect(3,5,21,19,2,2,paint);
                canvas.drawLine(6,13,12,13,paint);
                canvas.drawLine(14,13,18,13,paint);
                canvas.drawLine(6,16,10,16,paint);
                canvas.drawLine(12,16,18,16,paint);
                break;
            case "aspect":
                canvas.drawRoundRect(3,5,21,19,2,2,paint);
                poly(canvas, paint, 6,10, 6,8, 9,8);
                poly(canvas, paint, 18,14, 18,16, 15,16);
                break;
            case "shield":
                poly(canvas, paint, 12,2, 20,6, 19,15, 16,19, 12,22, 8,19, 5,15, 4,6, 12,2);
                poly(canvas, paint, 8,12, 11,15, 16,9);
                break;
            case "close":
                canvas.drawLine(6,6,18,18,paint); canvas.drawLine(18,6,6,18,paint);
                break;
            case "tasks":
                canvas.drawRoundRect(3,4,21,20,2.5f,2.5f,paint);
                poly(canvas, paint, 5.5f,13, 8.5f,13, 10.5f,8.5f, 13.5f,15.5f, 15.5f,11, 18.5f,11);
                break;
            case "moon":
                Path moon = new Path();
                moon.addArc(5,4,19,20,20,250);
                moon.quadTo(11,14,17.8f,14.8f);
                canvas.drawPath(moon, paint);
                break;
            case "sun":
                canvas.drawCircle(12,12,4,paint);
                for (int ray = 0; ray < 8; ray++) {
                    canvas.save();
                    canvas.rotate(ray * 45, 12, 12);
                    canvas.drawLine(12, 3, 12, 5.5f, paint);
                    canvas.restore();
                }
                break;
            default:
                poly(canvas, paint, 6,3, 14,3, 19,8, 19,21, 6,21, 6,3);
                poly(canvas, paint, 14,3, 14,8, 19,8);
                canvas.drawLine(9,13,16,13,paint); canvas.drawLine(9,17,16,17,paint);
        }
    }

    static void poly(Canvas canvas, Paint paint, float... points) {
        Path path = new Path();
        path.moveTo(points[0], points[1]);
        for (int index = 2; index < points.length; index += 2) path.lineTo(points[index], points[index + 1]);
        canvas.drawPath(path, paint);
    }

    private static final int[] FILE_SIZE_FORMATS = {R.string.file_size_bytes, R.string.file_size_kilobytes,
        R.string.file_size_megabytes, R.string.file_size_gigabytes, R.string.file_size_terabytes, R.string.file_size_petabytes};

    static String fileSize(Context context, long amount) {
        double value = amount;
        int index = 0;
        while (value >= 1024 && index < FILE_SIZE_FORMATS.length - 1) {
            value /= 1024;
            index++;
        }
        return context.getString(FILE_SIZE_FORMATS[index], value);
    }

    static final class Hero extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF box = new RectF();
        Hero(Context context) { super(context); }

        @Override protected void onDraw(Canvas canvas) {
            float width = getWidth(), height = getHeight(), radius = dp(getContext(), 26);
            box.set(0,0,width,height);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0,height,width,0,light ? new int[]{0xffdcebc9,0xffe6f1d6,0xffd2e6bb} : new int[]{0xff203b2b,0xff263f2a,0xff293c24},null,Shader.TileMode.CLAMP));
            canvas.drawRoundRect(box,radius,radius,paint);
            paint.setShader(null);
            Path clip = new Path(); clip.addRoundRect(box,radius,radius,Path.Direction.CW);
            canvas.save();
            canvas.clipPath(clip);
            if (getLayoutDirection() == LAYOUT_DIRECTION_LTR) {
                canvas.translate(width, 0);
                canvas.scale(-1, 1);
            }
            float scale = height / 158f;
            canvas.scale(scale, scale);
            float artWidth = width / scale;
            paint.setColor(0x245b7955); paint.setStrokeWidth(1);
            for (int grid = 12; grid < Math.min(artWidth, 275); grid += 16) canvas.drawLine(grid,0,grid,158,paint);
            for (int grid = 12; grid < 158; grid += 16) canvas.drawLine(0,grid,Math.min(artWidth,275),grid,paint);
            canvas.translate(artWidth > 440 ? 22 : 0, 0);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1);
            paint.setColor(0x66a2d083);
            canvas.save(); canvas.rotate(-27,66,84);
            canvas.drawOval(-25,52,159,118,paint);
            canvas.drawOval(-29,46,164,124,paint);
            canvas.restore();
            paint.setStyle(Paint.Style.FILL); paint.setColor(0xffd9f6a3);
            canvas.drawCircle(159,54,3,paint); canvas.drawCircle(34,119,2.5f,paint);
            paint.setColor(0xff9fcd85); canvas.drawCircle(119,121,2,paint); canvas.drawCircle(18,63,2,paint);
            panel(canvas, 36,37,72,62,-9,"computer",LIME);
            panel(canvas, 93,77,41,57,12,"phone",0xffa9d0a6);
            canvas.restore();
        }

        private void panel(Canvas canvas, float left, float top, float width, float height, int degrees, String symbol, int tint) {
            canvas.save(); canvas.rotate(degrees,left + width/2,top + height/2);
            paint.setStyle(Paint.Style.FILL); paint.setColor(0x800c1d13);
            canvas.drawRoundRect(left+4,top+7,left+width+4,top+height+7,13,13,paint);
            paint.setShader(new LinearGradient(left,top,left+width,top+height,0xff4d6b40,0xff264631,Shader.TileMode.CLAMP));
            canvas.drawRoundRect(left,top,left+width,top+height,13,13,paint);
            paint.setShader(null); paint.setStrokeWidth(1);
            paint.setStyle(Paint.Style.STROKE); paint.setColor(0x99bddc9c);
            canvas.drawRoundRect(left,top,left+width,top+height,13,13,paint);
            canvas.translate(left+(width-23)/2,top+(height-23)/2);
            drawIcon(canvas,paint,symbol,tint);
            canvas.restore();
        }
    }
}

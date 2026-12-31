package com.yibao.niannian;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.MediaStore;
import android.provider.Settings;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.Gravity;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity {
    // 主题色（默认主题 / 星星小兔主题，applyThemeColors 按偏好赋值）
    private static int BG = Color.rgb(237, 237, 237);
    private static int BAR = Color.rgb(237, 237, 237);
    private static int GREEN = Color.rgb(7, 193, 96);
    private static int BUBBLE_ME = Color.rgb(149, 236, 105);
    private static int TEXT = Color.rgb(25, 25, 25);
    private static int GREY = Color.rgb(140, 140, 140);
    private static int LINE = Color.rgb(222, 222, 222);

    // 液态玻璃色板（applyThemeColors 按变体赋值）：玻璃面/点缀/深点缀/我方气泡
    private static int GLASS_TINT = Color.rgb(232, 240, 247);
    private static int GLASS_ACCENT = Color.rgb(110, 147, 176);
    private static int GLASS_DEEP = Color.rgb(70, 106, 134);
    private static int GLASS_BUBBLE_TOP = Color.rgb(207, 226, 240);
    private static int GLASS_BUBBLE_BOT = Color.rgb(178, 205, 228);

    private int themeId() {
        if (prefs == null) return 0;
        if (!prefs.contains("theme_id"))
            return prefs.getBoolean("theme_star", false) ? 1 : 0;
        int id = prefs.getInt("theme_id", 0);
        // v7.29 删掉灰点条纹2/描边星星3/灰白格纹5/灰色格子6：
        // 选中过被删主题的自动回灰蓝液态玻璃，不崩、不丢数据。
        if (id == 2 || id == 3 || id == 5 || id == 6) return 7;
        return id;
    }
    private boolean starTheme() { return themeId() == 1; }
    private boolean glassTheme() { int id = themeId(); return id >= 7 && id <= 11; }
    private boolean themed() { return themeId() > 0; }
    private String themeName() {
        switch (themeId()) {
            case 1: return "半调星星";
            case 4: return "灰底爱心";
            case 7: return "灰蓝水纹";
            case 8: return "冰雪液态玻璃";
            case 9: return "雾紫液态玻璃";
            case 10: return "薄荷液态玻璃";
            case 11: return "黑白液态玻璃";
            default: return "默认主题";
        }
    }
    private int cardColor() {
        if (glassTheme()) return Color.argb(205, Color.red(GLASS_TINT), Color.green(GLASS_TINT), Color.blue(GLASS_TINT));
        return themed() ? Color.argb(215, 255, 255, 255) : Color.WHITE;
    }
    // ---- 灰蓝液态玻璃（主题7）：半透明填充+高光描边+内侧亮边模拟玻璃，
    // 原生无真背景模糊，靠波点底纹透出+柔和投影营造雾感，不假装真模糊。
    private Drawable glassDrawable(float radius, int alpha) {
        GradientDrawable fill = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(alpha, 255, 255, 255), Color.argb(alpha, Color.red(GLASS_TINT), Color.green(GLASS_TINT), Color.blue(GLASS_TINT))});
        fill.setCornerRadius(dp(radius));
        fill.setStroke(Math.max(1, dp(1)), Color.argb(170, 255, 255, 255));
        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(120, 255, 255, 255), Color.argb(0, 255, 255, 255)});
        sheen.setCornerRadius(dp(radius));
        LayerDrawable layer = new LayerDrawable(new Drawable[]{fill, sheen});
        layer.setLayerInset(1, dp(1), dp(1), dp(1), dp(6));
        return layer;
    }
    private Drawable glassState(float radius, int alpha) {
        StateListDrawable st = new StateListDrawable();
        st.addState(new int[]{android.R.attr.state_pressed}, glassDrawable(radius, Math.min(255, alpha + 45)));
        st.addState(new int[]{}, glassDrawable(radius, alpha));
        return st;
    }
    /** 玻璃卡内缩浮起：不改变布局位置/尺寸，只让背景四周留缝透出波点。 */
    private Drawable glassInset(float radius, int alpha, int hDp, int vDp) {
        return new InsetDrawable(glassState(radius, alpha), dp(hDp), dp(vDp), dp(hDp), dp(vDp));
    }
    private Drawable glassBar() {
        GradientDrawable fill = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.argb(200, 255, 255, 255),
                        Color.argb(185, Color.red(BG), Color.green(BG), Color.blue(BG))});
        fill.setStroke(Math.max(1, dp(1)), Color.argb(150, 255, 255, 255));
        return fill;
    }
    private static int mix(int a, int b, float t) {
        return Color.rgb(
                (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }
    private void applyThemeColors() {
        switch (themeId()) {
            case 1:
                BG = Color.rgb(252,252,252); BAR = Color.rgb(248,248,248);
                GREEN = Color.rgb(30,30,30); BUBBLE_ME = Color.rgb(205,205,205);
                TEXT = Color.rgb(20,20,20); GREY = Color.rgb(120,120,120); LINE = Color.rgb(230,230,230);
                break;
            case 4:
                BG = Color.rgb(240,240,240); BAR = Color.rgb(235,235,235);
                GREEN = Color.rgb(40,40,40); BUBBLE_ME = Color.rgb(200,200,200);
                TEXT = Color.rgb(25,25,25); GREY = Color.rgb(115,115,115); LINE = Color.rgb(220,220,220);
                break;
            case 7: // 灰蓝水纹（DESIGN-NOTES 第十一至十三节）
                BG = Color.rgb(221,231,239); BAR = BG;
                GREEN = Color.rgb(70,106,134); BUBBLE_ME = Color.rgb(191,214,232);
                TEXT = Color.rgb(38,49,61); GREY = Color.rgb(78,101,121); LINE = Color.rgb(195,210,222);
                GLASS_TINT = Color.rgb(232,240,247); GLASS_ACCENT = Color.rgb(110,147,176);
                GLASS_DEEP = Color.rgb(70,106,134);
                GLASS_BUBBLE_TOP = Color.rgb(207,226,240); GLASS_BUBBLE_BOT = Color.rgb(178,205,228);
                break;
            case 8: // 冰雪白：近白冷灰 + 冰蓝点缀
                BG = Color.rgb(233,240,245); BAR = BG;
                GREEN = Color.rgb(85,120,143); BUBBLE_ME = Color.rgb(214,231,242);
                TEXT = Color.rgb(43,53,64); GREY = Color.rgb(90,107,120); LINE = Color.rgb(205,218,227);
                GLASS_TINT = Color.rgb(240,246,250); GLASS_ACCENT = Color.rgb(143,176,196);
                GLASS_DEEP = Color.rgb(85,120,143);
                GLASS_BUBBLE_TOP = Color.rgb(226,239,248); GLASS_BUBBLE_BOT = Color.rgb(199,222,238);
                break;
            case 9: // 雾紫：灰调芋泥紫，低饱和不艳
                BG = Color.rgb(230,226,239); BAR = BG;
                GREEN = Color.rgb(110,95,148); BUBBLE_ME = Color.rgb(216,205,238);
                TEXT = Color.rgb(52,47,66); GREY = Color.rgb(101,93,122); LINE = Color.rgb(208,200,224);
                GLASS_TINT = Color.rgb(241,238,248); GLASS_ACCENT = Color.rgb(154,138,184);
                GLASS_DEEP = Color.rgb(110,95,148);
                GLASS_BUBBLE_TOP = Color.rgb(227,218,244); GLASS_BUBBLE_BOT = Color.rgb(205,191,232);
                break;
            case 10: // 薄荷海盐：青瓷薄荷，零发黄
                BG = Color.rgb(221,238,232); BAR = BG;
                GREEN = Color.rgb(63,122,99); BUBBLE_ME = Color.rgb(196,230,214);
                TEXT = Color.rgb(36,58,52); GREY = Color.rgb(79,110,100); LINE = Color.rgb(191,219,207);
                GLASS_TINT = Color.rgb(238,248,243); GLASS_ACCENT = Color.rgb(111,168,146);
                GLASS_DEEP = Color.rgb(63,122,99);
                GLASS_BUBBLE_TOP = Color.rgb(214,240,227); GLASS_BUBBLE_BOT = Color.rgb(182,224,203);
                break;
            case 11: // 黑白液态玻璃：浅灰白底 + 墨黑点缀，零色相
                BG = Color.rgb(236,238,240); BAR = BG;
                GREEN = Color.rgb(38,38,42); BUBBLE_ME = Color.rgb(214,217,221);
                TEXT = Color.rgb(26,26,28); GREY = Color.rgb(92,96,102); LINE = Color.rgb(212,215,219);
                GLASS_TINT = Color.rgb(244,245,246); GLASS_ACCENT = Color.rgb(138,143,150);
                GLASS_DEEP = Color.rgb(38,38,42);
                GLASS_BUBBLE_TOP = Color.rgb(227,229,232); GLASS_BUBBLE_BOT = Color.rgb(201,204,209);
                break;
            default:
                BG = Color.rgb(237,237,237); BAR = Color.rgb(237,237,237);
                GREEN = Color.rgb(7,193,96); BUBBLE_ME = Color.rgb(149,236,105);
                TEXT = Color.rgb(25,25,25); GREY = Color.rgb(140,140,140); LINE = Color.rgb(222,222,222);
        }
        // 游戏厅跟随液态玻璃变体（非玻璃主题回到灰蓝定版）
        if (glassTheme()) {
            GAME_BG = BG; GAME_INK = TEXT; GAME_MUTED = GREY;
            GAME_ACCENT = GLASS_ACCENT; GAME_ACCENT_DEEP = GLASS_DEEP;
            GAME_ACCENT_SOFT = GLASS_BUBBLE_TOP; GAME_LINE = LINE;
            GAME_FAINT = mix(GREY, BG, 0.45f);
            GAME_GREY_SOFT = GLASS_TINT;
            GAME_TRACK = mix(GLASS_DEEP, TEXT, 0.35f);
            GAME_ON_DARK = GLASS_BUBBLE_TOP;
            GAME_GLASS = Color.argb(205, Color.red(GLASS_TINT), Color.green(GLASS_TINT), Color.blue(GLASS_TINT));
        } else {
            GAME_BG = Color.rgb(221,231,239); GAME_GLASS = Color.argb(191,248,251,253);
            GAME_INK = Color.rgb(38,49,61); GAME_MUTED = Color.rgb(82,104,124);
            GAME_FAINT = Color.rgb(147,166,182); GAME_ACCENT = Color.rgb(110,147,176);
            GAME_ACCENT_DEEP = Color.rgb(70,106,134); GAME_ACCENT_SOFT = Color.rgb(214,228,238);
            GAME_GREY_SOFT = Color.rgb(232,238,243); GAME_LINE = Color.rgb(195,210,222);
            GAME_TRACK = Color.rgb(74,93,110); GAME_ON_DARK = Color.rgb(201,214,225);
        }
        // 窗口底色跟随主题：页面重建的中间帧露出的是主题色，不再跳灰白 #EDEDED
        if (getWindow() != null) {
            getWindow().setBackgroundDrawable(new ColorDrawable(BG));
            getWindow().setStatusBarColor(BG);
        }
    }
    private static final java.util.Map<Integer, Bitmap> resBitmapCache = new java.util.HashMap<>();
    private Bitmap resBitmap(int res) {
        Bitmap b = resBitmapCache.get(res);
        if (b == null) {
            b = BitmapFactory.decodeResource(getResources(), res);
            if (b != null) resBitmapCache.put(res, b);
        }
        return b;
    }
    private Drawable tile(int res) {
        BitmapDrawable d = new BitmapDrawable(getResources(), resBitmap(res));
        d.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        return d;
    }
    private static Bitmap glassBgCache;
    private static int glassBgCacheKey;
    private Drawable pageBackground() {
        if (glassTheme()) {
            // 背景预渲染缓存：同变体同尺寸只画一次，切页不再逐帧重绘水纹/波点
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            int key = themeId() * 100000 + dm.widthPixels;
            if (glassBgCache == null || glassBgCacheKey != key
                    || glassBgCache.getHeight() != dm.heightPixels) {
                glassBgCache = Bitmap.createBitmap(dm.widthPixels, dm.heightPixels,
                        Bitmap.Config.ARGB_8888);
                Canvas cv = new Canvas(glassBgCache);
                GlassBgDrawable d = new GlassBgDrawable(dp(1), themeId());
                d.setBounds(0, 0, dm.widthPixels, dm.heightPixels);
                d.draw(cv);
                glassBgCacheKey = key;
            }
            return new BitmapDrawable(getResources(), glassBgCache);
        }
        int res;
        switch (themeId()) {
            case 1: res = R.drawable.theme_bg1; break;
            case 4: res = R.drawable.theme_bg4; break;
            default: return new ColorDrawable(BG);
        }
        // 用无固有尺寸的 drawable，避免大图把顶栏/底栏撑大
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        return new TopCropDrawable(resBitmap(res), dm.widthPixels, dm.heightPixels);
    }
    private Drawable pageBackgroundWhite() {
        return themed() ? pageBackground() : new ColorDrawable(Color.WHITE);
    }
    private Drawable topBackground() {
        if (glassTheme()) return glassBar();
        return themed() ? pageBackground() : new ColorDrawable(BAR);
    }

    /** 液态玻璃背景（程序绘制，不用参考图原图）：每变体自己的质感——
     *  7 灰蓝水纹（正弦水波线+淡波点）/ 8 冰雪白（雪点+斜光）/
     *  9 雾紫（大团柔雾+淡波点）/ 10 薄荷海盐（气泡圈+淡波点）。
     *  纹理都压得很淡，透过半透明玻璃卡隐约可见，不抢字。 */
    private static class GlassBgDrawable extends Drawable {
        private final float unit;
        private final int variant;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        GlassBgDrawable(float unit, int variant) {
            this.unit = Math.max(1f, unit); this.variant = variant;
        }
        private int[] gradColors() {
            switch (variant) {
                case 8: return new int[]{Color.rgb(222,233,240), Color.rgb(233,240,245), Color.rgb(247,250,252)};
                case 9: return new int[]{Color.rgb(216,209,232), Color.rgb(230,226,239), Color.rgb(242,239,248)};
                case 10: return new int[]{Color.rgb(203,230,220), Color.rgb(221,238,232), Color.rgb(239,248,243)};
                case 11: return new int[]{Color.rgb(223,226,230), Color.rgb(236,238,240), Color.rgb(247,248,249)};
                default: return new int[]{Color.rgb(203,217,230), Color.rgb(221,231,239), Color.rgb(236,243,248)};
            }
        }
        private int dotColor() {
            switch (variant) {
                case 8: return Color.argb(55, 150, 175, 195);
                case 9: return Color.argb(55, 165, 150, 195);
                case 10: return Color.argb(55, 130, 180, 160);
                case 11: return Color.argb(55, 120, 125, 132);
                default: return Color.argb(55, 140, 168, 192);
            }
        }
        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            android.graphics.LinearGradient grad = new android.graphics.LinearGradient(
                    0, b.top, 0, b.bottom, gradColors(),
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
            paint.setShader(grad); paint.setStyle(Paint.Style.FILL);
            canvas.drawRect(b, paint);
            paint.setShader(null);

            if (variant == 9) { // 雾团：两团大柔光，左上主光+右下邻近光
                paint.setColor(Color.argb(38, 255, 255, 255));
                canvas.drawCircle(b.left + b.width() * 0.18f, b.top + b.height() * 0.16f,
                        b.width() * 0.42f, paint);
                paint.setColor(Color.argb(30, 190, 175, 220));
                canvas.drawCircle(b.left + b.width() * 0.88f, b.top + b.height() * 0.78f,
                        b.width() * 0.46f, paint);
            }
            // 淡波点：均匀错行，比 v7.28 更淡更疏，不抢字
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(dotColor());
            float step = 38 * unit, r = 2.6f * unit;
            int row = 0;
            for (float y = b.top + step * 0.6f; y < b.bottom; y += step, row++) {
                float off = (row % 2 == 0) ? 0 : step / 2f;
                for (float x = b.left + step * 0.6f + off; x < b.right; x += step)
                    canvas.drawCircle(x, y, r, paint);
            }
            if (variant == 7 || variant == 11) { // 水纹（灰蓝/黑白）：几道正弦波高光线，模拟水面
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.4f * unit);
                for (int i = 0; i < 7; i++) {
                    float baseY = b.top + b.height() * (0.10f + i * 0.135f);
                    float amp = (5 + (i % 3) * 3) * unit;
                    float phase = i * 1.7f;
                    paint.setColor(Color.argb(i % 2 == 0 ? 85 : 55, 255, 255, 255));
                    android.graphics.Path path = new android.graphics.Path();
                    for (float x = b.left; x <= b.right; x += 8 * unit) {
                        float y = baseY + (float) Math.sin(x / (46 * unit) + phase) * amp;
                        if (x == b.left) path.moveTo(x, y); else path.lineTo(x, y);
                    }
                    canvas.drawPath(path, paint);
                }
            } else if (variant == 8) { // 冰雪：雪点大小错落 + 两道斜光
                paint.setStyle(Paint.Style.FILL);
                float[][] snow = {{0.12f,0.10f,3},{0.34f,0.20f,2},{0.62f,0.08f,4},
                        {0.84f,0.24f,2.5f},{0.22f,0.42f,2},{0.52f,0.36f,3.5f},
                        {0.76f,0.52f,2},{0.16f,0.66f,3},{0.44f,0.60f,2},
                        {0.68f,0.74f,4},{0.90f,0.86f,2.5f},{0.30f,0.88f,3}};
                paint.setColor(Color.argb(120, 255, 255, 255));
                for (float[] sn : snow)
                    canvas.drawCircle(b.left + sn[0] * b.width(),
                            b.top + sn[1] * b.height(), sn[2] * unit, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(10 * unit);
                paint.setColor(Color.argb(26, 255, 255, 255));
                canvas.drawLine(b.left + b.width() * 0.15f, b.bottom,
                        b.left + b.width() * 0.75f, b.top, paint);
                canvas.drawLine(b.left + b.width() * 0.55f, b.bottom,
                        b.left + b.width() * 1.05f, b.top, paint);
            } else if (variant == 10) { // 薄荷气泡圈
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.3f * unit);
                float[][] bubbles = {{0.14f,0.18f,15},{0.84f,0.14f,10},{0.68f,0.44f,19},
                        {0.12f,0.62f,11},{0.88f,0.78f,14},{0.34f,0.86f,9},{0.56f,0.28f,7}};
                paint.setColor(Color.argb(95, 255, 255, 255));
                for (float[] bb : bubbles)
                    canvas.drawCircle(b.left + bb[0] * b.width(),
                            b.top + bb[1] * b.height(), bb[2] * unit, paint);
            } else { // 雾紫/灰蓝少量气泡圈
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.2f * unit);
                paint.setColor(Color.argb(65, 255, 255, 255));
                float[][] bubbles = {{0.14f,0.22f,14},{0.86f,0.16f,10},
                        {0.10f,0.68f,11},{0.90f,0.82f,13}};
                for (float[] bb : bubbles)
                    canvas.drawCircle(b.left + bb[0] * b.width(),
                            b.top + bb[1] * b.height(), bb[2] * unit, paint);
            }
            paint.setStyle(Paint.Style.FILL);
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }

    // 聊天背景：按宽度等比缩放、锚定顶部裁切。键盘弹出时容器变矮，
    // 只裁掉底部，图片本身不纵向压缩变形。
    private static class TopCropDrawable extends Drawable {
        private final Bitmap bitmap;
        private final int refWidth;
        private final int refHeight;
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        TopCropDrawable(Bitmap bitmap, int refWidth, int refHeight) {
            this.bitmap = bitmap; this.refWidth = refWidth; this.refHeight = refHeight;
        }
        @Override public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (bitmap == null || b.width() <= 0 || b.height() <= 0) return;
            // 缩放比按全屏尺寸定死，键盘弹出让容器变矮时只裁底部，不压扁。
            float scale = Math.max((float) refWidth / bitmap.getWidth(),
                    (float) refHeight / bitmap.getHeight());
            float dw = bitmap.getWidth() * scale;
            float dh = bitmap.getHeight() * scale;
            float left = b.left + (b.width() - dw) / 2f;
            RectF dst = new RectF(left, b.top, left + dw, b.top + dh);
            canvas.save();
            canvas.clipRect(b);
            canvas.drawBitmap(bitmap, null, dst, paint);
            canvas.restore();
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) {
            paint.setColorFilter(cf);
        }
        @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
    }

    private SharedPreferences prefs;
    private String screen = "list";
    private Contact current;
    private LinearLayout msgBox;
    private ScrollView msgScroll;
    private EditText input;
    private View rootView;
    private float touchDownX;
    private float touchDownY;
    private TextView pullDots;
    private boolean edgeTracking;
    private String composeSavedText = "";
    private String composeImageUri = "";
    private final java.util.List<String> composeImages = new ArrayList<>(); // 发朋友圈多选图（最多9张）
    private String composeVideoUri = "";
    private String composeVisibility = "公开";
    private boolean composeTextOnly = false;
    private boolean composeActive = false;
    private Contact settingsContact = null;
    private Contact momentsFilter = null;
    private final Object momentsTimeLock = new Object();
    private ScrollView momentsScrollView = null;
    private int momentsRestoreY = -1;
    private String momentsFocusPostId = null;
    private boolean momentsFromNotices = false; // 从互动消息跳进朋友圈时，返回回互动消息列表
    private boolean profileFromMoments = false; // 从朋友圈点头像进主页，返回回原滚动位置
    private Contact momentsReturnFilter = null; // 进主页前朋友圈的筛选（null=全部朋友圈）
    private String commentPickPostId = null;    // 评论选图返回后重开评论框用
    private String commentPickAuthorId = null;
    private String commentPickPostText = "";
    private String commentPickReplyToId = "";
    private String commentPickReplyToName = "";
    private String commentPickDraft = "";
    private String commentPickImageUri = "";
    private boolean emojiPanelOpen = false;
    private View emojiPanelView;
    private View emojiButtonView;
    private boolean plusPanelOpen = false;
    private View plusPanelView;
    private View plusButtonView;
    private LinearLayout chatRoot;
    private String quoteText = "";
    private String quoteSenderName = "";
    private String quoteSenderId = "";
    private long quoteMsgTime = 0;
    private int quoteMsgIndex = -1;
    private View quoteBarView;
    // 渲染气泡时临时带的引用（微信式灰色引用块，点击跳转原消息）
    private String bubbleQuoteName = "";
    private String bubbleQuoteText = "";
    private long bubbleQuoteTime = 0;
    private int bubbleQuoteIndex = -1;

    /** 一条引用指向谁的哪句话。 */
    private static class QuoteRef {
        String senderId = "", senderName = "", text = "";
        long time = 0; int index = -1;
        QuoteRef() {}
        QuoteRef(String id, String name, String text, long time, int index) {
            this.senderId = id == null ? "" : id;
            this.senderName = name == null ? "" : name;
            this.text = text == null ? "" : text;
            this.time = time; this.index = index;
        }
        boolean valid() { return !text.isEmpty(); }
    }
    private String profileOrigin = "contacts"; // contacts/chat/chatinfo/moments/chatlist/search/momentsnotices/groupinfo
    private Contact chatReturnContact;
    private Contact profileReturnContact; // 群信息页进成员资料，返回时恢复群为 current
    private String chatInfoOrigin = "chat"; // chat/chatlist/contacts/search：群头像从列表进群信息，返回回列表
    private String currentTab = "wechat";
    private String searchOriginTab = "wechat";
    private View openSwipeContent; // 聊天列表当前左滑展开的行
    private View openSwipeActions; // 该行底下的三按钮（平时 INVISIBLE，防玻璃卡透色）
    private boolean lightboxFromMoments = false;
    private boolean lightboxFromHistory = false;
    private View lightboxReturnView = null; // 点联系人头像看大图时，返回原页面原位置
    private String lightboxReturnScreen = null;
    private Contact lightboxReturnCurrent = null;
    private boolean videoFromHistory = false;
    private String historySearchCat = "全部";
    private String historySearchKw = "";
    private long locateMsgTime = 0;
    private String locateMsgContent = "";
    private String pendingCaptureKind = "";   // photo / video，拍摄返回后预览用
    private String pendingCapturePath = "";
    private String pendingCaptureContactId = "";
    private volatile boolean memorySummaryRunning = false;
    private Contact bubbleSender = null;   // 群聊气泡的发送者（渲染时临时指定）
    private int bubbleMsgIndex = -1;       // 气泡对应历史记录下标（渲染时临时指定，删除/撤回按它定位）
    private long bubbleMsgTime = 0;        // 气泡对应消息时间（和下标一起校验身份）
    // 历史解析缓存：聊天列表每行要读好几次历史，解析大 JSON 会卡；原文没变就复用
    private final java.util.Map<String, String> historyRawCache =
            new java.util.concurrent.ConcurrentHashMap<>();
    private final java.util.Map<String, JSONArray> historyCache =
            new java.util.concurrent.ConcurrentHashMap<>();
    // 每联系人一把回复锁：连发多条时回复串行生成，后一条能看到前一轮回复
    private final java.util.Map<String, Object> replyLocks =
            new java.util.concurrent.ConcurrentHashMap<>();
    private boolean groupExpanded = false; // 群信息页成员是否展开

    private static class Contact {
        String id, name, last, time, persona;
        int avatar, unread;
        Contact(String id, String name, int avatar, String last, String time, int unread, String persona) {
            this.id = id; this.name = name; this.avatar = avatar; this.last = last;
            this.time = time; this.unread = unread; this.persona = persona;
        }
    }

    private final List<Contact> contacts = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 2001);
        }
        prefs = getSharedPreferences("niannian", MODE_PRIVATE);
        // 朋友圈时间一经确定就固定：更新后首次打开先把种子帖锚定落盘，
        // 以后只读原 ts，不再按当前时间重算。
        ensureSeedMomentTimes(System.currentTimeMillis());
        UsageTracker.init(this);
        if (!prefs.getBoolean("theme_glass_migrated", false))
            prefs.edit().putInt("theme_id", 7).putBoolean("theme_glass_migrated", true).apply();
        // v7.40：念念音色改少年感，旧的低沉预设/音调语速一次性重置为云希默认
        if (!prefs.getBoolean("voice_boyish_migrated", false)) {
            SharedPreferences.Editor ed = prefs.edit()
                    .putBoolean("voice_boyish_migrated", true)
                    .remove("voice_pitch_niannian").remove("voice_rate_niannian");
            if ("preset:deep".equals(prefs.getString("voice_name_niannian", "")))
                ed.remove("voice_name_niannian");
            ed.apply();
        }
        if (prefs.getString("update_url", "").trim().isEmpty())
            prefs.edit().putString("update_url",
                    "https://raw.githubusercontent.com/yibao518/niannian-app/main/update.json").apply();
        applyThemeColors();
        contacts.add(new Contact("niannian", "念念", R.drawable.avatar_niannian,
                "怡宝，我在这里陪你呀", "刚刚", 0,
                CatPersona.builtinPersona("niannian")));
        contacts.add(new Contact("bodian", "波点小猫", R.drawable.avatar_bodian,
                "今天也要软乎乎的", "昨天", 2,
                CatPersona.builtinPersona("bodian")));
        contacts.add(new Contact("xiaoxiao", "笑笑小猫", R.drawable.avatar_xiaoxiao,
                "哈哈哈这个好好笑", "昨天", 0,
                CatPersona.builtinPersona("xiaoxiao")));
        contacts.add(new Contact("tuanzi", "白猫团子", R.drawable.avatar_tuanzi,
                "团子想吃零食了", "周一", 1,
                CatPersona.builtinPersona("tuanzi")));
        contacts.add(new Contact("shuangmao", "猫咪小分队", R.drawable.avatar_shuangmao,
                "今晚开黑吗", "周一", 3,
                CatPersona.builtinPersona("shuangmao")));
        contacts.add(new Contact("yunyun", "晕晕小猫", R.drawable.avatar_yunyun,
                "晚上不睡，白天不起", "周日", 0,
                CatPersona.builtinPersona("yunyun")));
        loadCustomContacts();
        migrateApiVendors();
        showList();
        maybeWeeklyMemorySummary();
        ProactiveReceiver.onAppOpened(this);
        handleOpenIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleOpenIntent(intent);
    }

    /** 点通知直达对应小猫的聊天。 */
    private void handleOpenIntent(Intent intent) {
        if (intent == null) return;
        if (Intent.ACTION_SEND.equals(intent.getAction())) {
            handleShareIntent(intent);
            return;
        }
        if (intent.getBooleanExtra("open_moments_notices", false)) {
            intent.removeExtra("open_moments_notices");
            showMomentsNotices();
            return;
        }
        String id = intent.getStringExtra("open_contact");
        if (id == null || id.isEmpty()) return;
        intent.removeExtra("open_contact");
        for (Contact c : contacts)
            if (c.id.equals(id) && !prefs.getBoolean("deleted_" + c.id, false)) { openChat(c); return; }
    }

    // ===== 第二轮(Hermes):共享统一入口收件箱 + 事件日志(单一事实源/幂等) =====
    private void eventLog(String type, String key, String detail) {
        try {
            JSONArray arr;
            try { arr = new JSONArray(prefs.getString("event_log", "[]")); }
            catch (Exception e) { arr = new JSONArray(); }
            String id = type + ":" + key;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && id.equals(o.optString("id"))) return; // 幂等:重复事件不重复生效
            }
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("type", type); o.put("detail", detail);
            o.put("ts", System.currentTimeMillis());
            arr.put(o);
            while (arr.length() > 200) arr.remove(0);
            prefs.edit().putString("event_log", arr.toString()).apply();
        } catch (Exception ignored) {}
    }

    private int eventLogCount() {
        try { return new JSONArray(prefs.getString("event_log", "[]")).length(); }
        catch (Exception e) { return 0; }
    }

    private int shareInboxCount() {
        try { return new JSONArray(prefs.getString("share_inbox", "[]")).length(); }
        catch (Exception e) { return 0; }
    }

    /** 外部分享只进这一个收件箱,再分流;同内容重复分享不重复进。 */
    private void handleShareIntent(Intent intent) {
        String text = intent.getStringExtra(Intent.EXTRA_TEXT);
        String subject = intent.getStringExtra(Intent.EXTRA_SUBJECT);
        intent.removeExtra(Intent.EXTRA_TEXT);
        if (text == null) text = "";
        text = text.trim();
        if (subject != null && !subject.trim().isEmpty() && !text.contains(subject.trim()))
            text = subject.trim() + (text.isEmpty() ? "" : "\n" + text);
        if (text.isEmpty()) { toast("分享的内容是空的"); return; }
        final String shared = text;
        String hash = String.valueOf(shared.hashCode());
        try {
            JSONArray arr;
            try { arr = new JSONArray(prefs.getString("share_inbox", "[]")); }
            catch (Exception e) { arr = new JSONArray(); }
            boolean dup = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && hash.equals(o.optString("id"))) dup = true;
            }
            if (!dup) {
                JSONObject o = new JSONObject();
                o.put("id", hash); o.put("text", shared);
                o.put("ts", System.currentTimeMillis());
                arr.put(o);
                while (arr.length() > 50) arr.remove(0);
                prefs.edit().putString("share_inbox", arr.toString()).apply();
            }
        } catch (Exception ignored) {}
        eventLog("share", hash, shared.length() > 40 ? shared.substring(0, 40) : shared);
        String preview = shared.length() > 120 ? shared.substring(0, 120) + "…" : shared;
        new AlertDialog.Builder(this)
                .setTitle("加入念念")
                .setMessage(preview)
                .setItems(new String[]{"发给念念聊聊", "存成待办", "先收着"}, (d, which) -> {
                    prefs.edit().putInt("share_default_dest", which).apply();
                    if (which == 0) {
                        for (Contact c : contacts)
                            if ("niannian".equals(c.id)) {
                                openChat(c);
                                if (input != null) {
                                    input.setText(shared);
                                    input.setSelection(shared.length());
                                }
                                break;
                            }
                    } else if (which == 1) {
                        String title = shared.split("\n")[0].trim();
                        if (title.length() > 60) title = title.substring(0, 60);
                        JSONArray tasks = tdTasks();
                        boolean exists = false;
                        for (int i = 0; i < tasks.length(); i++) {
                            JSONObject t = tasks.optJSONObject(i);
                            if (t != null && title.equals(t.optString("title"))
                                    && !t.optBoolean("done")) exists = true;
                        }
                        if (exists) { toast("待办里已经有这条啦"); showTodo(); return; }
                        tasks.put(tdTask(tdRawMaxTaskId() + 1, tdToday(), title,
                                shared, "生活", false, "", false));
                        tdSave("td_tasks", tasks);
                        eventLog("todo_add", hash, title);
                        toast("存成待办啦");
                        showTodo();
                    } else {
                        toast("收好啦,在实验室能看到收件箱");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /** 删自己的朋友圈:帖子/点赞评论状态/互动消息一起清,不留幽灵未读。 */
    private void deleteOwnMoment(String postId) {
        try {
            JSONArray own = ownPosts();
            JSONArray kept = new JSONArray();
            for (int i = 0; i < own.length(); i++) {
                JSONObject o = own.optJSONObject(i);
                if (o != null && !postId.equals(o.optString("id"))) kept.put(o);
            }
            prefs.edit().putString("moments_posts", kept.toString()).apply();
            JSONObject state = momentsState();
            state.remove(postId);
            saveMomentsState(state);
            JSONArray notices = momentNotices();
            JSONArray keptN = new JSONArray();
            for (int i = 0; i < notices.length(); i++) {
                JSONObject o = notices.optJSONObject(i);
                if (o != null && !postId.equals(o.optString("postId"))) keptN.put(o);
            }
            prefs.edit().putString("moments_notices", keptN.toString()).apply();
        } catch (Exception ignored) {}
        eventLog("moment_delete", postId, "");
        toast("删掉啦");
        showMomentsPreservingScroll();
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable round(int color, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        return g;
    }

    private TextView tv(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private ImageView avatarView(Contact c, int sizeDp) {
        ImageView iv = avatarView(c.avatar, sizeDp);
        String uri = prefs.getString("avatar_uri_" + c.id, "");
        if (!uri.isEmpty()) loadThumb(iv, uri, 200); // 自定义头像后台采样，不堵列表渲染
        iv.setContentDescription(displayName(c) + "的头像，"
                + ("profile".equals(screen) ? "点击查看大图" : "点击查看资料")
                + (isGroup(current) && "chat".equals(screen) ? "，长按艾特" : ""));
        // 微信逻辑：点头像进联系人资料页（资料页里点头像才看大图）；
        // 之前头像默认看大图、列表行点击进会话，怡宝 12-31 凌晨反馈列表点头像还是进会话。
        iv.setOnClickListener(v -> onAvatarTap(c));
        // 群聊里长按头像艾特谁（微信同款）；单击仍看大图
        iv.setOnLongClickListener(v -> {
            if (!isGroup(current) || !"chat".equals(screen) || input == null
                    || isGroup(c)) return false;
            String at = "@" + displayName(c) + " ";
            int pos = Math.max(0, input.getSelectionStart());
            String cur = input.getText().toString();
            String ins = (pos > 0 && !Character.isWhitespace(cur.charAt(pos - 1))
                    ? " " : "") + at;
            input.getText().insert(pos, ins);
            input.setSelection(pos + ins.length());
            input.requestFocus();
            showKeyboard();
            return true;
        });
        return iv;
    }

    /** 点联系人头像看大图；自定义头像优先，返回时恢复点开前的页面和滚动位置。 */
    private void showAvatarLightbox(Contact c) {
        if (c == null) return;
        View returnView = rootView;
        String returnScreen = screen;
        Contact returnCurrent = current;
        String uri = prefs.getString("avatar_uri_" + c.id, "");
        // 资源图作兜底一起传：自定义头像 URI 失效/解码失败时大图页自动回退，不空白
        showImageLightbox(c.avatar, uri);
        lightboxReturnView = returnView;
        lightboxReturnScreen = returnScreen;
        lightboxReturnCurrent = returnCurrent;
    }

    /** 头像点击统一路由：按所在页面进资料页并记返回处；资料页内看大图，群头像进群信息。 */
    private void onAvatarTap(Contact c) {
        if (c == null) return;
        if ("profile".equals(screen)) { showAvatarLightbox(c); return; }
        if ("moments".equals(screen) && !isGroup(c)) { openProfileFromMoments(c); return; }
        if ("chat".equals(screen)) {
            chatReturnContact = current;
            openProfileFrom(c, "chat");
            return;
        }
        if ("chatinfo".equals(screen)) {
            if (isGroup(current) && !isGroup(c)) {
                profileReturnContact = current;
                openProfileFrom(c, "groupinfo");
            } else openProfileFrom(c, "chatinfo");
            return;
        }
        if ("list".equals(screen)) {
            openProfileFrom(c, "contacts".equals(currentTab) ? "contacts" : "chatlist");
            return;
        }
        if ("search".equals(screen)) { openProfileFrom(c, "search"); return; }
        if ("momentsnotices".equals(screen)) { openProfileFrom(c, "momentsnotices"); return; }
        showAvatarLightbox(c); // 建群勾选等页面保持看大图，不打断当前操作
    }

    /** 进联系人资料页（群则进群信息）；不标已读、不进会话，返回按 origin 回原处。 */
    private void openProfileFrom(Contact c, String origin) {
        if (c == null) return;
        profileFromMoments = false;
        current = c;
        if (isGroup(c)) {
            chatInfoOrigin = origin;
            showChatInfo();
            return;
        }
        profileOrigin = origin;
        showProfile();
    }

    private ImageView avatarView(int res, int sizeDp) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        iv.setOutlineProvider(new ViewOutlineProvider() {
            @Override public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(6));
            }
        });
        iv.setClipToOutline(true);
        return iv;
    }

    private LinearLayout topBar(String title, boolean back, View.OnClickListener rightClick, String rightText) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(topBackground());
        if (glassTheme()) bar.setElevation(dp(4));
        bar.setPadding(dp(10), dp(6), dp(10), dp(6));
        TextView left = tv(back ? "‹" : "", 28, TEXT, false);
        left.setGravity(Gravity.CENTER);
        left.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(38)));
        if (glassTheme() && back) left.setBackground(glassState(19, 135));
        if (back) left.setOnClickListener(v -> goBack());
        bar.addView(left);
        TextView t = tv(title, 17, TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(t);
        TextView right = tv(rightText == null ? "" : rightText, 22, TEXT, false);
        right.setGravity(Gravity.CENTER);
        right.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(38)));
        if (glassTheme() && rightText != null && !rightText.isEmpty())
            right.setBackground(glassState(19, 135));
        if (rightClick != null) right.setOnClickListener(rightClick);
        bar.addView(right);
        return bar;
    }

    private void setRoot(View root) {
        rootView = root;
        setContentView(root);
    }

    private boolean insideView(View v, float rawX, float rawY) {
        if (v == null || !v.isShown()) return false;
        int[] loc = new int[2];
        v.getLocationOnScreen(loc);
        return rawX >= loc[0] && rawX < loc[0] + v.getWidth()
                && rawY >= loc[1] && rawY < loc[1] + v.getHeight();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        // 微信逻辑：表情/加号面板打开时点面板外收起（原地收，不重建整页、不跳滚动位置）；
        // 点输入框切回键盘；点消息区只收面板。面板按钮本身放行走开关逻辑。
        if ("chat".equals(screen) && (emojiPanelOpen || plusPanelOpen)
                && e.getAction() == MotionEvent.ACTION_DOWN
                && !insideView(emojiPanelView, e.getRawX(), e.getRawY())
                && !insideView(plusPanelView, e.getRawX(), e.getRawY())
                && !insideView(emojiButtonView, e.getRawX(), e.getRawY())
                && !insideView(plusButtonView, e.getRawX(), e.getRawY())) {
            boolean tapInput = insideView(input, e.getRawX(), e.getRawY());
            closeChatPanels();
            if (tapInput) { showKeyboard(); return false; }
            return true;
        }
        // 微信逻辑：点消息区收键盘（不吞事件，滚动照常）
        if ("chat".equals(screen) && e.getAction() == MotionEvent.ACTION_DOWN
                && msgScroll != null && insideView(msgScroll, e.getRawX(), e.getRawY()))
            hideKeyboard();
        if (("chat".equals(screen) || "settings".equals(screen)
                || "moments".equals(screen) || "compose".equals(screen)
                || "chatinfo".equals(screen) || "profile".equals(screen)
                || "friendsettings".equals(screen) || "remark".equals(screen)
                || "wallet".equals(screen) || "lightbox".equals(screen)) && rootView != null) {
            int w = getResources().getDisplayMetrics().widthPixels;
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    touchDownX = e.getRawX();
                    edgeTracking = touchDownX < dp(28); // 微信只有左边缘返回，右边缘不触发
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (edgeTracking) {
                        float dx = e.getRawX() - touchDownX;
                        rootView.setTranslationX(Math.max(0, dx));
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (edgeTracking) {
                        float dx = e.getRawX() - touchDownX;
                        rootView.setTranslationX(0);
                        if (Math.abs(dx) > dp(80)) { edgeTracking = false; goBack(); return true; }
                    }
                    edgeTracking = false;
                    break;
            }
        }
        if ("list".equals(screen) && rootView instanceof LinearLayout) {
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    touchDownY = e.getRawY();
                    if (pullDots == null || pullDots.getParent() != rootView) {
                        pullDots = tv("●", 10, GREY, false);
                        pullDots.setGravity(Gravity.CENTER);
                        pullDots.setLayoutParams(new LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, 0));
                        ((LinearLayout) rootView).addView(pullDots, 0);
                    }
                    break;
                case MotionEvent.ACTION_MOVE: {
                    float dy = e.getRawY() - touchDownY;
                    if (dy > 0 && pullDots != null) {
                        int h = (int) Math.min(dy * 0.55f, dp(190));
                        pullDots.getLayoutParams().height = h;
                        pullDots.requestLayout();
                        pullDots.setText(dy > dp(190) ? "●  ●  ●" : "●");
                    }
                    break;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL: {
                    float dy = e.getRawY() - touchDownY;
                    if (pullDots != null) {
                        pullDots.getLayoutParams().height = 0;
                        pullDots.requestLayout();
                    }
                    if (dy > dp(280)) showTodoPanel();
                    break;
                }
            }
        }
        return super.dispatchTouchEvent(e);
    }

    @Override
    public void onBackPressed() {
        if ("list".equals(screen)) super.onBackPressed();
        else goBack();
    }

    private void goBack() {
        hideKeyboard();
        if ("chat".equals(screen) && (emojiPanelOpen || plusPanelOpen)) { closeChatPanels(); return; }
        if ("search".equals(screen)) showTab(searchOriginTab);
        else if ("game".equals(screen)) showGames();
        else if ("games".equals(screen)) showTab("discover");
        else if ("momentsnotices".equals(screen)) showMoments();
        else if ("moments".equals(screen)) {
            if (momentsFromNotices) { momentsFromNotices = false; showMomentsNotices(); }
            else if (momentsFilter != null) showProfile(); else showTab("discover");
        }
        else if ("compose".equals(screen)) showMoments();
        else if ("chatinfo".equals(screen)) {
            // 群头像从聊天列表/通讯录/搜索进群信息，返回回原列表，不进会话
            if ("chatlist".equals(chatInfoOrigin)) { chatInfoOrigin = "chat"; showTab("wechat"); }
            else if ("contacts".equals(chatInfoOrigin)) { chatInfoOrigin = "chat"; showTab("contacts"); }
            else if ("search".equals(chatInfoOrigin)) { chatInfoOrigin = "chat"; showSearch(searchOriginTab); }
            else openChat(current);
        }
        else if ("groupqr".equals(screen) || "complaint".equals(screen)) showChatInfo();
        else if ("profile".equals(screen)) {
            if (profileFromMoments) {
                profileFromMoments = false;
                showMomentsOf(momentsReturnFilter); // momentsRestoreY 还在，回到点进主页的位置
            } else if ("chat".equals(profileOrigin)) openChat(chatReturnContact != null ? chatReturnContact : current);
            else if ("chatinfo".equals(profileOrigin)) showChatInfo();
            else if ("groupinfo".equals(profileOrigin)) {
                if (profileReturnContact != null) current = profileReturnContact;
                profileReturnContact = null;
                showChatInfo();
            }
            else if ("chatlist".equals(profileOrigin)) showTab("wechat"); // 聊天列表点头像进资料，返回回列表
            else if ("search".equals(profileOrigin)) showSearch(searchOriginTab);
            else if ("momentsnotices".equals(profileOrigin)) showMomentsNotices();
            else showTab("contacts"); // 通讯录进资料页，返回回通讯录（微信逻辑）
        }
        else if ("friendsettings".equals(screen)) showProfile();
        else if ("remark".equals(screen)) showProfile();
        else if ("settings".equals(screen)) {
            if (settingsContact != null) showChatInfo(); else showTab("me");
        }
        else if ("voicesettings".equals(screen)) {
            if ("chatinfo".equals(voiceSettingsOrigin)) showChatInfo();
            else showLab();
        }
        else if ("lab".equals(screen) || "favorites".equals(screen) || "about".equals(screen)
                || "usage".equals(screen) || "wallet".equals(screen)) showTab("me");
        else if ("todo".equals(screen) && "diary-detail".equals(tdView)) { tdView = "my-diary"; showTodo(); }
        else if ("todo".equals(screen)) { tdMusicStop(); showList(); }
        else if ("groupcreate".equals(screen) || "addfriend".equals(screen)) showTab(currentTab);
        else if ("historysearch".equals(screen)) showChatInfo();
        else if ("lightbox".equals(screen)) {
            if (lightboxReturnView != null) {
                View returnView = lightboxReturnView;
                String returnScreen = lightboxReturnScreen;
                lightboxReturnView = null;
                lightboxReturnScreen = null;
                if (lightboxReturnCurrent != null) current = lightboxReturnCurrent;
                lightboxReturnCurrent = null;
                screen = returnScreen == null ? "wechat" : returnScreen;
                setRoot(returnView);
                if ("moments".equals(screen) && momentsScrollView != null
                        && momentsRestoreY >= 0) {
                    final int y = momentsRestoreY;
                    momentsRestoreY = -1;
                    momentsScrollView.post(() -> momentsScrollView.scrollTo(0, y));
                }
                lightboxFromMoments = false;
            } else if (lightboxFromHistory) { lightboxFromHistory = false; showHistorySearch(current); }
            else if (momentsFilter != null || lightboxFromMoments) showMomentsOf(momentsFilter);
            else openChat(current);
        }
        else if ("capturepreview".equals(screen)) cancelCapture();
        else if ("videoplayer".equals(screen)) { if (videoFromHistory) { videoFromHistory = false; showHistorySearch(current); } else openChat(current); }
        else showList();
    }

    private boolean appForeground = true;

    @Override protected void onResume() {
        super.onResume(); appForeground = true; maybeWeeklyMemorySummary(); maybeCatMoments();
        if (prefs != null) ProactiveReceiver.onAppOpened(this);
        if ("chat".equals(screen) && current != null && prefs != null) markChatRead(current);
        if ("todo".equals(screen) && prefs != null) {
            SyncClient.syncOnEnter(this, prefs, (ok, msg, changed) -> {
                if (ok && changed && "todo".equals(screen) && tdEditId < 0
                        && !"write-diary".equals(tdView) && !"add-task".equals(tdView))
                    showTodo();
            });
        }
    }
    @Override protected void onPause() { super.onPause(); appForeground = false; }

    private void notifyMessage(Contact c, String text) { notifyMessage(c, text, null); }

    private void notifyMessage(Contact c, String text, String senderName) {
        if (appForeground && "chat".equals(screen) && current == c) return;
        // 消息免打扰 / 折叠该聊天：默认不弹；群里开了「以下消息仍通知」且命中 @我/@所有人 才弹
        boolean muted = prefs.getBoolean("mute_" + c.id, false)
                || (isGroup(c) && prefs.getBoolean("group_fold", false));
        if (muted) {
            boolean still = false;
            if (isGroup(c) && text != null) {
                if (prefs.getBoolean("group_still_at_me", true)
                        && (text.contains("@" + myGroupNick()) || text.contains("@怡宝")))
                    still = true;
                if (prefs.getBoolean("group_still_at_all", true)
                        && text.contains("@所有人")) still = true;
            }
            if (!still) return;
        }
        try {
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                android.app.NotificationChannel ch = new android.app.NotificationChannel(
                        "niannian_msg", "念念消息", android.app.NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            intent.putExtra("open_contact", c.id);
            android.app.PendingIntent pi = android.app.PendingIntent.getActivity(this, c.id.hashCode(), intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
                            | android.app.PendingIntent.FLAG_IMMUTABLE);
            String body = (isGroup(c) && mentionsMe(text) ? "[有人@我] " : "")
                    + text.replaceAll("\\[表情包:[^\\]]+\\]", "[表情]")
                    .replaceAll("\\[画图:[\\s\\S]*?\\]", "[图片]");
            if (body.length() > 60) body = body.substring(0, 60) + "…";
            android.app.Notification.Builder b = android.os.Build.VERSION.SDK_INT >= 26
                    ? new android.app.Notification.Builder(this, "niannian_msg")
                    : new android.app.Notification.Builder(this);
            b.setSmallIcon(android.R.drawable.sym_action_chat)
                    .setContentTitle(senderName != null && isGroup(c)
                            ? senderName + " · " + displayName(c) : displayName(c))
                    .setContentText(body)
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            nm.notify(c.id.hashCode(), b.build());
        } catch (Exception ignored) {}
    }

    private static final String[] WEEKDAYS =
            {"星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六"};

    /** 与今天相差几天（本地时区，按日历日算，跨月跨年正确）。 */
    private int dayDiff(long t) {
        java.util.Calendar a = java.util.Calendar.getInstance();
        java.util.Calendar b = java.util.Calendar.getInstance();
        b.setTimeInMillis(t);
        a.set(java.util.Calendar.HOUR_OF_DAY, 0); a.set(java.util.Calendar.MINUTE, 0);
        a.set(java.util.Calendar.SECOND, 0); a.set(java.util.Calendar.MILLISECOND, 0);
        b.set(java.util.Calendar.HOUR_OF_DAY, 0); b.set(java.util.Calendar.MINUTE, 0);
        b.set(java.util.Calendar.SECOND, 0); b.set(java.util.Calendar.MILLISECOND, 0);
        return (int) Math.round((a.getTimeInMillis() - b.getTimeInMillis()) / 86400000.0);
    }

    /** 聊天列表时间：今天时分 / 昨天 / 一周内星期几 / 同年M月d日 / 往年带年份。 */
    private String formatListTime(long t) {
        if (t <= 0) return "";
        int d = dayDiff(t);
        if (d <= 0) return new java.text.SimpleDateFormat("HH:mm", Locale.CHINA)
                .format(new java.util.Date(t));
        if (d == 1) return "昨天";
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(t);
        if (d < 7) return WEEKDAYS[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1];
        boolean sameYear = cal.get(java.util.Calendar.YEAR)
                == java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        return new java.text.SimpleDateFormat(sameYear ? "M月d日" : "yyyy年M月d日",
                Locale.CHINA).format(cal.getTime());
    }

    /** 聊天内时间标签：今天时分 / 昨天时分 / 星期几时分 / 日期时分。 */
    private String formatMsgTime(long t) {
        String hm = new java.text.SimpleDateFormat("HH:mm", Locale.CHINA)
                .format(new java.util.Date(t));
        int d = dayDiff(t);
        if (d <= 0) return hm;
        if (d == 1) return "昨天 " + hm;
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(t);
        if (d < 7) return WEEKDAYS[cal.get(java.util.Calendar.DAY_OF_WEEK) - 1] + " " + hm;
        boolean sameYear = cal.get(java.util.Calendar.YEAR)
                == java.util.Calendar.getInstance().get(java.util.Calendar.YEAR);
        return new java.text.SimpleDateFormat(
                (sameYear ? "M月d日" : "yyyy年M月d日") + " HH:mm", Locale.CHINA)
                .format(cal.getTime());
    }

    private String lastMessage(Contact c) {
        String draft = prefs.getString("draft_" + c.id, "").trim();
        if (!draft.isEmpty()) return "[草稿] " + draft;
        JSONArray h = history(c.id);
        if (h.length() == 0) return c.last;
        JSONObject o = h.optJSONObject(h.length() - 1);
        if (o == null) return c.last;
        String content = o.optString("content", c.last);
        if ("system".equals(o.optString("role"))) return content;
        String senderPrefix = "";
        if (isGroup(c) && "assistant".equals(o.optString("role"))
                && !o.optString("senderName").isEmpty())
            senderPrefix = o.optString("senderName") + "：";
        if (o.optBoolean("voice", false)) return senderPrefix + "[语音]";
        if (content.startsWith("[表情包:")) return senderPrefix + "[表情]";
        if (content.startsWith("[视频]")) return senderPrefix + "[视频]";
        if (content.startsWith("[图片")) return senderPrefix + "[图片]";
        java.util.List<String> parts = splitReply(
                content.replaceAll("\\[画图:[\\s\\S]*?\\]", ""));
        String atPrefix = "";
        if (isGroup(c) && unreadOf(c) > 0) {
            JSONArray hh = history(c.id);
            long lr = prefs.getLong("last_read_" + c.id, 0);
            for (int i = 0; i < hh.length(); i++) {
                JSONObject oo = hh.optJSONObject(i);
                if (oo != null && "assistant".equals(oo.optString("role"))
                        && oo.optLong("time", 0) > lr
                        && mentionsMe(oo.optString("content", ""))) {
                    atPrefix = "[有人@我] "; break;
                }
            }
        }
        return atPrefix + senderPrefix
                + (parts.isEmpty() ? "[图片]" : parts.get(parts.size() - 1));
    }

    private int totalUnread() {
        int total = 0;
        for (Contact c : contacts)
            if (!prefs.getBoolean("mute_" + c.id, false)
                    && !prefs.getBoolean("deleted_" + c.id, false)) total += unreadOf(c);
        return total;
    }
    private long lastMsgTime(Contact c) {
        JSONArray h = history(c.id);
        long t = 0;
        for (int i = 0; i < h.length(); i++) {
            JSONObject o = h.optJSONObject(i);
            if (o != null) t = Math.max(t, o.optLong("time", 0));
        }
        return t;
    }
    private int unreadOf(Contact c) {
        if (prefs.getBoolean("manual_unread_" + c.id, false)) return Math.max(1, unreadCountRaw(c));
        return unreadCountRaw(c);
    }
    private int unreadCountRaw(Contact c) {
        JSONArray h = history(c.id);
        if (h.length() == 0)
            return prefs.getBoolean("read_" + c.id, false) ? 0 : c.unread;
        long lastRead = prefs.getLong("last_read_" + c.id, 0);
        int n = 0;
        for (int i = 0; i < h.length(); i++) {
            JSONObject o = h.optJSONObject(i);
            long mt = o == null ? 0 : o.optLong("time", 0);
            if (o != null && "assistant".equals(o.optString("role"))
                    && (mt > lastRead || (mt == 0 && lastRead == 0)))
                n += Math.max(1, splitReply(o.optString("content", "")).size());
        }
        return n;
    }

    private String lastTimeOf(Contact c) {
        JSONArray h = history(c.id);
        if (h.length() == 0) return c.time;
        for (int i = h.length() - 1; i >= 0; i--) {
            JSONObject o = h.optJSONObject(i);
            long t = o == null ? 0 : o.optLong("time", 0);
            if (t > 0) return formatListTime(t);
        }
        return c.time;
    }

    /** 看过即已读：把已读水位抬到最新一条小猫消息，红点清零。 */
    private void markChatRead(Contact c) {
        long latest = System.currentTimeMillis();
        JSONArray h = history(c.id);
        for (int i = 0; i < h.length(); i++) {
            JSONObject o = h.optJSONObject(i);
            if (o != null) latest = Math.max(latest, o.optLong("time", 0));
        }
        prefs.edit().putBoolean("read_" + c.id, true)
                .putBoolean("manual_unread_" + c.id, false)
                .remove("hidden_at_" + c.id)
                .putLong("last_read_" + c.id, latest).apply();
    }

    private void showList() { showTab("wechat"); }

    private void showTab(String tab) {
        screen = "list";
        currentTab = tab;
        emojiPanelOpen = false; plusPanelOpen = false;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());

        if ("wechat".equals(tab)) {
            int total = totalUnread();
            root.addView(topBar(total > 0 ? "微信(" + total + ")" : "微信", false,
                    v -> showPlusMenu(v), "＋"));

            TextView search = tv("搜索", 14, GREY, false);
            search.setGravity(Gravity.CENTER);
            search.setBackground(glassTheme() ? glassState(18, 185) : round(Color.WHITE, 18));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(36));
            sp.setMargins(dp(14), dp(2), dp(14), dp(8));
            search.setLayoutParams(sp);
            search.setOnClickListener(v -> showSearch("wechat"));
            root.addView(search);

            ScrollView scroll = new ScrollView(this);
            scroll.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            openSwipeContent = null; openSwipeActions = null; // 重建列表，旧行引用作废
            scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> {
                if (y != oy) closeOpenSwipe(); // 滚动列表自动收起左滑按钮
            });
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            if (!glassTheme()) list.setBackgroundColor(cardColor());
            for (Contact c : visibleContacts()) list.addView(contactRow(c));
            scroll.addView(list);
            root.addView(scroll);
        } else if ("contacts".equals(tab)) {
            root.addView(topBar("通讯录", false, v -> showPlusMenu(v), "＋"));
            TextView csearch = tv("搜索", 14, GREY, false);
            csearch.setGravity(Gravity.CENTER);
            csearch.setBackground(glassTheme() ? glassState(18, 185) : round(Color.WHITE, 18));
            LinearLayout.LayoutParams csp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(36));
            csp.setMargins(dp(14), dp(2), dp(14), dp(8));
            csearch.setLayoutParams(csp);
            csearch.setOnClickListener(v -> showSearch("contacts"));
            root.addView(csearch);
            FrameLayout frame = new FrameLayout(this);
            frame.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            ScrollView scroll = new ScrollView(this);
            scroll.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            if (!glassTheme()) list.setBackgroundColor(cardColor());
            String[][] entries = {{"＋", "新的朋友"}, {"💬", "仅聊天的朋友"},
                    {"👥", "群聊"}, {"🏷", "标签"}};
            for (String[] e : entries) list.addView(contactEntryRow(e[0], e[1]));
            java.util.List<Contact> sorted = new ArrayList<>();
            for (Contact c : visibleContacts())
                if (!isGroup(c) || prefs.getBoolean("group_saved_contacts", false))
                    sorted.add(c);
            java.util.Collections.sort(sorted, (a, b) -> {
                int cmp = contactLetter(a).compareTo(contactLetter(b));
                return cmp != 0 ? cmp : compareByRemark(displayName(a), displayName(b));
            });
            String lastLetter = "";
            final java.util.Map<String, View> letterHeads = new java.util.HashMap<>();
            for (Contact c : sorted) {
                String letter = contactLetter(c);
                if (!letter.equals(lastLetter)) {
                    lastLetter = letter;
                    TextView head = tv(letter, 14, GREY, false);
                    if (!glassTheme()) head.setBackgroundColor(BG);
                    head.setPadding(dp(16), dp(6), dp(16), dp(6));
                    list.addView(head);
                    letterHeads.put(letter, head);
                }
                list.addView(contactRowSimple(c));
            }
            scroll.addView(list);
            frame.addView(scroll);
            LinearLayout index = new LinearLayout(this);
            index.setOrientation(LinearLayout.VERTICAL);
            index.setGravity(Gravity.CENTER);
            FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(22),
                    ViewGroup.LayoutParams.MATCH_PARENT);
            ip.gravity = Gravity.END;
            index.setLayoutParams(ip);
            String[] letters = {"↑","☆","A","B","C","D","E","F","G","H","I","J","K","L","M",
                    "N","O","P","Q","R","S","T","U","V","W","X","Y","Z","#"};
            for (String letter : letters) {
                TextView lt = tv(letter, 11, GREY, false);
                lt.setGravity(Gravity.CENTER);
                lt.setPadding(0, dp(1), 0, dp(1));
                // 微信：点/滑字母索引跳到对应分组
                lt.setOnClickListener(v -> {
                    View head = letterHeads.get(letter);
                    if (head != null) scroll.post(() -> scroll.smoothScrollTo(0, head.getTop()));
                    else if ("↑".equals(letter)) scroll.post(() -> scroll.smoothScrollTo(0, 0));
                });
                index.addView(lt);
            }
            index.setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == MotionEvent.ACTION_MOVE
                        || e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    int idx = (int) (e.getY() / Math.max(1, v.getHeight()) * letters.length);
                    if (idx >= 0 && idx < letters.length) {
                        View head = letterHeads.get(letters[idx]);
                        if (head != null) scroll.scrollTo(0, head.getTop());
                        else if (idx == 0) scroll.scrollTo(0, 0);
                    }
                    return true;
                }
                return false;
            });
            frame.addView(index);
            root.addView(frame);
        } else if ("discover".equals(tab)) {
            root.addView(topBar("发现", false, v -> toast("小猫们都在朋友圈里啦"), "＋"));
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            box.addView(discoverRowBadge(R.drawable.icon_moments, "朋友圈", momentsUnreadCount(), v -> { momentsFromNotices = false; showMoments(); }));
            LinearLayout gap1 = new LinearLayout(this);
            gap1.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(10)));
            box.addView(gap1);
            box.addView(discoverRow(R.drawable.icon_music, "听一听",
                    v -> { openChat(contacts.get(0)); input.setText("陪我听听歌聊聊天吧"); }));
            box.addView(discoverRow(R.drawable.icon_game, "游戏",
                    v -> showGames()));
            root.addView(box);
        } else {
            root.addView(topBar("我", false, null, ""));
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

            LinearLayout me = new LinearLayout(this);
            me.setOrientation(LinearLayout.HORIZONTAL);
            me.setGravity(Gravity.CENTER_VERTICAL);
            if (glassTheme()) { me.setBackground(glassInset(20, 200, 14, 4)); me.setElevation(dp(2)); }
            else me.setBackgroundColor(cardColor());
            me.setPadding(dp(glassTheme() ? 28 : 16), dp(14), dp(glassTheme() ? 28 : 16), dp(14));
            me.addView(avatarView(R.drawable.avatar_yibao, 58));
            LinearLayout names = new LinearLayout(this);
            names.setOrientation(LinearLayout.VERTICAL);
            names.setPadding(dp(14), 0, 0, 0);
            names.addView(tv("怡宝", 19, TEXT, true));
            TextView sign = tv("静谧慢节奏，安安稳稳过小日子", 13, GREY, false);
            sign.setPadding(0, dp(4), 0, 0);
            names.addView(sign);
            me.addView(names);
            box.addView(me);

            box.addView(menuRow("主题", themeName(),
                    v -> showThemePicker()));
            box.addView(menuRow("API 设置", "local".equals(providerFor(null)) ? "本地小猫" : hasApi(null) ? "已接入 · " + currentModelLabel(null) : currentModelLabel(null),
                    v -> showSettings()));
            box.addView(menuRow("用量", "每个渠道还剩多少", v -> showUsage()));
            box.addView(menuRow("小钱包", "念念的惊喜钱包 · 测试版", v -> showWallet()));
            box.addView(menuRow("我的收藏", "长按消息收藏", v -> showFavorites()));
            box.addView(menuRow("实验室", "待办同步/语音/塔罗计划/后台权限", v -> showLab()));
            boolean anyDeleted = false;
            for (Contact c : contacts) if (prefs.getBoolean("deleted_" + c.id, false)) anyDeleted = true;
            if (anyDeleted) {
                box.addView(menuRow("把小猫朋友找回来", "恢复", v -> {
                    SharedPreferences.Editor e = prefs.edit();
                    for (Contact c : contacts) e.putBoolean("deleted_" + c.id, false);
                    e.apply();
                    toast("小猫们都回来啦");
                    showTab("me");
                }));
            }
            box.addView(menuRow("关于念念", "v" + appVersionName(), v -> showAbout()));
            root.addView(box);
        }

        root.addView(bottomTabs(tab));
        setRoot(root);
    }

    private String appVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) { return ""; }
    }

    private void showAbout() {
        screen = "about";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar("关于念念", true, null, ""));
        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(24), dp(20), dp(24));
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView icon = new ImageView(this);
        try { icon.setImageDrawable(getPackageManager().getApplicationIcon(getPackageName())); }
        catch (Exception ignored) {}
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(84), dp(84)));
        box.addView(icon);
        TextView name = tv("念念", 22, TEXT, true);
        name.setPadding(0, dp(12), 0, 0);
        box.addView(name);
        TextView ver = tv("版本 v" + appVersionName(), 14, GREY, false);
        ver.setPadding(0, dp(4), 0, 0);
        box.addView(ver);
        TextView intro = tv("念念是独立的小猫聊天 App，不是 Muse 本人哦。\n新版会放到固定地址，点下面就能在 App 里下载覆盖安装，聊天记录和设置都不会丢。",
                14, GREY, false);
        intro.setGravity(Gravity.CENTER);
        intro.setLineSpacing(dp(3), 1f);
        intro.setPadding(0, dp(16), 0, 0);
        box.addView(intro);
        TextView status = tv("", 14, GREY, false);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(10), 0, 0);
        Button checkUpdate = bigButton("检查更新", GREEN, Color.WHITE);
        checkUpdate.setOnClickListener(v -> {
            String url = prefs.getString("update_url",
                    "https://raw.githubusercontent.com/yibao518/niannian-app/main/update.json");
            status.setText("正在看看有没有新版……");
            checkForUpdate(url, status);
        });
        box.addView(checkUpdate);
        box.addView(status);
        scroll.addView(box);
        root.addView(scroll);
        setRoot(root);
    }

    private void showTodoPanel() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(20), dp(24), dp(20));
        TextView title = tv("最近", 16, GREY, false);
        title.setGravity(Gravity.CENTER);
        box.addView(title);
        LinearLayout entry = new LinearLayout(this);
        entry.setOrientation(LinearLayout.VERTICAL);
        entry.setGravity(Gravity.CENTER_HORIZONTAL);
        entry.setPadding(0, dp(20), 0, dp(6));
        entry.addView(tdImg(R.drawable.td_cat_icon_0, 76, 64));
        TextView label = tv("待办小猫", 14, TEXT, false);
        label.setPadding(0, dp(8), 0, 0);
        entry.addView(label);
        box.addView(entry);
        android.app.AlertDialog dlg = new android.app.AlertDialog.Builder(this)
                .setView(box).create();
        entry.setOnClickListener(v -> { dlg.dismiss(); showTodo(); });
        dlg.show();
    }

    // ===== 待办小猫（复刻 todolist 空间外观，数据本地独立） =====
    private static final int TD_INK = Color.rgb(23, 23, 23);
    private static final int TD_DIM = Color.rgb(111, 111, 111);
    private static final int TD_SOFT = Color.rgb(228, 228, 224);
    private static final int TD_ALT = Color.rgb(243, 243, 240);
    private static final int TD_BG = Color.rgb(251, 251, 249);
    private static final String[] TD_CATS = {"作业", "雅思", "比赛", "生活", "日常"};
    private static final String[] TD_MOODS = {"开心", "平静", "满足", "累累的", "有点丧", "兴奋"};
    private static final String[] TD_POKE = {
        "喵～摸到啦，今天也一起加油", "呼噜呼噜……勾完一件就摸一下",
        "小猫认证：怡宝很棒", "慢慢来，一件一件勾掉就好"};
    private String tdView = "home";
    private String tdFilter = "all";
    private String tdCat = "全部类别";
    private boolean tdCatOpen = false, tdCatRowOpen = false, tdClassOpen = false;
    private String tdSearch = "", tdSelDate = null, tdWeekAnchor = null, tdNotice = "";
    private int tdPoke = -1;
    private boolean tdConfirmClear = false, tdPlusOpen = false, tdShowMore = false;
    private long tdEditId = -1, tdConfirmDelId = -1;
    private String tdVocabRange = "week", tdVocabMonthKey = null, tdDiaryDate = null, tdDiaryMood = "";
    // 按月查看（月度汇总）所选月 yyyy-MM，默认本月，只在近 12 个月窗口内；
    // 与打卡日历的 tdVocabMonthKey 分开，点柱选月不跳日历，日历照样左右滑切月。
    private String tdVocabSummaryMonthKey = null;
    private boolean tdVocabSummaryTip = false, tdVocabSummaryTipDuration = false;
    // 月度汇总当前页的图表与数字控件引用：点柱/横滑原地更新，不重绘整页，
    // 不跳滚动位置、明细浮层保留。
    private TdChart tdMonthBarChart, tdMonthDurChart;
    private java.util.List<String> tdMonthKeys;
    private java.util.List<int[]> tdMonthData;
    private TextView tdMonthLearnLabel, tdMonthLearnNum, tdMonthRevLabel, tdMonthRevNum;
    private TextView tdMonthSumTv, tdMonthDurSelTv;
    private String tdAddTitle = "", tdAddDate = null, tdAddCat = "日常";
    private Typeface tdFont;
    private android.animation.ObjectAnimator tdCdAnim;
    private ImageView tdCdView;
    private TextView tdMusicLabel;

    private Typeface tdTypeface() {
        if (tdFont == null) {
            try { tdFont = Typeface.createFromAsset(getAssets(), "fonts/zcool.ttf"); }
            catch (Exception e) { tdFont = Typeface.DEFAULT_BOLD; }
        }
        return tdFont;
    }

    private TextView tdTv(String s, float size, int color, boolean display) {
        TextView t = tv(s, size, color, false);
        if (display) t.setTypeface(tdTypeface());
        t.setIncludeFontPadding(false);
        return t;
    }

    // 空间 CSS 行高（px≈dp）：text-xs 12/16、text-sm 14/20、text-lg 18/28 等，
    // Android 默认行高+fontPadding 明显更松，逐处按空间 leading 钉住。
    private TextView tdLine(TextView t, float leadingDp) {
        t.setIncludeFontPadding(false);
        if (android.os.Build.VERSION.SDK_INT >= 28) t.setLineHeight(dp(leadingDp));
        else t.setLineSpacing(dp(leadingDp) - t.getTextSize() * 1.2f, 1f);
        return t;
    }

    private TextView tdText(String s, float size, int color, boolean bold, float leading) {
        return tdLine(tv(s, size, color, bold), leading);
    }

    // 空间徽章：rounded-full px-2.5 py-0.5 text-xs font-medium（12/16）
    private TextView tdBadge(String label, int bg, int fg) {
        TextView t = tdText(label, 12, fg, false, 16);
        t.setSingleLine(true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(999)); g.setColor(bg);
        t.setBackground(g);
        t.setPadding(dp(10), dp(2), dp(10), dp(2));
        return t;
    }

    private Drawable tdDotBg() {
        int cell = dp(21);
        Bitmap bmp = Bitmap.createBitmap(cell, cell, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(TD_BG);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.argb(51, 23, 23, 23));
        c.drawCircle(0, 0, dp(1.4f), p);
        c.drawCircle(cell, 0, dp(1.4f), p);
        c.drawCircle(0, cell, dp(1.4f), p);
        c.drawCircle(cell, cell, dp(1.4f), p);
        c.drawCircle(cell / 2f, cell / 2f, dp(1.4f), p);
        BitmapDrawable d = new BitmapDrawable(getResources(), bmp);
        d.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        return d;
    }

    private Drawable tdStickerBg(float radius, int shadowDp) {
        GradientDrawable card = new GradientDrawable();
        card.setColor(Color.WHITE);
        card.setCornerRadius(dp(radius));
        card.setStroke(dp(2), TD_INK);
        GradientDrawable shadow = new GradientDrawable();
        shadow.setColor(TD_INK);
        shadow.setCornerRadius(dp(radius));
        android.graphics.drawable.LayerDrawable layers =
                new android.graphics.drawable.LayerDrawable(new Drawable[]{shadow, card});
        layers.setLayerInset(0, dp(shadowDp), dp(shadowDp), 0, 0);
        layers.setLayerInset(1, 0, 0, dp(shadowDp), dp(shadowDp));
        return layers;
    }

    private LinearLayout tdCard(float radius, int shadowDp) {
        return tdCardStar(radius, shadowDp, 0, 0, 0, 0, 0);
    }

    // sticker 卡 + 半调星装饰（画在卡底之上、内容之下，同空间 absolute 星 + relative 内容）
    private LinearLayout tdCardStar(float radius, int shadowDp, final int starSize,
                                    final int starX, final int starY,
                                    final float starRot, final int starAlpha) {
        LinearLayout card = new LinearLayout(this) {
            @Override protected void dispatchDraw(Canvas c) {
                if (starSize > 0) {
                    try {
                        android.graphics.Bitmap bmp = android.graphics.BitmapFactory
                                .decodeResource(getResources(), R.drawable.td_halftone_star);
                        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                        paint.setAlpha(starAlpha);
                        float sx = starX <= -10000 ? dp(starX + 10000)
                                : starX < 0 ? getWidth() - dp(shadowDp) + dp(starX) : dp(starX);
                        c.save();
                        c.rotate(starRot, sx + dp(starSize / 2f), dp(starY + starSize / 2f));
                        c.clipRect(0, 0, getWidth() - dp(shadowDp), getHeight() - dp(shadowDp));
                        c.drawBitmap(bmp, null, new android.graphics.RectF(
                                sx, dp(starY), sx + dp(starSize), dp(starY + starSize)), paint);
                        c.restore();
                    } catch (Exception ignored) {}
                }
                super.dispatchDraw(c);
            }
        };
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(tdStickerBg(radius, shadowDp));
        int pad = dp(16) + dp(shadowDp);
        card.setPadding(dp(16), dp(16), pad, pad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(14);
        card.setLayoutParams(lp);
        return card;
    }

    private ImageView tdImg(int res, int wDp, int hDp) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(wDp), dp(hDp)));
        return iv;
    }

    private TextView tdChip(String label, boolean active, View.OnClickListener click) {
        TextView t = tdText(label, 14, active ? Color.WHITE : TD_DIM, false, 20);
        t.setSingleLine(true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(999));
        g.setColor(active ? TD_INK : Color.WHITE);
        g.setStroke(dp(2), active ? TD_INK : TD_SOFT);
        t.setBackground(g);
        t.setPadding(dp(12), dp(6), dp(12), dp(6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(6); lp.bottomMargin = dp(6);
        t.setLayoutParams(lp);
        if (click != null) t.setOnClickListener(click);
        return t;
    }

    private TextView tdPill(String label, int bg, int fg) {
        TextView t = tdText(label, 11, fg, false, 15);
        t.setSingleLine(true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(999)); g.setColor(bg);
        t.setBackground(g);
        t.setPadding(dp(8), dp(2), dp(8), dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(6);
        t.setLayoutParams(lp);
        return t;
    }

    private EditText tdInput(String hint, String value, boolean multi) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setTextSize(15);
        e.setIncludeFontPadding(false);
        if (android.os.Build.VERSION.SDK_INT >= 28) e.setLineHeight(dp(22));
        e.setTextColor(TD_INK);
        e.setHintTextColor(TD_DIM);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.WHITE);
        g.setCornerRadius(dp(16));
        g.setStroke(dp(2), TD_INK);
        e.setBackground(g);
        e.setPadding(dp(14), dp(10), dp(14), dp(10));
        if (multi) { e.setMinLines(6); e.setGravity(Gravity.TOP); }
        else e.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(10);
        e.setLayoutParams(lp);
        return e;
    }

    private TextView tdBlackBtn(String label, View.OnClickListener click) {
        boolean paw = label.startsWith("🐾");
        if (paw) label = label.replace("🐾", "").trim();
        TextView t = tdText(label, 14, Color.WHITE, false, 20);
        t.setGravity(Gravity.CENTER);
        GradientDrawable main = new GradientDrawable();
        main.setColor(TD_INK); main.setCornerRadius(dp(999));
        main.setStroke(dp(2), TD_INK);
        GradientDrawable shadow = new GradientDrawable();
        shadow.setColor(TD_INK); shadow.setCornerRadius(dp(999));
        android.graphics.drawable.LayerDrawable layers =
                new android.graphics.drawable.LayerDrawable(new Drawable[]{shadow, main});
        layers.setLayerInset(0, dp(3), dp(3), 0, 0);
        layers.setLayerInset(1, 0, 0, dp(3), dp(3));
        t.setBackground(layers);
        t.setPadding(dp(18), dp(7), dp(18) + dp(3), dp(7) + dp(3));
        if (paw) {
            try {
                android.graphics.drawable.Drawable d = getResources()
                        .getDrawable(R.drawable.td_paw_solid, null).mutate();
                d.setColorFilter(Color.WHITE, android.graphics.PorterDuff.Mode.SRC_IN);
                d.setBounds(0, 0, dp(15), dp(15));
                t.setCompoundDrawables(d, null, null, null);
                t.setCompoundDrawablePadding(dp(6));
            } catch (Exception ignored) {}
        }
        t.setOnClickListener(click);
        return t;
    }

    private TextView tdWhiteBtn(String label, View.OnClickListener click) {
        TextView t = tdText(label, 14, TD_INK, false, 20);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.WHITE); g.setCornerRadius(dp(999)); g.setStroke(dp(2), TD_INK);
        t.setBackground(g);
        t.setPadding(dp(14), dp(6), dp(14), dp(6));
        t.setOnClickListener(click);
        return t;
    }

    // 空间次级输入：rounded-2xl border-2 border-soft px-3 py-2 text-sm
    private void tdSoftInput(EditText e) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.WHITE); g.setCornerRadius(dp(16)); g.setStroke(dp(2), TD_SOFT);
        e.setBackground(g);
        e.setTextSize(14);
        e.setPadding(dp(12), dp(8), dp(12), dp(8));
        if (android.os.Build.VERSION.SDK_INT >= 28) e.setLineHeight(dp(20));
    }

    // 空间编辑态输入：rounded-xl px-3 py-2 text-sm，标题 border-ink、备注 border-soft
    private void tdEditInput(EditText e, boolean inkBorder) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.WHITE); g.setCornerRadius(dp(12));
        g.setStroke(dp(2), inkBorder ? TD_INK : TD_SOFT);
        e.setBackground(g);
        e.setTextSize(14);
        e.setPadding(dp(12), dp(8), dp(12), dp(8));
        if (android.os.Build.VERSION.SDK_INT >= 28) e.setLineHeight(dp(20));
        ((LinearLayout.LayoutParams) e.getLayoutParams()).bottomMargin = dp(8); // gap-2
    }

    private String tdToday() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    // org.json 的 optString 读到 JSON null 返回字符串 "null" 而非空串：
    // 同步回来的 due_time/completed_date 空值是真 null，不归一化就会显示
    // 「null 前」，且 completed_date="null" 字符串比较大于日期、被误判为
    // 今天之后，往日已完成不归档。待办页所有字符串读取走这里。
    private String tdStr(JSONObject o, String key) {
        if (o == null) return "";
        Object v = o.opt(key);
        if (v == null || v == JSONObject.NULL) return "";
        String s = String.valueOf(v);
        return "null".equals(s) ? "" : s;
    }

    // 勾选完成当天留在首页，第二天起只进「已完成」；旧数据已勾选无完成日期的视为往日完成
    private boolean tdArchivedDone(JSONObject t, String today) {
        if (!t.optBoolean("done")) return false;
        String cd = tdStr(t, "completed_date").trim();
        if (!cd.matches("\\d{4}-\\d{2}-\\d{2}")) return true;
        return cd.compareTo(today) < 0;
    }

    private java.util.Calendar tdParse(String key) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        try {
            String[] p = key.split("-");
            c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]), 0, 0, 0);
            c.set(java.util.Calendar.MILLISECOND, 0);
        } catch (Exception ignored) {}
        return c;
    }

    private String tdKey(java.util.Calendar c) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    private String tdShift(String key, int days) {
        java.util.Calendar c = tdParse(key);
        c.add(java.util.Calendar.DAY_OF_MONTH, days);
        return tdKey(c);
    }

    private int tdDiff(String from, String to) {
        return (int) Math.round((tdParse(to).getTimeInMillis() - tdParse(from).getTimeInMillis()) / 86400000.0);
    }

    private String tdFormatCn(String key) {
        java.util.Calendar c = tdParse(key);
        String[] wd = {"日", "一", "二", "三", "四", "五", "六"};
        return (c.get(java.util.Calendar.MONTH) + 1) + "月" + c.get(java.util.Calendar.DAY_OF_MONTH)
                + "日（周" + wd[c.get(java.util.Calendar.DAY_OF_WEEK) - 1] + "）";
    }

    private String tdRelative(String key, String today) {
        int diff = tdDiff(today, key);
        if (diff == 0) return "今天";
        if (diff == 1) return "明天";
        if (diff == 2) return "后天";
        if (diff < 0) return "逾期 " + (-diff) + " 天";
        return "还有 " + diff + " 天";
    }

    private String tdMondayOf(String key) {
        java.util.Calendar c = tdParse(key);
        int offset = (c.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7;
        return tdShift(key, -offset);
    }

    // ---- 数据 ----
    private JSONArray tdLoad(String prefKey) {
        try {
            String raw = prefs.getString(prefKey, "");
            if (!raw.isEmpty()) {
                JSONArray arr = new JSONArray(raw);
                tdScrubNulls(arr);
                return arr;
            }
        } catch (Exception ignored) {}
        return null;
    }

    // 旧版本把 JSON null 存成了字符串 "null"（due_time/completed_date 等），
    // 读出来时递归洗成空串，界面与过滤都不再被它骗；下次保存/同步即落盘修正。
    private void tdScrubNulls(Object node) {
        try {
            if (node instanceof JSONObject) {
                JSONObject o = (JSONObject) node;
                java.util.Iterator<String> keys = o.keys();
                java.util.List<String> ks = new java.util.ArrayList<>();
                while (keys.hasNext()) ks.add(keys.next());
                for (String k : ks) {
                    Object v = o.opt(k);
                    if ("null".equals(v)) o.put(k, "");
                    else tdScrubNulls(v);
                }
            } else if (node instanceof JSONArray) {
                JSONArray a = (JSONArray) node;
                for (int i = 0; i < a.length(); i++) {
                    Object v = a.opt(i);
                    if ("null".equals(v)) a.put(i, "");
                    else tdScrubNulls(v);
                }
            }
        } catch (Exception ignored) {}
    }

    // 本地增删改统一走这里：SyncClient.prepareSave 补 sync_id、给改过的记录
    // 盖 updated_at、把消失的记录转 deleted 墓碑；然后防抖推送（没填令牌不联网）。
    private void tdSave(String prefKey, JSONArray arr) {
        synchronized (SyncClient.DATA_LOCK) {
            JSONArray prepared = SyncClient.prepareSave(prefKey, tdLoad(prefKey), arr);
            prefs.edit().putString(prefKey, prepared.toString()).apply();
        }
        SyncClient.schedulePush(this, prefs);
    }

    // 种子/迁移等非用户改动走这里：不盖时间戳、不触发推送。
    private void tdSaveQuiet(String prefKey, JSONArray arr) {
        synchronized (SyncClient.DATA_LOCK) {
            prefs.edit().putString(prefKey, arr.toString()).apply();
        }
    }

    // UI 只看没删的；墓碑留在原始数组里等同步，界面上不显示也不计数。
    private JSONArray tdVisible(JSONArray arr) {
        JSONArray out = new JSONArray();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && !o.optBoolean("deleted")) out.put(o);
        }
        return out;
    }

    private long tdRawMaxTaskId() {
        JSONArray arr = tdLoad("td_tasks");
        long max = 0;
        if (arr != null) for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null) max = Math.max(max, o.optLong("id"));
        }
        return max;
    }

    private JSONObject tdTask(long id, String date, String title, String note,
                              String cat, boolean starred, String due, boolean done) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id); o.put("date", date); o.put("title", title);
            o.put("note", note); o.put("category", cat); o.put("starred", starred);
            o.put("due_time", due); o.put("done", done);
        } catch (Exception ignored) {}
        return o;
    }

    private JSONArray tdTasks() {
        JSONArray arr = tdLoad("td_tasks");
        if (arr != null) return tdVisible(arr);
        arr = new JSONArray();
        arr.put(tdTask(1, "2026-12-22", "周二校检", "", "生活", true, "", false));
        arr.put(tdTask(2, "2026-12-23", "犀牛建模第二个案例", "校企联合实践课检查，上周请假", "作业", true, "", false));
        arr.put(tdTask(3, "2026-12-24", "交丝路短片", "原 12 月 25 日，改到 24 日 23:00 前交", "作业", true, "23:00", false));
        arr.put(tdTask(4, "2026-12-25", "交涂灵网页小游戏", "", "作业", true, "", true));
        arr.put(tdTask(5, "2026-12-25", "交 3D video 最终作业", "视频 + 描述 PDF，文件小一点", "作业", true, "18:00", false));
        arr.put(tdTask(6, "2026-12-26", "在浙学考试截止", "", "作业", false, "", false));
        arr.put(tdTask(7, "2026-12-28", "旁听者游戏交互项目", "约 12 月 28–30 日", "作业", false, "", false));
        arr.put(tdTask(8, "2026-12-30", "绘本创作结课", "约 12 月 30–31 日", "作业", false, "", false));
        arr.put(tdTask(9, "2027-01-05", "好创意大赛截止", "主题「筑梦丝路·数启华章」", "比赛", true, "17:00", false));
        arr.put(tdTask(10, "2027-01-10", "取消订阅 VPN", "1 月 10 日前", "生活", false, "", false));
        // 保留旧简化待办页里用户已改的勾选状态
        JSONArray old = tdLoad("todo_items");
        if (old != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject t = arr.optJSONObject(i);
                if (t == null) continue;
                for (int j = 0; j < old.length(); j++) {
                    JSONObject o = old.optJSONObject(j);
                    if (o == null) continue;
                    String ot = o.optString("title");
                    String nt = t.optString("title");
                    if (!ot.isEmpty() && (ot.contains(nt) || nt.contains(ot)
                            || (ot.contains("犀牛") && nt.contains("犀牛"))
                            || (ot.contains("丝路") && nt.contains("丝路"))
                            || (ot.contains("涂灵") && nt.contains("涂灵"))
                            || (ot.contains("3D") && nt.contains("3D"))
                            || (ot.contains("在浙学") && nt.contains("在浙学"))
                            || (ot.contains("旁听者") && nt.contains("旁听者"))
                            || (ot.contains("绘本") && nt.contains("绘本"))
                            || (ot.contains("好创意") && nt.contains("好创意"))
                            || (ot.contains("VPN") && nt.contains("VPN")))) {
                        try { t.put("done", o.optBoolean("done")); } catch (Exception ignored) {}
                    }
                }
            }
        }
        // 种子 updated_at=0：哪边先改过哪边赢，首次同步不会拿种子盖掉对方的勾选
        for (int i = 0; i < arr.length(); i++) {
            JSONObject t = arr.optJSONObject(i);
            if (t == null) continue;
            try { t.put("updated_at", 0); t.put("origin", "seed"); }
            catch (Exception ignored) {}
        }
        tdSaveQuiet("td_tasks", arr);
        return tdVisible(arr);
    }

    // 2026-12-23 她纠正：打卡只保留真实两天（12-21、12-22），此前按截图
    // 导入的 15 天历史打卡全部删除。本地若已同步到这 15 条，打开待办时
    // 立刻转墓碑（updated_at 抬到现在）并推送，中转/空间的旧存活副本
    // 按 LWW 压不过墓碑，不会复活；App 也不再自动导入/生成历史打卡，
    // 种子只剩 12-21 一条真实记录（见下）。
    private static final java.util.Set<String> TD_VOCAB_PURGED_DATES =
            new java.util.HashSet<>(java.util.Arrays.asList(
                    "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04",
                    "2026-12-05", "2026-12-06", "2026-12-07", "2026-12-08",
                    "2026-12-09", "2026-12-11", "2026-12-15", "2026-12-16",
                    "2026-12-17", "2026-12-18", "2026-12-20"));

    private JSONArray tdVocab() {
        JSONArray arr = tdLoad("td_vocab");
        if (arr != null) {
            boolean purged = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && !o.optBoolean("deleted")
                        && TD_VOCAB_PURGED_DATES.contains(tdStr(o, "date").trim())) {
                    try { o.put("deleted", true); } catch (Exception ignored) {}
                    purged = true;
                }
            }
            // tdSave 经 prepareSave 给墓碑盖新 updated_at 并防抖推送；
            // 传原始数组（含墓碑）不会误杀 21/22 存活记录。
            if (purged) tdSave("td_vocab", arr);
            return tdVisible(arr);
        }
        arr = new JSONArray();
        JSONObject o = new JSONObject();
        try {
            o.put("date", "2026-12-21"); o.put("new_count", 60);
            o.put("review_count", 35); o.put("study_minutes", 49); o.put("shot", "");
            o.put("updated_at", 0); o.put("origin", "seed");
        } catch (Exception ignored) {}
        arr.put(o);
        tdSaveQuiet("td_vocab", arr);
        return tdVisible(arr);
    }

    private String tdDiaryTitle(JSONObject o) {
        String t = o.optString("title").trim();
        if (!t.isEmpty()) return t;
        String c = o.optString("content").trim();
        if (c.isEmpty()) return "未命名日记";
        String first = c.split("\n")[0].trim();
        return first.length() > 14 ? first.substring(0, 14) : first;
    }

    private JSONArray tdDiary() {
        JSONArray arr = tdLoad("td_diary");
        if (arr == null) {
            arr = new JSONArray();
            JSONObject o = new JSONObject();
            try {
                o.put("date", "2026-12-19"); o.put("mood", "开心");
                o.put("title", "堆雪人");
                o.put("content", "下雪啦，和室友下楼堆雪人了呢，路过的同学说是不是堆的天线宝宝哈哈哈");
                o.put("schedule", ""); o.put("ielts_note", "");
                JSONArray m = new JSONArray(); m.put("res:td_snowman");
                o.put("media", m);
                o.put("updated_at", 0); o.put("origin", "seed");
            } catch (Exception ignored) {}
            arr.put(o);
            tdSaveQuiet("td_diary", arr);
            prefs.edit().putBoolean("td_snowman_seeded", true).apply();
            return tdVisible(arr);
        }
        // 旧格式迁移：补标题；12-19 堆雪人补全文和照片（只补一次，不清用户数据）
        boolean changed = false;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            try {
                if (o.optString("title").trim().isEmpty()) {
                    if ("2026-12-19".equals(o.optString("date"))) {
                        o.put("title", "堆雪人");
                        String c = o.optString("content").trim();
                        if (c.isEmpty() || c.equals("堆雪人"))
                            o.put("content", "下雪啦，和室友下楼堆雪人了呢，路过的同学说是不是堆的天线宝宝哈哈哈");
                        if (o.optString("mood").isEmpty()) o.put("mood", "开心");
                    } else {
                        o.put("title", tdDiaryTitle(o));
                    }
                    changed = true;
                }
                if ("2026-12-19".equals(o.optString("date"))
                        && !prefs.getBoolean("td_snowman_seeded", false)) {
                    JSONArray m = o.optJSONArray("media");
                    if (m == null) { m = new JSONArray(); o.put("media", m); }
                    boolean has = false;
                    for (int j = 0; j < m.length(); j++)
                        if ("res:td_snowman".equals(m.optString(j))) has = true;
                    if (!has) m.put("res:td_snowman");
                    prefs.edit().putBoolean("td_snowman_seeded", true).apply();
                    changed = true;
                }
            } catch (Exception ignored) {}
        }
        if (changed) tdSaveQuiet("td_diary", arr);
        return tdVisible(arr);
    }

    private boolean tdIsVideo(String uriStr) {
        if (uriStr == null || uriStr.startsWith("res:")) return false;
        try {
            String type = getContentResolver().getType(Uri.parse(uriStr));
            if (type != null) return type.startsWith("video");
        } catch (Exception ignored) {}
        String low = uriStr.toLowerCase(Locale.US);
        return low.contains(".mp4") || low.contains(".mov") || low.contains(".mkv")
                || low.contains(".webm") || low.contains(".3gp") || low.contains(".avi");
    }

    private void tdPlayVideo(String uriStr) {
        try {
            Uri uri = Uri.parse(uriStr);
            if ("file".equals(uri.getScheme())) {
                // 同步下载的视频在私有目录，借 UpdateProvider 授权给外部播放器
                String name = new File(uri.getPath()).getName();
                uri = Uri.parse("content://com.yibao.niannian.fileprovider/sync/"
                        + Uri.encode(name));
            }
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "video/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception e) { toast("视频打不开，换个播放器试试"); }
    }

    // ---- 音乐：按空间 AMBIENT_TRACKS 参数原生合成 ----
    private static final String[] TD_TRACK_NAMES = {"晨光", "雨夜", "海边", "星空八音盒"};
    private static final int[][][] TD_TRACK_CHORDS = {
        {{60,64,67,71},{57,60,64,67},{53,57,60,64},{55,59,62,67}},
        {{57,60,64,71},{53,57,60,64},{48,55,59,64},{52,55,59,62}},
        {{62,66,69,73},{59,62,66,69},{55,59,62,66},{57,61,64,69}},
        {{65,69,72,76},{62,65,69,72},{58,62,65,69},{60,64,67,72}},
    };
    private static final double[] TD_TRACK_DUR = {5.6, 7.0, 6.4, 6.0};
    private static final int[][] TD_TRACK_ARP = {{0,1,2,3},{0,2,1,3},{0,1,2,3,2,1},{3,1,2,0,2}};
    private static final double[] TD_TRACK_SPACING = {0.85, 1.4, 0.95, 1.15};
    private static final int[] TD_TRACK_OCT = {12, 12, 12, 24};
    private static final boolean[] TD_TRACK_TRI = {true, false, true, false};
    private static final double[] TD_TRACK_GAIN = {0.22, 0.18, 0.19, 0.13};
    private static final boolean[] TD_TRACK_FIFTH = {false, true, true, false};
    private int tdTrack = -1;
    private volatile boolean tdMusicOn = false, tdMusicPaused = false;
    // 同空间版：音乐默认开（localStorage ambient-music !== "off"），关过才记 off
    private boolean tdMusicEnabled() {
        return prefs == null || prefs.getBoolean("td_music_enabled", true);
    }
    private void tdMusicSetEnabled(boolean on) {
        if (prefs != null) prefs.edit().putBoolean("td_music_enabled", on).apply();
    }
    private volatile int tdMusicGen = 0;
    private android.media.AudioTrack tdAudio;

    private double tdMidi(int m) { return 440.0 * Math.pow(2, (m - 69) / 12.0); }

    private void tdMusicStart() {
        if (tdTrack < 0) tdTrack = new Random().nextInt(4);
        if (tdMusicOn) return;
        tdMusicOn = true;
        tdMusicPaused = false;
        final int gen = ++tdMusicGen;
        new Thread(() -> tdMusicLoop(gen)).start();
        tdMusicUi();
    }

    private void tdMusicStop() {
        tdMusicOn = false;
        tdMusicPaused = false;
        tdMusicGen++;
        try { if (tdAudio != null) { tdAudio.pause(); tdAudio.flush(); } } catch (Exception ignored) {}
        tdMusicUi();
    }

    private void tdMusicLoop(int gen) {
        int rate = 22050;
        android.media.AudioTrack trackObj = null;
        try {
            int minBuf = android.media.AudioTrack.getMinBufferSize(rate,
                    android.media.AudioFormat.CHANNEL_OUT_MONO,
                    android.media.AudioFormat.ENCODING_PCM_16BIT);
            trackObj = new android.media.AudioTrack(
                    android.media.AudioManager.STREAM_MUSIC, rate,
                    android.media.AudioFormat.CHANNEL_OUT_MONO,
                    android.media.AudioFormat.ENCODING_PCM_16BIT,
                    Math.max(minBuf, rate), android.media.AudioTrack.MODE_STREAM);
            tdAudio = trackObj;
            trackObj.play();
            int step = 0;
            while (tdMusicOn && gen == tdMusicGen) {
                int track = tdTrack;
                if (step >= TD_TRACK_CHORDS[track].length * 2) {
                    step = 0;
                    tdTrack = (tdTrack + 1) % 4;
                    track = tdTrack;
                    runOnUiThread(this::tdMusicUi);
                }
                int[] chord = TD_TRACK_CHORDS[track][step % TD_TRACK_CHORDS[track].length];
                step++;
                double dur = TD_TRACK_DUR[track];
                int total = (int) (rate * dur);
                short[] buf = new short[total];
                int root = chord[0];
                int[] padNotes = TD_TRACK_FIFTH[track]
                        ? new int[]{root - 12, root - 5} : new int[]{root - 12};
                for (int i = 0; i < total; i++) {
                    double t = i / (double) rate;
                    double v = 0;
                    for (int pi = 0; pi < padNotes.length; pi++) {
                        double amp = pi == 0 ? 0.35 : 0.16;
                        double env = t < dur * 0.3 ? amp * t / (dur * 0.3)
                                : amp * Math.max(0, 1 - (t - dur * 0.3) / (dur * 0.7));
                        v += env * Math.sin(2 * Math.PI * tdMidi(padNotes[pi]) * t);
                    }
                    int[] arp = TD_TRACK_ARP[track];
                    for (int ai = 0; ai < arp.length; ai++) {
                        double start = 0.4 + ai * TD_TRACK_SPACING[track];
                        double lt = t - start;
                        if (lt < 0 || lt > 2.6) continue;
                        int note = chord[arp[ai] % chord.length] + TD_TRACK_OCT[track];
                        double env = lt < 0.03 ? TD_TRACK_GAIN[track] * lt / 0.03
                                : TD_TRACK_GAIN[track] * Math.exp(-lt * 2.2);
                        double ph = 2 * Math.PI * tdMidi(note) * lt;
                        double wave = TD_TRACK_TRI[track]
                                ? (2 / Math.PI) * Math.asin(Math.sin(ph)) : Math.sin(ph);
                        v += env * wave;
                    }
                    v *= 0.16;
                    if (v > 1) v = 1; if (v < -1) v = -1;
                    buf[i] = (short) (v * 32767);
                }
                int off = 0;
                while (off < total && tdMusicOn && gen == tdMusicGen) {
                    while (tdMusicPaused && tdMusicOn && gen == tdMusicGen) {
                        try { Thread.sleep(120); } catch (Exception ignored) {}
                    }
                    int chunk = Math.min(rate / 2, total - off);
                    short[] part = new short[chunk];
                    System.arraycopy(buf, off, part, 0, chunk);
                    trackObj.write(part, 0, chunk);
                    off += chunk;
                }
            }
        } catch (Exception ignored) {
        } finally {
            try { if (trackObj != null) trackObj.release(); } catch (Exception ignored) {}
        }
    }

    private void tdMusicUi() {
        if (tdMusicLabel != null) {
            tdMusicLabel.setText(tdMusicOn
                    ? (tdMusicPaused ? "♪ " + TD_TRACK_NAMES[Math.max(0, tdTrack)] + " · 已暂停"
                                     : "♪ " + TD_TRACK_NAMES[Math.max(0, tdTrack)])
                    : (tdMusicEnabled() ? "点一下有音乐" : "音乐关"));
            tdMusicLabel.setTextColor(tdMusicEnabled() ? TD_INK : TD_DIM);
            tdMusicLabel.setAlpha(tdMusicEnabled() ? 1f : 0.6f);
        }
        if (tdCdAnim != null) {
            if (tdMusicOn && !tdMusicPaused) tdCdAnim.resume(); else tdCdAnim.pause();
        }
    }

    private void tdChangeTrack(int dir) {
        if (tdTrack < 0) tdTrack = new Random().nextInt(4);
        tdTrack = (tdTrack + dir + 4) % 4;
        if (!tdMusicEnabled()) { tdMusicUi(); return; } // 关着滑CD只换歌不播
        boolean wasPaused = tdMusicPaused;
        if (tdMusicOn) { tdMusicStop(); tdMusicStart(); }
        else tdMusicStart();
        if (wasPaused) { // 暂停中换歌保持暂停
            tdMusicPaused = true;
            try { if (tdAudio != null) tdAudio.pause(); } catch (Exception ignored) {}
        }
        tdMusicUi();
    }

    // flex-wrap 等价布局：子项按行排、放不下换行，行列间距同 gap
    private class TdFlow extends ViewGroup {
        final int gap;
        TdFlow(int gapDp) { super(MainActivity.this); gap = dp(gapDp); }
        @Override protected void onMeasure(int wSpec, int hSpec) {
            int maxW = MeasureSpec.getSize(wSpec) - getPaddingLeft() - getPaddingRight();
            int x = 0, y = 0, lineH = 0, widest = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                if (c.getVisibility() == GONE) continue;
                measureChild(c, wSpec, hSpec);
                int cw = c.getMeasuredWidth(), ch = c.getMeasuredHeight();
                if (x > 0 && x + cw > maxW) { y += lineH + gap; x = 0; lineH = 0; }
                x += cw + gap; lineH = Math.max(lineH, ch);
                widest = Math.max(widest, Math.min(x - gap, maxW));
            }
            int w = MeasureSpec.getMode(wSpec) == MeasureSpec.EXACTLY
                    ? MeasureSpec.getSize(wSpec)
                    : widest + getPaddingLeft() + getPaddingRight();
            setMeasuredDimension(w, y + lineH + getPaddingTop() + getPaddingBottom());
        }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int maxW = r - l - getPaddingLeft() - getPaddingRight();
            int x = 0, y = 0, lineH = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View c = getChildAt(i);
                if (c.getVisibility() == GONE) continue;
                int cw = c.getMeasuredWidth(), ch = c.getMeasuredHeight();
                if (x > 0 && x + cw > maxW) { y += lineH + gap; x = 0; lineH = 0; }
                c.layout(getPaddingLeft() + x, getPaddingTop() + y,
                        getPaddingLeft() + x + cw, getPaddingTop() + y + ch);
                x += cw + gap; lineH = Math.max(lineH, ch);
            }
        }
    }

    private LinearLayout tdRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private View tdSpacer(int w, int h) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(w), dp(h)));
        return v;
    }

    private View tdWashi(boolean right) {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(18)));
        View tape = new View(this) {
            @Override protected void onDraw(Canvas c) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                p.setColor(TD_INK);
                c.drawRoundRect(0, 0, getWidth(), getHeight(), dp(3), dp(3), p);
                p.setColor(Color.argb(217, 255, 255, 255));
                for (float x = dp(4); x < getWidth(); x += dp(9))
                    c.drawCircle(x, getHeight() / 2f, dp(1.6f), p);
            }
        };
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(80), dp(20));
        lp.gravity = (right ? Gravity.RIGHT : Gravity.LEFT) | Gravity.CENTER_VERTICAL;
        lp.leftMargin = dp(40); lp.rightMargin = dp(40);
        tape.setLayoutParams(lp);
        tape.setRotation(right ? 2f : -2f);
        tape.setAlpha(0.92f);
        wrap.addView(tape);
        return wrap;
    }

    private View tdHeader(JSONArray tasks) {
        String today = tdToday();
        int total = tasks.length(), done = 0, todayLeft = 0, overdue = 0;
        for (int i = 0; i < total; i++) {
            JSONObject t = tasks.optJSONObject(i);
            if (t == null) continue;
            if (t.optBoolean("done")) done++;
            else {
                if (t.optString("date").equals(today)) todayLeft++;
                if (t.optString("date").compareTo(today) < 0) overdue++;
            }
        }
        int pct = total == 0 ? 0 : Math.round(done * 100f / total);
        LinearLayout card = tdCardStar(20, 5, 52, -10028, -28, 12, 115);
        // 空间头卡 mt-0、其下筛选 mt-4：头卡下边距 16（tdCard 默认 14）
        LinearLayout.LayoutParams cardLp = (LinearLayout.LayoutParams) card.getLayoutParams();
        cardLp.bottomMargin = dp(16);
        LinearLayout top = tdRow();
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView dateTv = tdText(tdFormatCn(today), 12, TD_DIM, false, 16);
        dateTv.setLetterSpacing(0.14f); // tracking-[0.14em]
        dateTv.setSingleLine(true);
        left.addView(dateTv);
        TextView title = tdTv("TO DO LIST", 22, TD_INK, true);
        tdLine(title, 28); // leading-tight
        title.setLetterSpacing(0.025f); // tracking-wide
        title.setSingleLine(true);
        title.setPadding(0, dp(2), 0, 0); // mt-0.5
        try { title.setTypeface(Typeface.createFromAsset(getAssets(), "fonts/jua.ttf")); }
        catch (Exception ignored) {}
        left.addView(title);
        TdFlow sub = new TdFlow(8); // flex flex-wrap gap-2 mt-0.5
        sub.setPadding(0, dp(2), 0, 0);
        TextView subTitle = tdText("怡宝的待办小猫", 14, TD_INK, false, 20);
        subTitle.setSingleLine(true);
        sub.addView(subTitle);
        sub.addView(tdBadge("今天也加油！", TD_INK, Color.WHITE));
        left.addView(sub);
        top.addView(left);
        top.addView(tdSpacer(12, 1)); // gap-3
        FrameLayout twinWrap = new FrameLayout(this);
        twinWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(112), dp(47)));
        ImageView twin = tdImg(R.drawable.td_twin_cats, 112, 47);
        twin.setLayoutParams(new FrameLayout.LayoutParams(dp(112), dp(47), Gravity.CENTER));
        twinWrap.addView(twin);
        if (tdPoke >= 0) {
            ImageView heart = tdImg(R.drawable.td_heart_solid, 20, 20);
            FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                    dp(20), dp(20), Gravity.TOP | Gravity.RIGHT);
            hlp.topMargin = -dp(4); hlp.rightMargin = dp(12);
            heart.setLayoutParams(hlp);
            twinWrap.addView(heart);
        }
        android.animation.ObjectAnimator bob = android.animation.ObjectAnimator
                .ofFloat(twin, "translationY", 0, -dp(4), 0);
        bob.setDuration(2800);
        bob.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        bob.start();
        twinWrap.setOnClickListener(v -> { tdPoke++; showTodo(); });
        top.addView(twinWrap);
        top.addView(tdSpacer(12, 1)); // gap-3
        // CD：h-14 w-14=56，self-start；点按暂停/播放，左右滑换歌
        tdCdView = tdImg(R.drawable.td_cd, 56, 56);
        LinearLayout.LayoutParams cdLp = new LinearLayout.LayoutParams(dp(56), dp(56));
        cdLp.gravity = Gravity.TOP;
        tdCdView.setLayoutParams(cdLp);
        if (tdCdAnim != null) tdCdAnim.cancel();
        tdCdAnim = android.animation.ObjectAnimator.ofFloat(tdCdView, "rotation", 0, 360);
        tdCdAnim.setDuration(16000);
        tdCdAnim.setInterpolator(new android.view.animation.LinearInterpolator());
        tdCdAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        tdCdAnim.start();
        if (!tdMusicOn || tdMusicPaused) tdCdAnim.pause();
        final float[] cdDownX = {0};
        tdCdView.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) { cdDownX[0] = e.getRawX(); return true; }
            if (e.getAction() == MotionEvent.ACTION_MOVE) {
                float dx = Math.max(-dp(44), Math.min(dp(44), e.getRawX() - cdDownX[0]));
                v.setTranslationX(dx);
                return true;
            }
            if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                float dx = e.getRawX() - cdDownX[0];
                v.setTranslationX(0);
                if (Math.abs(dx) > dp(24)) tdChangeTrack(dx < 0 ? 1 : -1);
                else if (tdMusicOn && !tdMusicPaused) {
                    tdMusicPaused = true;
                    try { if (tdAudio != null) tdAudio.pause(); } catch (Exception ignored) {}
                    tdMusicUi();
                } else if (tdMusicOn && tdMusicPaused) {
                    tdMusicPaused = false;
                    try { if (tdAudio != null) tdAudio.play(); } catch (Exception ignored) {}
                    tdMusicUi();
                } else { tdMusicSetEnabled(true); tdMusicStart(); }
                return true;
            }
            return false;
        });
        top.addView(tdCdView);
        card.addView(top);
        LinearLayout musicRow = tdRow();
        musicRow.setPadding(0, dp(8), 0, 0); // mt-2
        tdMusicLabel = tdText("", 12, TD_INK, false, 16);
        GradientDrawable mg = new GradientDrawable();
        mg.setColor(Color.WHITE); mg.setCornerRadius(dp(999)); mg.setStroke(dp(2), TD_INK);
        tdMusicLabel.setBackground(mg);
        tdMusicLabel.setGravity(Gravity.CENTER);
        tdMusicLabel.setPadding(dp(10), dp(2), dp(10), dp(2)); // px-2.5 py-0.5
        try {
            android.graphics.drawable.Drawable nd = getResources()
                    .getDrawable(R.drawable.td_note_solid, null).mutate();
            nd.setBounds(0, 0, dp(7), dp(14)); // h-3.5 w-auto
            tdMusicLabel.setCompoundDrawables(nd, null, null, null);
            tdMusicLabel.setCompoundDrawablePadding(dp(4)); // gap-1
        } catch (Exception ignored) {}
        tdMusicLabel.setOnClickListener(v -> {
            if (tdMusicOn && tdMusicPaused) {
                tdMusicPaused = false;
                try { if (tdAudio != null) tdAudio.play(); } catch (Exception ignored) {}
                tdMusicUi();
            } else if (tdMusicOn) { tdMusicSetEnabled(false); tdMusicStop(); }
            else { tdMusicSetEnabled(true); tdMusicStart(); }
        });
        musicRow.addView(tdMusicLabel);
        card.addView(musicRow);
        tdMusicUi();
        card.addView(tdClassStrip());
        // 进度
        LinearLayout prog = tdRow();
        prog.setPadding(0, dp(10), 0, 0);
        LinearLayout progLeft = new LinearLayout(this);
        progLeft.setOrientation(LinearLayout.VERTICAL);
        progLeft.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout barRow = tdRow();
        FrameLayout bar = new FrameLayout(this);
        bar.setLayoutParams(new LinearLayout.LayoutParams(0, dp(12), 1));
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(Color.WHITE); barBg.setCornerRadius(dp(999)); barBg.setStroke(dp(2), TD_INK);
        bar.setBackground(barBg);
        View fill = new View(this);
        GradientDrawable fillBg = new GradientDrawable();
        fillBg.setColor(TD_INK); fillBg.setCornerRadius(dp(999));
        fill.setBackground(fillBg);
        bar.post(() -> {
            int w = (int) (bar.getWidth() * pct / 100f);
            fill.setLayoutParams(new FrameLayout.LayoutParams(Math.max(w, 0), ViewGroup.LayoutParams.MATCH_PARENT));
        });
        bar.addView(fill);
        barRow.addView(bar);
        barRow.addView(tdSpacer(8, 1));
        barRow.addView(tdLine(tdTv(pct + "%", 14, TD_INK, true), 20));
        progLeft.addView(barRow);
        LinearLayout pawRow = tdRow();
        pawRow.setGravity(Gravity.TOP);
        pawRow.setPadding(0, dp(4), 0, 0); // mt-1
        for (int i = 0; i < 5; i++) {
            ImageView paw = tdImg(R.drawable.td_paw_solid, 12, 12);
            paw.setAlpha(total > 0 && pct >= (i + 1) * 20 ? 1f : 0.4f);
            pawRow.addView(paw);
            pawRow.addView(tdSpacer(4, 1)); // gap-1
        }
        String speech = tdPoke >= 0 ? TD_POKE[tdPoke % TD_POKE.length]
                : overdue > 0 ? "有 " + overdue + " 件逾期啦，不慌，先勾最要紧的一件"
                : todayLeft > 0 ? "今天还有 " + todayLeft + " 件，小猫陪你一件一件勾"
                : total > 0 && done == total ? "全部勾完啦，摸摸小猫休息一下"
                : "今天没有待办，写一件小事吧";
        // 空间：爪印+已勾掉+speech 同一行 flex-wrap，speech 墨色 font-medium
        String countTxt = "已勾掉 " + done + " / " + total + " 件"
                + (overdue > 0 ? " · 逾期 " + overdue + " 件" : "");
        TextView countSpeech = tdText("", 12, TD_DIM, false, 16);
        android.text.SpannableStringBuilder ssb = new android.text.SpannableStringBuilder();
        ssb.append(countTxt);
        int spStart = ssb.length() + 1;
        ssb.append(" ").append(speech);
        ssb.setSpan(new android.text.style.ForegroundColorSpan(TD_INK),
                spStart, ssb.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        countSpeech.setText(ssb);
        countSpeech.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        pawRow.addView(countSpeech);
        progLeft.addView(pawRow);
        prog.addView(progLeft);
        prog.addView(tdSpacer(12, 1)); // gap-3
        ImageView cassette = tdImg(R.drawable.td_cassette, 52, 41);
        cassette.setRotation(-6);
        prog.addView(cassette);
        card.addView(prog);
        return card;
    }

    private View tdClassStrip() {
        // 周日=0..周六=6，与空间一致
        String[][][] schedule = {
            {}, {{"15:00","18:10","综合设计1"}}, {},
            {{"15:00","18:10","校企联合实践"}},
            {{"09:00","13:00","综合设计1"},{"19:00","22:10","绘本创作"}},
            {{"19:00","22:10","绘本创作"}}, {}
        };
        java.util.Calendar now = java.util.Calendar.getInstance();
        int todayDow = now.get(java.util.Calendar.DAY_OF_WEEK) - 1;
        int nowMin = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 + now.get(java.util.Calendar.MINUTE);
        String headline = "这周没有课啦", subline = "";
        outer:
        for (int off = 0; off < 8; off++) {
            int day = (todayDow + off) % 7;
            for (String[] slot : schedule[day]) {
                int end = Integer.parseInt(slot[1].substring(0, 2)) * 60 + Integer.parseInt(slot[1].substring(3));
                int start = Integer.parseInt(slot[0].substring(0, 2)) * 60 + Integer.parseInt(slot[0].substring(3));
                if (off == 0 && end <= nowMin) continue;
                boolean ongoing = off == 0 && start <= nowMin;
                String[] wd = {"日","一","二","三","四","五","六"};
                String dayLabel = off == 0 ? "今天" : off == 1 ? "明天" : off == 2 ? "后天" : "周" + wd[day];
                headline = ongoing ? "正在上课 " + slot[0] + "–" + slot[1] + " " + slot[2]
                        : dayLabel + " " + slot[0] + " " + slot[2];
                if (!ongoing) subline = "上到 " + slot[1];
                break outer;
            }
        }
        if (schedule[todayDow].length > 1) {
            StringBuilder sb = new StringBuilder("今天共 " + schedule[todayDow].length + " 节：");
            for (int i = 0; i < schedule[todayDow].length; i++) {
                if (i > 0) sb.append(" · ");
                sb.append(schedule[todayDow][i][0]).append(" ").append(schedule[todayDow][i][2]);
            }
            subline = sb.toString();
        }
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(TD_ALT); g.setCornerRadius(dp(16));
        g.setStroke(dp(2), TD_SOFT, dp(6), dp(4));
        strip.setBackground(g);
        strip.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(10);
        strip.setLayoutParams(slp);
        LinearLayout head = tdRow();
        head.addView(tdBadge("上课", TD_INK, Color.WHITE));
        head.addView(tdSpacer(8, 1)); // gap-2
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView hl = tdText(headline, 14, TD_INK, false, 20);
        hl.setSingleLine(true);
        hl.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(hl);
        if (!subline.isEmpty()) {
            TextView sl = tdText(subline, 12, TD_DIM, false, 16);
            sl.setSingleLine(true);
            sl.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(sl);
        }
        head.addView(texts);
        head.addView(tdSpacer(8, 1));
        head.addView(tdText(tdClassOpen ? "▾" : "▸", 12, TD_DIM, false, 16));
        head.setOnClickListener(v -> { tdClassOpen = !tdClassOpen; showTodo(); });
        strip.addView(head);
        if (tdClassOpen) {
            View cut = new View(this) {
                @Override protected void onDraw(Canvas c) {
                    Paint paint = new Paint();
                    paint.setColor(TD_SOFT); paint.setStrokeWidth(dp(1));
                    paint.setPathEffect(new android.graphics.DashPathEffect(
                            new float[]{dp(4), dp(3)}, 0));
                    c.drawLine(0, dp(1), getWidth(), dp(1), paint);
                }
            };
            LinearLayout.LayoutParams cutLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(2));
            cutLp.topMargin = dp(8); cutLp.bottomMargin = dp(8);
            cut.setLayoutParams(cutLp);
            strip.addView(cut);
            String[] wd = {"日","一","二","三","四","五","六"};
            for (int day = 1; day <= 5; day++) {
                LinearLayout r = tdRow();
                r.setPadding(0, day == 1 ? 0 : dp(4), 0, 0); // space-y-1
                boolean isToday = todayDow == day;
                TextView d = tdText("周" + wd[day] + (isToday ? "·" : ""), 12,
                        isToday ? TD_INK : TD_DIM, isToday, 20);
                d.setLayoutParams(new LinearLayout.LayoutParams(dp(32), ViewGroup.LayoutParams.WRAP_CONTENT)); // w-8
                r.addView(d);
                r.addView(tdSpacer(8, 1)); // gap-2
                StringBuilder sb = new StringBuilder();
                if (schedule[day].length == 0) sb.append("无课");
                for (int i = 0; i < schedule[day].length; i++) {
                    if (i > 0) sb.append("；");
                    sb.append(schedule[day][i][0]).append("–").append(schedule[day][i][1])
                      .append(" ").append(schedule[day][i][2]);
                }
                r.addView(tdText(sb.toString(), 12, isToday ? TD_INK : TD_DIM, isToday, 20));
                strip.addView(r);
            }
            LinearLayout r = tdRow();
            r.setPadding(0, dp(4), 0, 0);
            TextView d = tdText("周末", 12, TD_DIM, false, 20);
            d.setLayoutParams(new LinearLayout.LayoutParams(dp(32), ViewGroup.LayoutParams.WRAP_CONTENT));
            r.addView(d);
            r.addView(tdSpacer(8, 1));
            r.addView(tdText("无课", 12, TD_DIM, false, 20));
            strip.addView(r);
            TextView note = tdText("时间按你的时钟（比北京时间快 1 小时）", 11, TD_DIM, false, 15);
            note.setPadding(0, dp(6), 0, 0); // mt-1.5
            strip.addView(note);
        }
        return strip;
    }

    private void tdUpdateTask(long id, java.util.function.Consumer<JSONObject> fn) {
        JSONArray arr = tdTasks();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject t = arr.optJSONObject(i);
            if (t != null && t.optLong("id") == id) { fn.accept(t); break; }
        }
        tdSave("td_tasks", arr);
    }

    private View tdTaskRow(JSONObject t, String today) {
        long id = t.optLong("id");
        if (tdEditId == id) return tdTaskEdit(t);
        boolean done = t.optBoolean("done");
        boolean overdue = !done && tdStr(t, "date").compareTo(today) < 0;
        LinearLayout card = tdCard(20, 3);
        card.setPadding(dp(12), dp(12), dp(12) + dp(3), dp(12) + dp(3)); // p-3
        ((LinearLayout.LayoutParams) card.getLayoutParams()).bottomMargin = dp(10); // gap-2.5
        card.setAlpha(done ? 0.7f : 1f);
        LinearLayout row = tdRow();
        row.setGravity(Gravity.TOP);
        FrameLayout check = new FrameLayout(this);
        LinearLayout.LayoutParams checkLp = new LinearLayout.LayoutParams(dp(28), dp(28)); // h-7 w-7
        checkLp.topMargin = dp(2); // mt-0.5
        check.setLayoutParams(checkLp);
        GradientDrawable cg = new GradientDrawable();
        cg.setShape(GradientDrawable.OVAL);
        cg.setColor(done ? TD_INK : Color.WHITE);
        cg.setStroke(dp(2), TD_INK);
        check.setBackground(cg);
        if (done) {
            ImageView paw = tdImg(R.drawable.td_paw_solid, 15, 15);
            paw.setColorFilter(Color.WHITE);
            paw.setLayoutParams(new FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER));
            check.addView(paw);
        }
        check.setOnClickListener(v -> {
            tdUpdateTask(id, o -> {
                try {
                    boolean nowDone = !o.optBoolean("done");
                    o.put("done", nowDone);
                    o.put("completed_date", nowDone ? tdToday() : "");
                } catch (Exception ignored) {}
            });
            showTodo();
        });
        row.addView(check);
        row.addView(tdSpacer(12, 1));
        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView title = tdText(tdStr(t, "title"), 16, done ? TD_DIM : TD_INK, false, 24);
        if (done) title.setPaintFlags(title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        mid.addView(title);
        if (!tdStr(t, "note").isEmpty()) {
            TextView note = tdText(tdStr(t, "note"), 12, TD_DIM, false, 20);
            note.setPadding(0, dp(2), 0, 0); // mt-0.5
            mid.addView(note);
        }
        LinearLayout pills = tdRow();
        pills.setPadding(0, dp(6), 0, 0);
        pills.addView(tdPill(tdStr(t, "category"), TD_ALT, TD_INK));
        if (!tdStr(t, "due_time").isEmpty())
            pills.addView(tdPill(tdStr(t, "due_time") + " 前", TD_ALT, TD_INK));
        if (overdue) pills.addView(tdPill("逾期啦，先勾这件", Color.rgb(236,236,236), TD_INK));
        if (done) pills.addView(tdText("勾掉啦 ✓", 11, TD_DIM, false, 15));
        mid.addView(pills);
        row.addView(mid);
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.CENTER_HORIZONTAL);
        side.setLayoutParams(new LinearLayout.LayoutParams(dp(36), ViewGroup.LayoutParams.WRAP_CONTENT)); // px-2+20星
        ImageView star = tdImg(t.optBoolean("starred") ? R.drawable.td_star_solid : R.drawable.td_star_outline, 20, 20);
        star.setAlpha(t.optBoolean("starred") ? 1f : 0.5f);
        star.setOnClickListener(v -> {
            tdUpdateTask(id, o -> { try { o.put("starred", !o.optBoolean("starred")); } catch (Exception ignored) {} });
            showTodo();
        });
        FrameLayout starWrap = new FrameLayout(this);
        starWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(28))); // leading-7
        star.setLayoutParams(new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        starWrap.addView(star);
        side.addView(starWrap);
        TextView edit = tdText("✎", 14, TD_DIM, false, 28);
        edit.setGravity(Gravity.CENTER);
        edit.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(28)));
        edit.setOnClickListener(v -> { tdEditId = id; tdConfirmDelId = -1; showTodo(); });
        side.addView(edit);
        if (tdConfirmDelId == id) {
            TextView del = tdText("删除", 12, TD_INK, true, 28);
            del.setGravity(Gravity.CENTER);
            del.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(28)));
            del.setOnClickListener(v -> {
                JSONArray arr = tdTasks();
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null && o.optLong("id") == id) {
                        try { o.put("deleted", true); } catch (Exception ignored) {}
                    }
                }
                tdSave("td_tasks", arr);
                tdConfirmDelId = -1;
                showTodo();
            });
            side.addView(del);
            TextView cancel = tdText("算了", 12, TD_DIM, false, 28);
            cancel.setGravity(Gravity.CENTER);
            cancel.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(28)));
            cancel.setOnClickListener(v -> { tdConfirmDelId = -1; showTodo(); });
            side.addView(cancel);
        } else {
            TextView del = tdText("✕", 14, TD_DIM, false, 28);
            del.setGravity(Gravity.CENTER);
            del.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(28)));
            del.setOnClickListener(v -> { tdConfirmDelId = id; showTodo(); });
            side.addView(del);
        }
        row.addView(side);
        card.addView(row);
        return card;
    }

    private void tdPickDate(String current, java.util.function.Consumer<String> cb) {
        java.util.Calendar c = tdParse(current == null || current.isEmpty() ? tdToday() : current);
        new android.app.DatePickerDialog(this, (view, y, m, d) -> {
            java.util.Calendar picked = java.util.Calendar.getInstance();
            picked.set(y, m, d, 0, 0, 0);
            cb.accept(tdKey(picked));
        }, c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH),
                c.get(java.util.Calendar.DAY_OF_MONTH)).show();
    }

    private void tdPickTime(String current, java.util.function.Consumer<String> cb) {
        int h = 23, min = 0;
        try {
            h = Integer.parseInt(current.substring(0, 2));
            min = Integer.parseInt(current.substring(3, 5));
        } catch (Exception ignored) {}
        new android.app.TimePickerDialog(this, (view, hh, mm) ->
                cb.accept(String.format(Locale.US, "%02d:%02d", hh, mm)), h, min, true).show();
    }

    private View tdTaskEdit(JSONObject t) {
        long id = t.optLong("id");
        LinearLayout card = tdCard(16, 3);
        card.setPadding(dp(12), dp(12), dp(12) + dp(3), dp(12) + dp(3)); // p-3
        ((LinearLayout.LayoutParams) card.getLayoutParams()).bottomMargin = dp(10);
        EditText titleIn = tdInput("任务内容", t.optString("title"), false);
        tdEditInput(titleIn, true);
        card.addView(titleIn);
        final String[] dateVal = {t.optString("date")};
        final String[] timeVal = {t.optString("due_time")};
        final String[] catVal = {t.optString("category")};
        final boolean[] starVal = {t.optBoolean("starred")};
        LinearLayout dateRow = tdRow();
        TextView dateBtn = tdChip("日期 " + dateVal[0], false, null);
        dateBtn.setOnClickListener(v -> tdPickDate(dateVal[0], d -> {
            dateVal[0] = d; dateBtn.setText("日期 " + d);
        }));
        dateRow.addView(dateBtn);
        TextView timeBtn = tdChip(timeVal[0].isEmpty() ? "时间（可不填）" : timeVal[0], false, null);
        timeBtn.setOnClickListener(v -> tdPickTime(timeVal[0], tm -> {
            timeVal[0] = tm; timeBtn.setText(tm);
        }));
        dateRow.addView(timeBtn);
        card.addView(dateRow);
        LinearLayout catRow = tdRow();
        catRow.addView(tv("类别", 12, TD_DIM, false));
        catRow.addView(tdSpacer(6, 1));
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout catInner = tdRow();
        for (String c : TD_CATS) {
            TextView chip = tdChip(c, c.equals(catVal[0]), null);
            chip.setOnClickListener(v -> { catVal[0] = c; tdEditId = id; showTodo(); });
            catInner.addView(chip);
        }
        hsv.addView(catInner);
        catRow.addView(hsv);
        card.addView(catRow);
        CheckBox starBox = new CheckBox(this);
        starBox.setText("★ 重要");
        starBox.setTextColor(TD_INK);
        starBox.setChecked(starVal[0]);
        starBox.setOnCheckedChangeListener((b, checked) -> starVal[0] = checked);
        card.addView(starBox);
        EditText noteIn = tdInput("备注（可不填）", t.optString("note"), false);
        tdEditInput(noteIn, false);
        card.addView(noteIn);
        TextView err = tdText("", 12, TD_INK, true, 16);
        card.addView(err);
        LinearLayout btns = tdRow();
        btns.addView(tdBlackBtn("保存", v -> {
            String title = titleIn.getText().toString().trim();
            if (title.isEmpty()) { err.setText("任务内容不能为空哦"); return; }
            tdUpdateTask(id, o -> {
                try {
                    o.put("title", title); o.put("date", dateVal[0]);
                    o.put("due_time", timeVal[0]); o.put("category", catVal[0]);
                    o.put("starred", starVal[0]);
                    o.put("note", noteIn.getText().toString().trim());
                } catch (Exception ignored) {}
            });
            tdEditId = -1;
            showTodo();
        }));
        btns.addView(tdSpacer(10, 1));
        TextView cancel = tdText("取消", 14, TD_DIM, false, 20);
        cancel.setPadding(dp(12), dp(6), dp(12), dp(6));
        cancel.setOnClickListener(v -> { tdEditId = -1; showTodo(); });
        btns.addView(cancel);
        card.addView(btns);
        return card;
    }

    private void tdHome(LinearLayout box, JSONArray tasks) {
        String today = tdToday();
        box.addView(tdHeader(tasks));
        // 筛选：flex flex-wrap gap-1.5，行 mb-1.5
        TdFlow filters = new TdFlow(6);
        filters.setPadding(0, 0, 0, dp(6));
        String[][] fs = {{"all","全部"},{"todo","待完成"},{"done","已完成"},{"starred","★ 重要"}};
        for (String[] f : fs) {
            String label = f[1] + (f[0].equals("all") ? (tdCatRowOpen ? " ▾" : " ▸") : "");
            TextView fchip = tdChip(label, tdFilter.equals(f[0]), v -> {
                if (f[0].equals("all")) {
                    if (tdFilter.equals("all") && tdCatRowOpen) {
                        tdCatRowOpen = false; tdCatOpen = false; tdCat = "全部类别";
                    } else { tdFilter = "all"; tdCatRowOpen = true; }
                } else tdFilter = f[0];
                showTodo();
            });
            fchip.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            filters.addView(fchip);
        }
        box.addView(filters);
        if (tdCatRowOpen) {
            TdFlow cats = new TdFlow(6);
            java.util.List<String> shown = new ArrayList<>();
            shown.add("全部类别");
            for (String c : TD_CATS) if (tdCatOpen || c.equals(tdCat)) shown.add(c);
            for (String c : shown) {
                String label = c + (c.equals("全部类别") ? (tdCatOpen ? " ▾" : " ▸") : "");
                TextView cchip = tdChip(label, tdCat.equals(c), v -> {
                    if (c.equals("全部类别")) {
                        if (!tdCatOpen) { tdCatOpen = true; tdCat = "全部类别"; }
                        else if (tdCat.equals("全部类别")) tdCatOpen = false;
                        else tdCat = "全部类别";
                    } else tdCat = c;
                    showTodo();
                });
                cchip.setLayoutParams(new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                cats.addView(cchip);
            }
            box.addView(cats);
        }
        EditText search = tdInput("搜一搜待办…", tdSearch, false);
        GradientDrawable sg = new GradientDrawable();
        sg.setColor(Color.WHITE); sg.setCornerRadius(dp(999)); sg.setStroke(dp(2), TD_SOFT);
        search.setBackground(sg);
        search.setTextSize(14);
        if (android.os.Build.VERSION.SDK_INT >= 28) search.setLineHeight(dp(20));
        search.setPadding(dp(16), dp(10), dp(16), dp(10));
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchLp.topMargin = dp(12); // mt-3（筛选行 mb-1.5 已含在 filters padding）
        searchLp.bottomMargin = 0;
        search.setLayoutParams(searchLp);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setOnEditorActionListener((v, actionId, event) -> {
            tdSearch = search.getText().toString();
            showTodo();
            return true;
        });
        box.addView(search);
        if (!tdNotice.isEmpty()) {
            TextView n = tdText(tdNotice, 12, TD_INK, true, 16);
            n.setPadding(0, dp(8), 0, 0); // mt-2
            box.addView(n);
        }
        // 分组
        java.util.TreeMap<String, java.util.List<JSONObject>> groups = new java.util.TreeMap<>();
        String q = tdSearch.trim().toLowerCase(Locale.US);
        for (int i = 0; i < tasks.length(); i++) {
            JSONObject t = tasks.optJSONObject(i);
            if (t == null) continue;
            if (tdSelDate != null && !tdSelDate.equals(t.optString("date"))) continue;
            if (tdFilter.equals("todo") && t.optBoolean("done")) continue;
            if (tdFilter.equals("done") && !t.optBoolean("done")) continue;
            // 非「已完成」筛选：往日勾完的不再出现在首页，今天刚勾完的还留着
            if (!tdFilter.equals("done") && tdArchivedDone(t, today)) continue;
            if (tdFilter.equals("starred") && !t.optBoolean("starred")) continue;
            if (!tdCat.equals("全部类别") && !tdCat.equals(t.optString("category"))) continue;
            if (!q.isEmpty() && !(t.optString("title") + " " + t.optString("note") + " "
                    + t.optString("category")).toLowerCase(Locale.US).contains(q)) continue;
            groups.computeIfAbsent(t.optString("date"), k -> new ArrayList<>()).add(t);
        }
        if (groups.isEmpty()) {
            LinearLayout empty = tdCard(20, 5);
            empty.setPadding(dp(24), dp(24), dp(24) + dp(5), dp(24) + dp(5)); // p-6
            LinearLayout.LayoutParams emptyLp =
                    (LinearLayout.LayoutParams) empty.getLayoutParams();
            emptyLp.topMargin = dp(16); // 清单区 mt-4
            emptyLp.bottomMargin = 0;
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            FrameLayout sleepWrap = new FrameLayout(this);
            sleepWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(144), dp(130)));
            ImageView sleep = tdImg(R.drawable.td_cat_icon_2, 144, 120);
            sleep.setLayoutParams(new FrameLayout.LayoutParams(dp(144), dp(120), Gravity.BOTTOM));
            sleepWrap.addView(sleep);
            TextView z1 = tv("z", 18, TD_DIM, false);
            z1.setLayoutParams(new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.TOP | Gravity.RIGHT));
            sleepWrap.addView(z1);
            empty.addView(sleepWrap);
            String msg = tasks.length() == 0 ? "清单还是空的，点底部加号加第一件吧"
                    : !q.isEmpty() ? "没有搜到「" + tdSearch.trim() + "」"
                    : tdSelDate != null ? tdFormatCn(tdSelDate) + "没有符合的待办"
                    : "这个筛选下没有待办";
            TextView m = tdText(msg, 14, TD_INK, false, 20);
            m.setGravity(Gravity.CENTER);
            m.setPadding(0, dp(8), 0, 0); // mt-2
            empty.addView(m);
            TextView m2 = tdText("小猫先睡一会儿，有事再叫它", 12, TD_DIM, false, 16);
            m2.setGravity(Gravity.CENTER);
            m2.setPadding(0, dp(4), 0, 0); // mt-1
            empty.addView(m2);
            if (!q.isEmpty() || !tdFilter.equals("all") || !tdCat.equals("全部类别") || tdSelDate != null) {
                TextView clear = tdChip("清除筛选", false, v -> {
                    tdSearch = ""; tdFilter = "all"; tdCat = "全部类别"; tdSelDate = null;
                    showTodo();
                });
                empty.addView(clear);
            }
            box.addView(empty);
        } else {
            boolean firstGroup = true;
            for (java.util.Map.Entry<String, java.util.List<JSONObject>> e : groups.entrySet()) {
                java.util.List<JSONObject> items = e.getValue();
                items.sort((a, b) -> {
                    int c = Boolean.compare(a.optBoolean("done"), b.optBoolean("done"));
                    if (c != 0) return c;
                    c = Boolean.compare(b.optBoolean("starred"), a.optBoolean("starred"));
                    if (c != 0) return c;
                    return Long.compare(a.optLong("id"), b.optLong("id"));
                });
                int remaining = 0;
                for (JSONObject t : items) if (!t.optBoolean("done")) remaining++;
                LinearLayout head = tdRow();
                head.setPadding(dp(4), 0, dp(4), 0); // px-1
                LinearLayout.LayoutParams headLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                // 首组清单区 mt-4；组间 gap-6（上组末卡下边距10 + 此处14）
                headLp.topMargin = dp(firstGroup ? 16 : 14);
                headLp.bottomMargin = dp(10); // 列表 mt-2.5
                head.setLayoutParams(headLp);
                firstGroup = false;
                head.addView(tdLine(tdTv(tdFormatCn(e.getKey()), 18, TD_INK, true), 28));
                head.addView(tdSpacer(8, 1)); // gap-2
                boolean isToday = e.getKey().equals(today);
                boolean overdueGroup = e.getKey().compareTo(today) < 0 && remaining > 0;
                TextView relPill = tdPill(tdRelative(e.getKey(), today),
                        isToday ? TD_INK : overdueGroup ? Color.rgb(236,236,236) : TD_ALT,
                        isToday ? Color.WHITE : overdueGroup ? TD_INK : TD_DIM);
                ((LinearLayout.LayoutParams) relPill.getLayoutParams()).rightMargin = dp(8);
                head.addView(relPill);
                head.addView(tdText(remaining == 0 ? "全部勾完啦" : "还剩 " + remaining + " 件", 12, TD_DIM, false, 16));
                head.addView(tdSpacer(8, 1));
                View cut = new View(this) {
                    @Override protected void onDraw(Canvas c) {
                        Paint p = new Paint();
                        p.setColor(TD_SOFT); p.setStrokeWidth(dp(2));
                        p.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(6), dp(4)}, 0));
                        c.drawLine(0, getHeight() / 2f, getWidth(), getHeight() / 2f, p);
                    }
                };
                cut.setLayoutParams(new LinearLayout.LayoutParams(0, dp(10), 1));
                head.addView(cut);
                head.addView(tdSpacer(8, 1));
                ImageView paw = tdImg(R.drawable.td_paw_solid, 13, 13);
                paw.setAlpha(0.6f);
                head.addView(paw);
                box.addView(head);
                for (JSONObject t : items) box.addView(tdTaskRow(t, today));
            }
        }
        box.addView(tdWeekStrip(tasks));
        // 页脚
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        footer.setPadding(0, dp(40), 0, 0); // mt-10
        LinearLayout catsRow = tdRow();
        catsRow.setGravity(Gravity.CENTER);
        catsRow.addView(tdImg(R.drawable.td_cat_icon_0, 48, 40));
        catsRow.addView(tdSpacer(4, 1));
        catsRow.addView(tdImg(R.drawable.td_cat_icon_3, 38, 32));
        footer.addView(catsRow);
        TextView footTxt = tdText("一件一件勾掉，小猫陪着你", 12, TD_DIM, false, 16);
        footTxt.setPadding(0, dp(8), 0, 0); // gap-2
        footer.addView(footTxt);
        int doneCount = 0;
        for (int i = 0; i < tasks.length(); i++) {
            JSONObject t = tasks.optJSONObject(i);
            if (t != null && t.optBoolean("done")) doneCount++;
        }
        if (doneCount > 0) {
            final int dc = doneCount;
            if (tdConfirmClear) {
                LinearLayout r = tdRow();
                r.setGravity(Gravity.CENTER);
                r.addView(tv("清掉 " + dc + " 件已完成的？", 14, TD_DIM, false));
                TextView confirm = tv("确认清理", 14, TD_INK, true);
                confirm.setPadding(dp(8), dp(6), dp(8), dp(6));
                confirm.setOnClickListener(v -> {
                    JSONArray arr = tdTasks();
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject o = arr.optJSONObject(i);
                        if (o != null && o.optBoolean("done")) {
                            try { o.put("deleted", true); } catch (Exception ignored) {}
                        }
                    }
                    tdSave("td_tasks", arr);
                    tdConfirmClear = false;
                    showTodo();
                });
                r.addView(confirm);
                TextView cancel = tv("算了", 14, TD_DIM, false);
                cancel.setPadding(dp(8), dp(6), dp(8), dp(6));
                cancel.setOnClickListener(v -> { tdConfirmClear = false; showTodo(); });
                r.addView(cancel);
                footer.addView(r);
            } else {
                TextView clear = tv("清理已完成的 " + dc + " 件", 12, TD_DIM, false);
                clear.setPaintFlags(clear.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
                clear.setPadding(dp(8), dp(6), dp(8), dp(6));
                clear.setOnClickListener(v -> { tdConfirmClear = true; showTodo(); });
                footer.addView(clear);
            }
        }
        box.addView(footer);
    }

    private View tdWeekStrip(JSONArray tasks) {
        String today = tdToday();
        if (tdWeekAnchor == null) tdWeekAnchor = tdMondayOf(today);
        LinearLayout card = tdCard(20, 5);
        card.setPadding(dp(12), dp(12), dp(12) + dp(5), dp(12) + dp(5)); // p-3
        LinearLayout.LayoutParams weekLp = (LinearLayout.LayoutParams) card.getLayoutParams();
        weekLp.topMargin = dp(14); // mt-6 减末卡下边距10
        weekLp.bottomMargin = 0;
        LinearLayout row = tdRow();
        TextView prev = tdText("‹", 18, TD_DIM, false, 28);
        prev.setPadding(dp(10), 0, dp(10), 0);
        prev.setOnClickListener(v -> { tdWeekAnchor = tdShift(tdWeekAnchor, -7); showTodo(); });
        row.addView(prev);
        LinearLayout days = tdRow();
        days.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        String[] wd = {"日","一","二","三","四","五","六"};
        for (int i = 0; i < 7; i++) {
            String key = tdShift(tdWeekAnchor, i);
            java.util.Calendar c = tdParse(key);
            int total = 0, remaining = 0;
            for (int j = 0; j < tasks.length(); j++) {
                JSONObject t = tasks.optJSONObject(j);
                if (t != null && key.equals(t.optString("date"))) {
                    total++;
                    if (!t.optBoolean("done")) remaining++;
                }
            }
            boolean active = key.equals(tdSelDate);
            boolean isToday = key.equals(today);
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            cell.setPadding(0, dp(6), 0, dp(6)); // py-1.5
            LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) cellLp.leftMargin = dp(4); // gap-1
            cell.setLayoutParams(cellLp);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(dp(16)); // rounded-2xl
            g.setColor(active ? TD_INK : Color.TRANSPARENT);
            if (active || isToday) g.setStroke(dp(2), TD_INK);
            cell.setBackground(g);
            cell.addView(tdText("周" + wd[c.get(java.util.Calendar.DAY_OF_WEEK) - 1], 11,
                    active ? Color.WHITE : TD_DIM, false, 16));
            cell.addView(tdLine(tdTv(String.valueOf(c.get(java.util.Calendar.DAY_OF_MONTH)), 18,
                    active ? Color.WHITE : TD_INK, true), 24));
            LinearLayout dots = tdRow();
            dots.setGravity(Gravity.CENTER);
            dots.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(8)));
            for (int k = 0; k < Math.min(total, 3); k++) {
                View dot = new View(this);
                GradientDrawable dg = new GradientDrawable();
                dg.setShape(GradientDrawable.OVAL);
                dg.setColor(k < remaining ? (active ? Color.WHITE : TD_INK) : TD_SOFT);
                dot.setBackground(dg);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(6), dp(6));
                dlp.rightMargin = dp(2);
                dot.setLayoutParams(dlp);
                dots.addView(dot);
            }
            cell.addView(dots);
            final String fkey = key;
            cell.setOnClickListener(v -> {
                tdSelDate = fkey.equals(tdSelDate) ? null : fkey;
                if (tdSelDate != null) tdAddDate = tdSelDate;
                showTodo();
            });
            days.addView(cell);
        }
        row.addView(days);
        TextView next = tdText("›", 18, TD_DIM, false, 28);
        next.setPadding(dp(10), 0, dp(10), 0);
        next.setOnClickListener(v -> { tdWeekAnchor = tdShift(tdWeekAnchor, 7); showTodo(); });
        row.addView(next);
        card.addView(row);
        LinearLayout foot = tdRow();
        foot.setPadding(dp(4), dp(8), dp(4), 0); // mt-2 px-1
        foot.addView(tdText(tdSelDate != null ? "正在看 " + tdFormatCn(tdSelDate) : "正在看全部日期", 12, TD_DIM, false, 16));
        if (tdSelDate != null) {
            TextView all = tv("看全部", 12, TD_INK, true);
            all.setPaintFlags(all.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
            all.setPadding(dp(8), 0, dp(8), 0);
            all.setOnClickListener(v -> { tdSelDate = null; showTodo(); });
            foot.addView(all);
        }
        if (!tdWeekAnchor.equals(tdMondayOf(today))) {
            View sp = new View(this);
            sp.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
            foot.addView(sp);
            TextView back = tv("回到本周", 12, TD_INK, true);
            back.setPaintFlags(back.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
            back.setOnClickListener(v -> { tdWeekAnchor = tdMondayOf(today); showTodo(); });
            foot.addView(back);
        }
        card.addView(foot);
        return card;
    }

    // 背单词图表（黑白灰，同空间口径）：
    // 最近一周：按天堆叠柱（下段学习黑、上段复习灰）+ 时长曲线，点某天弹明细。
    // 按月查看：近 12 个月月度汇总，每月一根堆叠柱、柱顶总数，时长同样按月
    // 汇总成柱；当前月横轴标「本月」，不显示未来月。点柱选该月并弹明细
    // （学习/复习/总计），下方当月学习/当月复习数字随所选月原地更新；
    // 横滑在 12 个月窗口内逐月移动选择（到本月为止，不进未来），
    // 纵滑交给外层 ScrollView，不与滚动冲突。浮层画在图表内，不占布局。
    private class TdChart extends View {
        final java.util.List<int[]> data; // new, review, minutes
        final java.util.List<String> labels;
        final java.util.List<String> keys; // 按天 yyyy-MM-dd / 按月 yyyy-MM
        final boolean line;     // 最近一周的时长曲线
        final boolean monthly;  // 按月查看（月度汇总）
        final boolean duration; // 学习时长图（按月为单色柱、按周为曲线）
        int selected = -1;      // 按月时为所选月下标（恒有选中），按天 -1 为未选
        boolean tipVisible = false;
        float downX, downY;
        TdChart(java.util.List<int[]> data, java.util.List<String> labels,
                java.util.List<String> keys, boolean line, boolean monthly,
                boolean duration) {
            super(MainActivity.this);
            this.data = data; this.labels = labels; this.keys = keys;
            this.line = line; this.monthly = monthly; this.duration = duration;
            setContentDescription(monthly
                    ? (duration ? "近12个月学习时长汇总，点某月看该月分钟数"
                                : "近12个月单词输入量汇总，点某月看学习复习和总计")
                    : line ? "学习时长曲线，点某天看当天分钟数"
                    : "单词输入量柱状图，点某天看学习和复习词数");
        }

        private int padL() { return dp(26); }
        private int padR() { return dp(8); }
        private int padT() { return dp(20); }
        private int padB() { return dp(22); }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    downX = e.getX(); downY = e.getY();
                    return true;
                case MotionEvent.ACTION_UP: {
                    float dx = e.getX() - downX;
                    float dy = e.getY() - downY;
                    // 按月横滑：在近 12 个月窗口内逐月移动选择看明细
                    // （左滑看下一月、右滑看上一月，到本月/窗口首月为止，
                    // 不进未来月；图表消费了触摸，卡片横滑收不到，这里自理）
                    if (monthly && Math.abs(dx) > dp(56)
                            && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                        tdShiftSummaryMonth(dx < 0 ? 1 : -1, duration);
                        return true;
                    }
                    // 位移超过点击阈值是滑动不是点击，不选也不收起
                    if (Math.hypot(dx, dy) > dp(12)) return true;
                    performClick();
                    int idx = indexAt(e.getX(), e.getY());
                    if (monthly) {
                        // 点柱选月弹明细；再点同一柱只收浮层，下方数字保留；
                        // 点绘图区外空白同样只收浮层。
                        tdTapSummaryMonth(idx, duration);
                        return true;
                    }
                    selected = (idx < 0 || idx == selected) ? -1 : idx;
                    tipVisible = selected >= 0;
                    setContentDescription(selected < 0
                            ? (line ? "学习时长曲线，点某天看当天分钟数"
                                    : "单词输入量柱状图，点某天看学习和复习词数")
                            : tooltipText(selected));
                    invalidate();
                    return true;
                }
                case MotionEvent.ACTION_CANCEL:
                    return true;
                default:
                    return true;
            }
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }

        // 点在绘图区内按列选最近的一天；绘图区外（轴标签/空白）返回 -1 收起
        private int indexAt(float x, float y) {
            int n = data.size();
            if (n == 0) return -1;
            if (x < padL() || x > getWidth() - padR()
                    || y < 0 || y > getHeight() - padB()) return -1;
            float slot = (getWidth() - padL() - padR()) / (float) n;
            int idx = (int) ((x - padL()) / slot);
            return Math.max(0, Math.min(n - 1, idx));
        }

        private String tooltipText(int i) {
            int[] d = data.get(i);
            if (monthly) {
                String ym = tdVocabMonthLabel(keys.get(i));
                return duration ? ym + " 学习时长" + d[2] + "分钟"
                        : ym + " 学习" + d[0] + "词 复习" + d[1]
                                + "词 总计" + (d[0] + d[1]) + "词";
            }
            java.util.Calendar c = tdParse(keys.get(i));
            String[] wd = {"日", "一", "二", "三", "四", "五", "六"};
            String date = (c.get(java.util.Calendar.MONTH) + 1) + "月"
                    + c.get(java.util.Calendar.DAY_OF_MONTH) + "日（周"
                    + wd[c.get(java.util.Calendar.DAY_OF_WEEK) - 1] + "）";
            return line ? date + "学习时长" + d[2] + "分钟"
                    : date + "学习" + d[0] + "词 复习" + d[1] + "词";
        }

        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            int w = getWidth(), h = getHeight();
            int padL = padL(), padR = padR(), padT = padT(), padB = padB();
            int max = 10;
            for (int[] d : data) max = Math.max(max, duration ? d[2] : d[0] + d[1]);
            max = (int) Math.ceil(max * 1.18);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setTextSize(dp(10));
            // 网格 + y 轴
            for (int i = 0; i <= 4; i++) {
                float y = padT + (h - padT - padB) * i / 4f;
                p.setColor(TD_SOFT); p.setStrokeWidth(1);
                p.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(3), dp(3)}, 0));
                c.drawLine(padL, y, w - padR, y, p);
                p.setPathEffect(null);
                p.setColor(TD_DIM);
                String s = String.valueOf(Math.round(max * (4 - i) / 4f));
                c.drawText(s, padL - p.measureText(s) - dp(4), y + dp(3), p);
            }
            int n = data.size();
            float slot = (w - padL - padR) / (float) Math.max(n, 1);
            float baseY = h - padB;
            float chartH = h - padT - padB;
            // 选中列的竖向虚线引导（黑白灰）
            if (selected >= 0 && selected < n) {
                float cx = padL + slot * selected + slot / 2;
                p.setColor(Color.rgb(184, 184, 184));
                p.setStrokeWidth(dp(1));
                p.setPathEffect(new android.graphics.DashPathEffect(
                        new float[]{dp(3), dp(3)}, 0));
                c.drawLine(cx, padT, cx, baseY, p);
                p.setPathEffect(null);
            }
            float selTopY = baseY;
            if (!line) {
                float barW = Math.min(dp(22), slot * 0.55f);
                for (int i = 0; i < n; i++) {
                    float cx = padL + slot * i + slot / 2;
                    int[] d = data.get(i);
                    // 按月时长：单根黑柱（当月总分钟）；单词量：下黑学习+上灰复习堆叠
                    float newH = chartH * (duration ? d[2] : d[0]) / max;
                    float revH = duration ? 0 : chartH * d[1] / max;
                    p.setColor(TD_INK);
                    c.drawRoundRect(cx - barW / 2, baseY - newH, cx + barW / 2, baseY, dp(4), dp(4), p);
                    if (!duration && d[1] > 0) {
                        p.setColor(Color.rgb(184, 184, 184));
                        c.drawRoundRect(cx - barW / 2, baseY - newH - revH, cx + barW / 2,
                                baseY - newH + dp(4), dp(6), dp(6), p);
                    }
                    if (i == selected) {
                        selTopY = baseY - newH - revH;
                        // 选中柱描边（零值天也给一个小标记框）
                        p.setColor(TD_INK);
                        p.setStyle(Paint.Style.STROKE);
                        p.setStrokeWidth(dp(2));
                        float top = Math.min(selTopY, baseY - dp(6));
                        c.drawRoundRect(cx - barW / 2 - dp(2), top - dp(2),
                                cx + barW / 2 + dp(2), baseY + dp(1), dp(6), dp(6), p);
                        p.setStyle(Paint.Style.FILL);
                    }
                    // 柱顶总数：按月每柱都标（含无记录月的 0），按周只标有数据的天
                    int total = duration ? d[2] : d[0] + d[1];
                    if (monthly || (n <= 7 && total > 0)) {
                        p.setColor(i == selected ? TD_INK : TD_DIM);
                        p.setFakeBoldText(monthly && i == selected);
                        String s = String.valueOf(total);
                        c.drawText(s, cx - p.measureText(s) / 2, baseY - newH - revH - dp(4), p);
                        p.setFakeBoldText(false);
                    }
                }
            } else {
                android.graphics.Path path = new android.graphics.Path();
                for (int i = 0; i < n; i++) {
                    float cx = padL + slot * i + slot / 2;
                    float cy = baseY - chartH * data.get(i)[2] / max;
                    if (i == 0) path.moveTo(cx, cy); else path.lineTo(cx, cy);
                }
                p.setColor(TD_INK); p.setStrokeWidth(dp(2.5f)); p.setStyle(Paint.Style.STROKE);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                for (int i = 0; i < n; i++) {
                    float cx = padL + slot * i + slot / 2;
                    float cy = baseY - chartH * data.get(i)[2] / max;
                    boolean sel = i == selected;
                    if (sel) selTopY = cy;
                    float r = sel ? dp(6) : dp(3.5f);
                    p.setColor(sel ? TD_INK : Color.WHITE);
                    c.drawCircle(cx, cy, r, p);
                    p.setColor(TD_INK); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2));
                    c.drawCircle(cx, cy, r, p);
                    p.setStyle(Paint.Style.FILL);
                    if (n <= 7 && data.get(i)[2] > 0) {
                        p.setColor(TD_DIM);
                        String s = String.valueOf(data.get(i)[2]);
                        c.drawText(s, cx - p.measureText(s) / 2, cy - dp(8), p);
                    }
                }
            }
            int step = (monthly || n <= 7) ? 1 : 5;
            for (int i = 0; i < n; i += step) {
                float cx = padL + slot * i + slot / 2;
                String s = labels.get(i);
                boolean sel = monthly && i == selected;
                p.setColor(sel ? TD_INK : TD_DIM);
                p.setFakeBoldText(sel);
                c.drawText(s, cx - p.measureText(s) / 2, h - dp(6), p);
                p.setFakeBoldText(false);
            }
            // 明细浮层：黑底白字小药丸 + 小三角指向选中柱/点，横向钳在图内
            if (tipVisible && selected >= 0 && selected < n) {
                String text = tooltipText(selected);
                p.setTextSize(dp(12));
                p.setFakeBoldText(true);
                float textW = p.measureText(text);
                float pillW = textW + dp(20);
                float pillH = dp(28);
                float cx = padL + slot * selected + slot / 2;
                float left = Math.max(dp(2), Math.min(cx - pillW / 2, w - pillW - dp(2)));
                float top = selTopY - pillH - dp(10);
                if (top < dp(2)) top = Math.min(selTopY + dp(12), baseY - pillH - dp(2));
                p.setColor(TD_INK);
                c.drawRoundRect(left, top, left + pillW, top + pillH,
                        dp(14), dp(14), p);
                // 小三角：浮层在柱上方时朝下、在下方时朝上
                boolean above = top + pillH <= selTopY;
                float triCx = Math.max(left + dp(14), Math.min(cx, left + pillW - dp(14)));
                android.graphics.Path tri = new android.graphics.Path();
                if (above) {
                    tri.moveTo(triCx - dp(5), top + pillH - dp(1));
                    tri.lineTo(triCx + dp(5), top + pillH - dp(1));
                    tri.lineTo(triCx, top + pillH + dp(5));
                } else {
                    tri.moveTo(triCx - dp(5), top + dp(1));
                    tri.lineTo(triCx + dp(5), top + dp(1));
                    tri.lineTo(triCx, top - dp(5));
                }
                tri.close();
                c.drawPath(tri, p);
                p.setColor(Color.WHITE);
                Paint.FontMetrics fm = p.getFontMetrics();
                float baseline = top + pillH / 2 - (fm.ascent + fm.descent) / 2;
                c.drawText(text, left + (pillW - textW) / 2, baseline, p);
                p.setFakeBoldText(false);
            }
        }
    }

    private JSONObject tdVocabOn(JSONArray arr, String date) {
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && date.equals(o.optString("date"))) return o;
        }
        return null;
    }

    private String tdPendingShot = "";


    // 累计签到 = 存活打卡日数（按日期去重），无基线常量：
    // 2026-12-23 她纠正后只剩真实两天（12-21、12-22），累计 2 天，
    // 今天打卡后累计 3 天。
    private int tdVocabTotalDays(JSONArray arr) {
        java.util.Set<String> dates = new java.util.HashSet<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String d = tdStr(o, "date").trim();
            if (d.matches("\\d{4}-\\d{2}-\\d{2}")) dates.add(d);
        }
        return dates.size();
    }

    // 打卡日历月份导航：默认当前年月，左右滑/点箭头切月、跨年自动进位，
    // 不能滑到未来月份。数据分析「按月查看」是近 12 个月汇总、另有选月状态，
    // 两边互不影响（同空间口径）。
    private String tdVocabMonthKey(String today) {
        String cur = today.substring(0, 7);
        if (tdVocabMonthKey == null || tdVocabMonthKey.compareTo(cur) > 0)
            tdVocabMonthKey = cur;
        return tdVocabMonthKey;
    }

    private String tdVocabMonthLabel(String monthKey) {
        java.util.Calendar c = tdParse(monthKey + "-01");
        return c.get(java.util.Calendar.YEAR) + "年"
                + (c.get(java.util.Calendar.MONTH) + 1) + "月";
    }

    private boolean tdVocabCanNextMonth(String today) {
        return tdVocabMonthKey(today).compareTo(today.substring(0, 7)) < 0;
    }

    private void tdShiftVocabMonth(int delta) {
        String today = tdToday();
        java.util.Calendar c = tdParse(tdVocabMonthKey(today) + "-01");
        c.add(java.util.Calendar.MONTH, delta);
        String key = tdKey(c).substring(0, 7);
        if (key.compareTo(today.substring(0, 7)) > 0) return;
        tdVocabMonthKey = key;
        showTodo();
    }

    private TextView tdMonthArrow(String glyph, boolean enabled, int delta) {
        TextView t = tdText(glyph, 16, TD_INK, false, 20);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(Color.WHITE);
        g.setStroke(dp(2), TD_SOFT);
        t.setBackground(g);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
        t.setAlpha(enabled ? 1f : 0.3f);
        if (enabled) t.setOnClickListener(v -> tdShiftVocabMonth(delta));
        return t;
    }

    // 横向滑动切月份：纵向滚动交给 ScrollView，横向位移够大才切（同空间阈值）。
    private void tdAttachMonthSwipe(View view, boolean enabled) {
        if (!enabled) return;
        final float[] down = new float[2];
        view.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                down[0] = e.getX(); down[1] = e.getY();
            } else if (e.getAction() == MotionEvent.ACTION_UP) {
                float dx = e.getX() - down[0];
                float dy = e.getY() - down[1];
                if (Math.abs(dx) > dp(56) && Math.abs(dx) > Math.abs(dy) * 1.5f)
                    tdShiftVocabMonth(dx < 0 ? 1 : -1);
            }
            return false;
        });
    }

    // ---- 按月查看：近 12 个月月度汇总（同空间口径）----
    // 窗口 = 本月往前数 11 个月到本月，跨年由 Calendar 进位
    // （如 2027 年 1 月窗口为 2026-02 … 2026-12、本月），不显示未来月，
    // 也不做可滚到更早的滚动窗口：横轴恒为这 12 个月，横滑只在窗口内选月。
    private java.util.List<String> tdSummaryMonthKeys(String today) {
        java.util.List<String> keys = new ArrayList<>();
        java.util.Calendar c = tdParse(today.substring(0, 7) + "-01");
        c.add(java.util.Calendar.MONTH, -11);
        for (int i = 0; i < 12; i++) {
            keys.add(tdKey(c).substring(0, 7));
            c.add(java.util.Calendar.MONTH, 1);
        }
        return keys;
    }

    // 所选月钳在窗口内：没选过、选到了未来或已滑出窗口，一律回本月。
    private String tdSummarySelectedKey(String today) {
        java.util.List<String> keys = tdSummaryMonthKeys(today);
        if (tdVocabSummaryMonthKey == null || !keys.contains(tdVocabSummaryMonthKey))
            tdVocabSummaryMonthKey = keys.get(keys.size() - 1);
        return tdVocabSummaryMonthKey;
    }

    // 横轴标签：本月标「本月」，其余两位数月份（07、08 … 11、12、01）。
    private String tdSummaryMonthLabel(String monthKey, String today) {
        if (monthKey.equals(today.substring(0, 7))) return "本月";
        return monthKey.substring(5, 7);
    }

    // 点柱选月：点新月选中并弹明细；再点同一柱/点空白只收浮层，
    // 所选月与下方数字保留。原地更新，不重绘整页。
    private void tdTapSummaryMonth(int idx, boolean duration) {
        if (tdMonthKeys == null) return;
        if (idx < 0) {
            tdVocabSummaryTip = false;
            tdRefreshSummarySelection();
            return;
        }
        String key = tdMonthKeys.get(idx);
        boolean same = key.equals(tdVocabSummaryMonthKey);
        tdVocabSummaryMonthKey = key;
        tdVocabSummaryTip = !(same && tdVocabSummaryTip
                && tdVocabSummaryTipDuration == duration);
        tdVocabSummaryTipDuration = duration;
        tdRefreshSummarySelection();
    }

    // 横滑逐月移动选择并弹明细；窗口两端钳住，不进未来月。
    private void tdShiftSummaryMonth(int delta, boolean duration) {
        if (tdMonthKeys == null) return;
        int idx = tdMonthKeys.indexOf(tdSummarySelectedKey(tdToday()));
        int next = Math.max(0, Math.min(tdMonthKeys.size() - 1, idx + delta));
        if (next == idx) return;
        tdVocabSummaryMonthKey = tdMonthKeys.get(next);
        tdVocabSummaryTip = true;
        tdVocabSummaryTipDuration = duration;
        tdRefreshSummarySelection();
    }

    // 卡片空白处横滑同样逐月选月（图表本体在 TdChart 里自理）；
    // 纵滑不拦截，交给 ScrollView。
    private void tdAttachSummarySwipe(View view, boolean duration) {
        final float[] down = new float[2];
        view.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                down[0] = e.getX(); down[1] = e.getY();
            } else if (e.getAction() == MotionEvent.ACTION_UP) {
                float dx = e.getX() - down[0];
                float dy = e.getY() - down[1];
                if (Math.abs(dx) > dp(56) && Math.abs(dx) > Math.abs(dy) * 1.5f)
                    tdShiftSummaryMonth(dx < 0 ? 1 : -1, duration);
            }
            return false;
        });
    }

    // 所选月变化后原地刷新：两张图选中柱/浮层 + 下方当月学习/当月复习等数字。
    private void tdRefreshSummarySelection() {
        if (tdMonthKeys == null || tdMonthData == null) return;
        String today = tdToday();
        String selKey = tdSummarySelectedKey(today);
        int idx = tdMonthKeys.indexOf(selKey);
        int[] d = tdMonthData.get(idx);
        if (tdMonthBarChart != null) {
            tdMonthBarChart.selected = idx;
            tdMonthBarChart.tipVisible = tdVocabSummaryTip && !tdVocabSummaryTipDuration;
            tdMonthBarChart.setContentDescription(tdVocabSummaryTip
                    && !tdVocabSummaryTipDuration
                    ? tdMonthBarChart.tooltipText(idx)
                    : "近12个月单词输入量汇总，点某月看学习复习和总计");
            tdMonthBarChart.invalidate();
        }
        if (tdMonthDurChart != null) {
            tdMonthDurChart.selected = idx;
            tdMonthDurChart.tipVisible = tdVocabSummaryTip && tdVocabSummaryTipDuration;
            tdMonthDurChart.setContentDescription(tdVocabSummaryTip
                    && tdVocabSummaryTipDuration
                    ? tdMonthDurChart.tooltipText(idx)
                    : "近12个月学习时长汇总，点某月看该月分钟数");
            tdMonthDurChart.invalidate();
        }
        boolean cur = selKey.equals(today.substring(0, 7));
        String m = String.valueOf(Integer.parseInt(selKey.substring(5, 7)));
        if (tdMonthLearnLabel != null)
            tdMonthLearnLabel.setText(cur ? "当月学习" : m + "月学习");
        if (tdMonthRevLabel != null)
            tdMonthRevLabel.setText(cur ? "当月复习" : m + "月复习");
        if (tdMonthLearnNum != null) tdSetBigNum(tdMonthLearnNum, d[0], "词");
        if (tdMonthRevNum != null) tdSetBigNum(tdMonthRevNum, d[1], "词");
        if (tdMonthSumTv != null)
            tdMonthSumTv.setText(tdVocabMonthLabel(selKey) + "合计：学习 " + d[0]
                    + " 词 · 复习 " + d[1] + " 词 · 总计 " + (d[0] + d[1])
                    + " 词 · 时长 " + d[2] + " 分钟");
        if (tdMonthDurSelTv != null)
            tdMonthDurSelTv.setText((cur ? "本月 " : m + "月 ") + d[2] + " 分钟");
    }

    // 每日背单词待办（与空间同口径）：sync_id 确定性 vocab-task-<date>，
    // 空间/App 谁先生成都是同一条，同步合并只剩一份。App 本地生成时
    // updated_at 压到当天零点：她在空间手动删掉这条的墓碑（时间更晚）
    // 能压过本地生成，不会把删掉的待办复活；本地已有墓碑则不重建。
    // 过去未完成的 vocab-task-* 自动归档，不堆逾期欠账；手动任务不碰。
    private void tdEnsureDailyVocabTask() {
        String today = tdToday();
        JSONArray raw = tdLoad("td_tasks");
        if (raw == null) { tdTasks(); raw = tdLoad("td_tasks"); }
        if (raw == null) return;
        String syncId = "vocab-task-" + today;
        JSONObject existing = null;
        boolean tombToday = false, changed = false;
        for (int i = 0; i < raw.length(); i++) {
            JSONObject o = raw.optJSONObject(i);
            if (o == null) continue;
            String sid = tdStr(o, "sync_id");
            String date = tdStr(o, "date");
            try {
                if (sid.startsWith("vocab-task-") && date.compareTo(today) < 0
                        && !o.optBoolean("done") && !o.optBoolean("deleted")) {
                    o.put("deleted", true);
                    changed = true;
                }
            } catch (Exception ignored) {}
            if (syncId.equals(sid) && o.optBoolean("deleted")) tombToday = true;
            if (!o.optBoolean("deleted") && today.equals(date)
                    && "背单词".equals(tdStr(o, "title").trim())
                    && (syncId.equals(sid) || "不背单词打卡".equals(tdStr(o, "note").trim()))) {
                if (existing == null || syncId.equals(sid)) existing = o;
            }
        }
        boolean checkedIn = tdVocabOn(tdVocab(), today) != null;
        try {
            if (existing == null && !tombToday) {
                JSONObject t = tdTask(tdRawMaxTaskId() + 1, today, "背单词",
                        "不背单词打卡", "雅思", false, "", checkedIn);
                t.put("sync_id", syncId);
                t.put("completed_date", checkedIn ? today : "");
                t.put("updated_at", tdParse(today).getTimeInMillis());
                t.put("origin", "app");
                t.put("deleted", false);
                raw.put(t);
                changed = true;
            } else if (existing != null && checkedIn
                    && (!existing.optBoolean("done")
                        || tdStr(existing, "completed_date").trim().isEmpty())) {
                existing.put("done", true);
                existing.put("completed_date", today);
                changed = true;
            }
        } catch (Exception ignored) {}
        if (changed) tdSave("td_tasks", tdVisible(raw));
    }

    // 打卡/撤销时同步勾选或取消当天「背单词」待办（同空间）；
    // 待办不存在或已被她手动删掉则不重建，尊重删除。
    private void tdSetVocabTaskDone(String date, boolean done) {
        JSONArray raw = tdLoad("td_tasks");
        if (raw == null) return;
        String syncId = "vocab-task-" + date;
        JSONObject target = null;
        for (int i = 0; i < raw.length(); i++) {
            JSONObject o = raw.optJSONObject(i);
            if (o == null || o.optBoolean("deleted")) continue;
            String sid = tdStr(o, "sync_id");
            if (date.equals(tdStr(o, "date"))
                    && "背单词".equals(tdStr(o, "title").trim())
                    && (syncId.equals(sid) || "不背单词打卡".equals(tdStr(o, "note").trim()))) {
                if (target == null || syncId.equals(sid)) target = o;
            }
        }
        if (target == null) return;
        if (target.optBoolean("done") == done
                && (!done || date.equals(tdStr(target, "completed_date").trim()))) return;
        try {
            target.put("done", done);
            target.put("completed_date", done ? date : "");
        } catch (Exception ignored) {}
        tdSave("td_tasks", tdVisible(raw));
    }

    // 打卡日历：黑白灰版（同空间）。已打卡黑底白字实心圆，今天描边，
    // 未来日期置灰；左右滑/点箭头切月（与按月汇总选月互不影响）。
    private LinearLayout tdVocabCalendar(JSONArray arr, String today,
                                         int streak, int totalDays) {
        String monthKey = tdVocabMonthKey(today);
        LinearLayout card = tdCard(20, 5);
        LinearLayout.LayoutParams cardLp = (LinearLayout.LayoutParams) card.getLayoutParams();
        cardLp.topMargin = dp(16); // mt-4
        cardLp.bottomMargin = 0;
        LinearLayout head = tdRow();
        head.addView(tdImg(R.drawable.td_paw_solid, 16, 16));
        head.addView(tdSpacer(8, 1)); // gap-2
        head.addView(tdLine(tdTv("打卡日历", 18, TD_INK, true), 28));
        View sp = new View(this);
        sp.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
        head.addView(sp);
        head.addView(tdMonthArrow("‹", true, -1));
        TextView title = tdLine(tdTv(tdVocabMonthLabel(monthKey), 16, TD_INK, true), 24);
        title.setGravity(Gravity.CENTER);
        title.setLayoutParams(new LinearLayout.LayoutParams(dp(96), ViewGroup.LayoutParams.WRAP_CONTENT));
        head.addView(title);
        head.addView(tdMonthArrow("›", tdVocabCanNextMonth(today), 1));
        card.addView(head);
        LinearLayout weekRow = tdRow();
        weekRow.setPadding(0, dp(12), 0, 0); // mt-3
        for (String w : new String[]{"周一", "周二", "周三", "周四", "周五", "周六", "周日"}) {
            TextView t = tdText(w, 11, TD_DIM, false, 16);
            t.setGravity(Gravity.CENTER);
            t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            weekRow.addView(t);
        }
        card.addView(weekRow);
        java.util.Calendar first = tdParse(monthKey + "-01");
        int daysInMonth = first.getActualMaximum(java.util.Calendar.DAY_OF_MONTH);
        int firstOffset = (first.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7; // 周一=0
        int cells = firstOffset + daysInMonth;
        int rows = (cells + 6) / 7;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = tdRow();
            if (r == 0) row.setPadding(0, dp(6), 0, 0); // mt-1.5
            for (int col = 0; col < 7; col++) {
                LinearLayout cell = new LinearLayout(this);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(0, dp(2), 0, dp(2)); // py-0.5
                cell.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                int day = r * 7 + col - firstOffset + 1;
                if (day >= 1 && day <= daysInMonth) {
                    String key = tdShift(monthKey + "-01", day - 1);
                    boolean checked = tdVocabOn(arr, key) != null;
                    boolean isToday = key.equals(today);
                    boolean isFuture = key.compareTo(today) > 0;
                    TextView t = tdText(String.valueOf(day), 14,
                            checked ? Color.WHITE : isFuture ? TD_SOFT : TD_INK,
                            checked || isToday, 20);
                    t.setGravity(Gravity.CENTER);
                    GradientDrawable g = new GradientDrawable();
                    g.setShape(GradientDrawable.OVAL);
                    g.setColor(checked ? TD_INK : Color.TRANSPARENT);
                    if (isToday) g.setStroke(dp(2), TD_INK);
                    t.setBackground(g);
                    t.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36))); // h-9 w-9
                    cell.addView(t);
                }
                row.addView(cell);
            }
            card.addView(row);
        }
        View cut = new View(this) {
            @Override protected void onDraw(Canvas c) {
                Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                paint.setColor(TD_SOFT);
                paint.setStrokeWidth(dp(2));
                paint.setPathEffect(new android.graphics.DashPathEffect(
                        new float[]{dp(5), dp(4)}, 0));
                c.drawLine(0, dp(1), getWidth(), dp(1), paint);
            }
        };
        LinearLayout.LayoutParams cutLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2));
        cutLp.topMargin = dp(12); // mt-3
        cut.setLayoutParams(cutLp);
        card.addView(cut);
        LinearLayout stats = tdRow();
        stats.setPadding(0, dp(12), 0, 0); // pt-3
        String[][] statVals = {{"连续签到", String.valueOf(streak)},
                {"累计签到", String.valueOf(totalDays)}};
        for (String[] sv : statVals) {
            LinearLayout c = new LinearLayout(this);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            c.addView(tdText(sv[0], 12, TD_DIM, false, 16));
            c.addView(tdBigNumUnit(Integer.parseInt(sv[1]), "天"));
            stats.addView(c);
        }
        card.addView(stats);
        TextView note = tdText("左右滑可以看别的月份",
                11, TD_DIM, false, 16);
        note.setPadding(0, dp(4), 0, 0); // mt-1
        card.addView(note);
        tdAttachMonthSwipe(card, true);
        return card;
    }

    private void tdVocabPage(LinearLayout box) {
        String today = tdToday();
        JSONArray arr = tdVocab();
        JSONObject done = tdVocabOn(arr, today);
        int streak = 0;
        String cursor = done != null ? today : tdShift(today, -1);
        while (tdVocabOn(arr, cursor) != null) { streak++; cursor = tdShift(cursor, -1); }
        LinearLayout card = tdCard(20, 5);
        LinearLayout.LayoutParams vocabLp = (LinearLayout.LayoutParams) card.getLayoutParams();
        vocabLp.topMargin = dp(16); // section mt-4
        vocabLp.bottomMargin = 0;
        LinearLayout head = tdRow();
        head.addView(tdImg(R.drawable.td_cat_icon_0, 36, 30)); // CatFace size30
        head.addView(tdSpacer(8, 1)); // gap-2
        head.addView(tdLine(tdTv("每日背单词", 18, TD_INK, true), 28));
        if (streak > 0) { head.addView(tdSpacer(8, 1)); head.addView(tdBadge("连续 " + streak + " 天", TD_INK, Color.WHITE)); }
        View sp = new View(this);
        sp.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
        head.addView(sp);
        String[] wd = {"日","一","二","三","四","五","六"};
        for (int i = 6; i >= 0; i--) {
            String key = tdShift(today, -i);
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            if (tdVocabOn(arr, key) != null) col.addView(tdImg(R.drawable.td_paw_solid, 13, 13));
            else {
                View ring = new View(this);
                GradientDrawable g = new GradientDrawable();
                g.setShape(GradientDrawable.OVAL);
                g.setColor(Color.TRANSPARENT); g.setStroke(dp(2), TD_SOFT);
                ring.setBackground(g);
                ring.setLayoutParams(new LinearLayout.LayoutParams(dp(13), dp(13)));
                col.addView(ring);
            }
            TextView wdTv = tdText(wd[tdParse(key).get(java.util.Calendar.DAY_OF_WEEK) - 1], 10, TD_DIM, false, 14);
            wdTv.setPadding(0, dp(2), 0, 0); // gap-0.5
            col.addView(wdTv);
            head.addView(col);
            if (i > 0) head.addView(tdSpacer(4, 1)); // gap-1
        }
        card.addView(head);
        if (done != null) {
            LinearLayout r = tdRow();
            r.setPadding(0, dp(10), 0, 0);
            if (!done.optString("shot").isEmpty()) {
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                GradientDrawable shotBg = new GradientDrawable();
                shotBg.setColor(Color.WHITE); shotBg.setCornerRadius(dp(8)); // rounded-lg
                shotBg.setStroke(dp(2), TD_INK);
                iv.setBackground(shotBg);
                iv.setPadding(dp(2), dp(2), dp(2), dp(2));
                iv.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(64))); // w-12 h-16
                try { iv.setImageURI(Uri.parse(done.optString("shot"))); } catch (Exception ignored) {}
                r.addView(iv);
                r.addView(tdSpacer(12, 1));
            }
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            texts.addView(tdText("今天背完啦，新词 " + done.optInt("new_count") + " 个 · 复习 "
                    + done.optInt("review_count") + " 个"
                    + (done.optInt("study_minutes") > 0 ? " · 学了 " + done.optInt("study_minutes") + " 分钟" : ""),
                    14, TD_INK, false, 20));
            TextView sub2 = tdText("截图收到，小念念认证。明天继续，不许断！", 12, TD_DIM, false, 16);
            sub2.setPadding(0, dp(2), 0, 0);
            texts.addView(sub2);
            r.addView(texts);
            TextView undo = tdText("撤销", 12, TD_DIM, false, 16);
            undo.setPadding(dp(8), 0, dp(8), 0); // px-2
            undo.setPaintFlags(undo.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
            undo.setOnClickListener(v -> {
                JSONArray a = tdVocab();
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.optJSONObject(i);
                    if (o != null && today.equals(o.optString("date"))) {
                        try { o.put("deleted", true); } catch (Exception ignored) {}
                    }
                }
                tdSave("td_vocab", a);
                tdSetVocabTaskDone(today, false);
                showTodo();
            });
            r.addView(undo);
            card.addView(r);
        } else {
            TextView warn = tdText("今天还没背！背完把截图传上来打卡，小念念晚上会来查，没打卡就轰炸你。", 14, TD_INK, false, 20);
            warn.setPadding(0, dp(10), 0, 0); // mt-2.5
            card.addView(warn);
            TdFlow inputs = new TdFlow(8); // flex-wrap gap-2 mt-2.5
            inputs.setPadding(0, dp(10), 0, 0);
            EditText newIn = tdNumInput("0");
            EditText revIn = tdNumInput("0");
            EditText minIn = tdNumInput("分钟");
            ((LinearLayout.LayoutParams) minIn.getLayoutParams()).width = dp(80); // w-20
            String[] inLabels = {"新词", "复习", "时长"};
            EditText[] inFields = {newIn, revIn, minIn};
            for (int i = 0; i < 3; i++) {
                LinearLayout g = tdRow();
                g.addView(tdText(inLabels[i], 12, TD_DIM, false, 16));
                g.addView(tdSpacer(4, 1)); // gap-1
                g.addView(inFields[i]);
                inputs.addView(g);
            }
            card.addView(inputs);
            TextView err = tdText("", 12, TD_INK, true, 16);
            err.setPadding(0, dp(8), 0, 0); // mt-2
            TdFlow btns = inputs; // 按钮与输入同排 flex-wrap（空间同一行）
            TextView shotBtn = tdWhiteBtn(tdPendingShot.isEmpty() ? "传截图" : "截图选好啦", v -> {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.setType("image/*");
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                try { startActivityForResult(intent, 1010); } catch (Exception ignored) {}
            });
            btns.addView(shotBtn);
            btns.addView(tdBlackBtn("🐾 打卡", v -> {
                if (tdPendingShot.isEmpty()) {
                    err.setText("先把不背单词的截图传上来，截图为证！");
                    shotBtn.performClick();
                    return;
                }
                JSONObject o = new JSONObject();
                try {
                    o.put("date", today);
                    o.put("new_count", tdParseNum(newIn.getText().toString()));
                    o.put("review_count", tdParseNum(revIn.getText().toString()));
                    o.put("study_minutes", tdParseNum(minIn.getText().toString()));
                    o.put("shot", tdPendingShot);
                } catch (Exception ignored) {}
                JSONArray a = tdVocab();
                a.put(o);
                tdSave("td_vocab", a);
                tdSetVocabTaskDone(today, true);
                tdPendingShot = "";
                showTodo();
            }));
            card.addView(err);
        }
        box.addView(card);
        // 打卡日历（同空间顺序：打卡卡→日历→分析）；日历自己切月，
        // 与下方按月汇总的选月互不影响。
        box.addView(tdVocabCalendar(arr, today, streak, tdVocabTotalDays(arr)));
        // 数据分析 mt-6 px-1 gap-2
        boolean monthly = tdVocabRange.equals("month");
        LinearLayout aHead = tdRow();
        aHead.setPadding(dp(4), dp(24), dp(4), dp(12));
        aHead.addView(tdImg(R.drawable.td_paw_solid, 16, 16));
        aHead.addView(tdSpacer(8, 1));
        aHead.addView(tdLine(tdTv("背单词数据分析", 18, TD_INK, true), 28));
        View sp2 = new View(this);
        sp2.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
        aHead.addView(sp2);
        for (String[] rg : new String[][]{{"week", "最近一周"}, {"month", "按月查看"}}) {
            TextView rc = tdChip(rg[1], tdVocabRange.equals(rg[0]),
                    v -> { tdVocabRange = rg[0]; tdVocabSummaryTip = false; showTodo(); });
            rc.setPadding(dp(12), dp(4), dp(12), dp(4)); // px-3 py-1
            LinearLayout.LayoutParams rcLp = (LinearLayout.LayoutParams) rc.getLayoutParams();
            rcLp.rightMargin = rg[0].equals("week") ? dp(4) : 0; // gap-1
            rcLp.bottomMargin = 0;
            aHead.addView(rc);
        }
        box.addView(aHead);
        // 最近一周按天；按月查看为近 12 个月月度汇总（本月往前 11 个月，
        // 跨年进位、不显示未来月）。只汇总实际打卡记录，无记录月为 0，
        // 不导入不背单词截图的历史数字（同空间口径）。
        java.util.List<String> keys = new ArrayList<>();
        java.util.List<int[]> data = new ArrayList<>();
        java.util.List<String> labels = new ArrayList<>();
        int sumNew = 0, sumRev = 0, sumMin = 0;
        JSONObject todayObj = tdVocabOn(arr, today);
        int[] todayData = todayObj == null ? new int[]{0, 0, 0}
                : new int[]{todayObj.optInt("new_count"), todayObj.optInt("review_count"),
                        todayObj.optInt("study_minutes")};
        if (!monthly) {
            for (int i = 6; i >= 0; i--) keys.add(tdShift(today, -i));
            for (String key : keys) {
                JSONObject o = tdVocabOn(arr, key);
                int[] d = o == null ? new int[]{0, 0, 0}
                        : new int[]{o.optInt("new_count"), o.optInt("review_count"),
                                o.optInt("study_minutes")};
                data.add(d);
                sumNew += d[0]; sumRev += d[1]; sumMin += d[2];
                java.util.Calendar c = tdParse(key);
                labels.add(key.equals(today) ? "今日"
                        : (c.get(java.util.Calendar.MONTH) + 1) + "-"
                                + String.format(Locale.US, "%02d",
                                        c.get(java.util.Calendar.DAY_OF_MONTH)));
            }
            tdMonthKeys = null; tdMonthData = null;
            tdMonthBarChart = null; tdMonthDurChart = null;
        } else {
            keys = tdSummaryMonthKeys(today);
            java.util.Map<String, int[]> byMonth = new java.util.HashMap<>();
            for (String k : keys) byMonth.put(k, new int[]{0, 0, 0});
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String date = tdStr(o, "date").trim();
                if (!date.matches("\\d{4}-\\d{2}-\\d{2}")) continue;
                int[] d = byMonth.get(date.substring(0, 7));
                if (d == null) continue; // 窗口外（含未来月）不进汇总
                d[0] += o.optInt("new_count");
                d[1] += o.optInt("review_count");
                d[2] += o.optInt("study_minutes");
            }
            for (String k : keys) {
                int[] d = byMonth.get(k);
                data.add(d);
                labels.add(tdSummaryMonthLabel(k, today));
                sumNew += d[0]; sumRev += d[1]; sumMin += d[2];
            }
            tdMonthKeys = keys; tdMonthData = data;
        }
        String selKey = monthly ? tdSummarySelectedKey(today) : null;
        int selIdx = monthly ? keys.indexOf(selKey) : -1;
        int[] selData = monthly ? data.get(selIdx) : todayData;
        String rangeName = monthly ? "近12个月" : "最近一周";
        LinearLayout barCard = tdCard(20, 5);
        LinearLayout.LayoutParams barCardLp = (LinearLayout.LayoutParams) barCard.getLayoutParams();
        barCardLp.bottomMargin = 0;
        if (monthly) tdAttachSummarySwipe(barCard, false);
        LinearLayout bh = tdRow();
        bh.addView(tdLine(tdTv("单词输入量", 16, TD_INK, true), 24));
        View sp3 = new View(this);
        sp3.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
        bh.addView(sp3);
        bh.addView(tdLegendDot(TD_INK, "学习"));
        bh.addView(tdLegendDot(Color.rgb(184, 184, 184), "复习"));
        barCard.addView(bh);
        if (monthly) {
            TextView hint = tdText("近12个月 · 点柱子或左右滑看某月", 11, TD_DIM, false, 16);
            hint.setPadding(0, dp(2), 0, 0);
            barCard.addView(hint);
        }
        TdChart bar = new TdChart(data, labels, keys, false, monthly, false);
        if (monthly) {
            bar.selected = selIdx;
            bar.tipVisible = tdVocabSummaryTip && !tdVocabSummaryTipDuration;
            tdMonthBarChart = bar;
        }
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(208)); // h-52
        barLp.topMargin = dp(8); // mt-2
        bar.setLayoutParams(barLp);
        barCard.addView(bar);
        boolean windowEmpty = sumNew + sumRev + sumMin == 0;
        if (windowEmpty) {
            TextView emptyChart = tdText(monthly
                    ? "近12个月还没有打卡记录，今天背完打卡，本月柱子就会长出来"
                    : "还没有打卡数据，今天背完打卡，这里就会长出小柱子",
                    12, TD_DIM, false, 16);
            emptyChart.setGravity(Gravity.CENTER);
            emptyChart.setPadding(0, dp(4), 0, 0);
            barCard.addView(emptyChart);
        }
        // 下方数字：最近一周为当日学习/当日复习；按月为所选月的
        // 当月学习/当月复习（选别的月时标签换成该月），点柱原地更新。
        LinearLayout todayRow = tdRow();
        todayRow.setPadding(0, dp(12), 0, 0);
        LinearLayout c1 = new LinearLayout(this);
        c1.setOrientation(LinearLayout.VERTICAL);
        c1.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView learnLabel = tdText(monthly ? "当月学习" : "当日学习", 12, TD_DIM, false, 16);
        TextView learnNum = tdBigNum(selData[0]);
        c1.addView(learnLabel);
        c1.addView(learnNum);
        todayRow.addView(c1);
        LinearLayout c2 = new LinearLayout(this);
        c2.setOrientation(LinearLayout.VERTICAL);
        c2.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView revLabel = tdText(monthly ? "当月复习" : "当日复习", 12, TD_DIM, false, 16);
        TextView revNum = tdBigNum(selData[1]);
        c2.addView(revLabel);
        c2.addView(revNum);
        todayRow.addView(c2);
        barCard.addView(todayRow);
        TextView sumTv = tdText("", 12, TD_DIM, false, 16);
        sumTv.setPadding(0, dp(8), 0, 0); // mt-2
        barCard.addView(sumTv);
        box.addView(barCard);
        LinearLayout lineCard = tdCard(20, 5);
        LinearLayout.LayoutParams lineLp = (LinearLayout.LayoutParams) lineCard.getLayoutParams();
        lineLp.topMargin = dp(16); // mt-4
        lineLp.bottomMargin = 0;
        if (monthly) tdAttachSummarySwipe(lineCard, true);
        LinearLayout lh = tdRow();
        lh.addView(tdLine(tdTv("学习时长", 16, TD_INK, true), 24));
        lh.addView(tdSpacer(8, 1));
        lh.addView(tdText(rangeName + " · 分钟", 12, TD_DIM, false, 16));
        View sp4 = new View(this);
        sp4.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
        lh.addView(sp4);
        TextView durSelTv = null;
        if (monthly) {
            durSelTv = tdText("", 12, TD_DIM, false, 16);
            lh.addView(durSelTv);
        } else {
            lh.addView(tdText("当日 ", 12, TD_DIM, false, 16));
            lh.addView(tdLine(tdTv(String.valueOf(todayData[2]), 16, TD_INK, true), 24));
            lh.addView(tdText(" 分钟", 12, TD_DIM, false, 16));
        }
        lineCard.addView(lh);
        // 学习时长：最近一周为按天曲线，按月同样月度汇总成柱（柱顶当月总分钟）
        TdChart line = new TdChart(data, labels, keys, !monthly, monthly, true);
        if (monthly) {
            line.selected = selIdx;
            line.tipVisible = tdVocabSummaryTip && tdVocabSummaryTipDuration;
            tdMonthDurChart = line;
        }
        LinearLayout.LayoutParams lineChartLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(176)); // h-44
        lineChartLp.topMargin = dp(8);
        line.setLayoutParams(lineChartLp);
        lineCard.addView(line);
        boolean hasMin = false;
        for (int[] d : data) if (d[2] > 0) hasMin = true;
        if (!hasMin) {
            TextView emptyLine = tdText(monthly
                    ? "近12个月还没有学习时长记录，打卡时填一下分钟数"
                    : "打卡时填一下学习时长，这里会画出你的坚持曲线",
                    12, TD_DIM, false, 16);
            emptyLine.setGravity(Gravity.CENTER);
            emptyLine.setPadding(0, dp(4), 0, 0);
            lineCard.addView(emptyLine);
        }
        if (monthly) {
            tdMonthLearnLabel = learnLabel; tdMonthLearnNum = learnNum;
            tdMonthRevLabel = revLabel; tdMonthRevNum = revNum;
            tdMonthSumTv = sumTv; tdMonthDurSelTv = durSelTv;
            tdRefreshSummarySelection(); // 按所选月填下方数字（默认本月）
        } else {
            tdMonthLearnLabel = null; tdMonthLearnNum = null;
            tdMonthRevLabel = null; tdMonthRevNum = null;
            tdMonthSumTv = null; tdMonthDurSelTv = null;
            sumTv.setText(rangeName + "合计：学习 " + sumNew + " 词 · 复习 " + sumRev
                    + " 词 · 时长 " + sumMin + " 分钟");
        }
        int totNew = 0, totRev = 0, totMin = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            totNew += o.optInt("new_count"); totRev += o.optInt("review_count");
            totMin += o.optInt("study_minutes");
        }
        LinearLayout tot = tdRow();
        tot.setPadding(0, dp(12), 0, 0);
        tot.addView(tdImg(R.drawable.td_paw_solid, 12, 12));
        tot.addView(tdSpacer(4, 1));
        tot.addView(tdText("累计打卡 " + tdVocabTotalDays(arr) + " 天 · 累计新词 " + totNew
                + " 词 · 累计复习 " + totRev + " 词 · 累计时长 " + totMin + " 分钟", 12, TD_DIM, false, 16));
        lineCard.addView(tot);
        box.addView(lineCard);
    }

    private View tdLegendDot(int color, String label) {
        LinearLayout r = tdRow();
        View dot = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL); g.setColor(color);
        dot.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(10), dp(10));
        lp.rightMargin = dp(4); lp.leftMargin = dp(12); // gap-3 组间 gap-1 点字
        dot.setLayoutParams(lp);
        r.addView(dot);
        r.addView(tdText(label, 12, TD_DIM, false, 16));
        return r;
    }

    private TextView tdBigNum(int n) {
        return tdBigNumUnit(n, "词");
    }

    // text-3xl 数字 + ml-1 text-sm dim 单位（词/天）
    private TextView tdBigNumUnit(int n, String unit) {
        TextView t = tdLine(tdTv(String.valueOf(n), 30, TD_INK, true), 36);
        tdSetBigNum(t, n, unit);
        return t;
    }

    private void tdSetBigNum(TextView t, int n, String unit) {
        android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder();
        b.append(String.valueOf(n));
        int st = b.length();
        b.append(" ").append(unit);
        b.setSpan(new android.text.style.RelativeSizeSpan(14f / 30f), st, b.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new android.text.style.ForegroundColorSpan(TD_DIM), st, b.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.setSpan(new android.text.style.TypefaceSpan("sans-serif"), st, b.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        t.setText(b);
    }

    private EditText tdNumInput(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setTextSize(14);
        e.setTextColor(TD_INK);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.WHITE); g.setCornerRadius(dp(999)); g.setStroke(dp(2), TD_SOFT);
        e.setBackground(g);
        e.setPadding(dp(10), dp(6), dp(10), dp(6)); // px-2.5 py-1.5
        e.setIncludeFontPadding(false);
        if (android.os.Build.VERSION.SDK_INT >= 28) e.setLineHeight(dp(20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT); // w-16
        e.setLayoutParams(lp);
        return e;
    }

    private int tdParseNum(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return 0; }
    }

    private JSONObject tdDiaryOn(JSONArray arr, String date) {
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && date.equals(o.optString("date"))) return o;
        }
        return null;
    }

    private View tdDiaryBadges(JSONArray entries) {
        if (entries.length() == 0) return tdSpacer(1, 1);
        String today = tdToday();
        int streak = 0;
        String cursor = tdDiaryOn(entries, today) != null ? today : tdShift(today, -1);
        while (tdDiaryOn(entries, cursor) != null) { streak++; cursor = tdShift(cursor, -1); }
        LinearLayout r = tdRow();
        if (streak > 0) { r.addView(tdBadge("连续 " + streak + " 天", TD_INK, Color.WHITE)); r.addView(tdSpacer(6, 1)); }
        r.addView(tdBadge("共 " + entries.length() + " 篇", TD_ALT, TD_INK));
        return r;
    }

    private View tdMediaGrid(JSONArray media, boolean editable, String date) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        if (media == null || media.length() == 0) return wrap;
        LinearLayout row = null;
        for (int i = 0; i < media.length(); i++) {
            if (i % 3 == 0) {
                row = tdRow();
                row.setPadding(0, dp(8), 0, 0);
                wrap.addView(row);
            }
            final int idx = i;
            String uri = media.optString(i);
            FrameLayout cell = new FrameLayout(this);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, dp(96), 1);
            clp.rightMargin = dp(8);
            cell.setLayoutParams(clp);
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            GradientDrawable border = new GradientDrawable();
            border.setColor(TD_ALT); border.setCornerRadius(dp(12)); border.setStroke(dp(2), TD_INK);
            iv.setBackground(border);
            iv.setClipToOutline(true);
            iv.setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(12));
                }
            });
            boolean isVideo = tdIsVideo(uri);
            if (uri.startsWith("res:")) {
                try { iv.setImageResource(R.drawable.td_snowman); } catch (Exception ignored) {}
            } else if (!isVideo) {
                try { iv.setImageURI(Uri.parse(uri)); } catch (Exception ignored) {}
            } else {
                iv.setBackgroundColor(TD_INK);
                try {
                    android.media.MediaMetadataRetriever mmr =
                            new android.media.MediaMetadataRetriever();
                    mmr.setDataSource(this, Uri.parse(uri));
                    Bitmap frame = mmr.getFrameAtTime(0);
                    if (frame != null) iv.setImageBitmap(frame);
                    mmr.release();
                } catch (Exception ignored) {}
            }
            iv.setOnClickListener(v -> {
                if (isVideo) tdPlayVideo(uri);
                else {
                    JSONArray imgs = new JSONArray();
                    int imgIdx = 0;
                    for (int j = 0; j < media.length(); j++) {
                        String u = media.optString(j);
                        if (tdIsVideo(u)) continue;
                        if (j == idx) imgIdx = imgs.length();
                        imgs.put(u);
                    }
                    tdLightbox(imgs, imgIdx);
                }
            });
            cell.addView(iv);
            if (isVideo) {
                TextView badge = tv("▶ 视频", 12, Color.WHITE, true);
                badge.setGravity(Gravity.CENTER);
                GradientDrawable bg2 = new GradientDrawable();
                bg2.setColor(Color.argb(160, 0, 0, 0)); bg2.setCornerRadius(dp(999));
                badge.setBackground(bg2);
                badge.setPadding(dp(10), dp(3), dp(10), dp(3));
                FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.CENTER);
                badge.setLayoutParams(blp);
                cell.addView(badge);
            }
            if (editable) {
                TextView del = tv("✕", 12, TD_INK, true);
                GradientDrawable dg = new GradientDrawable();
                dg.setShape(GradientDrawable.OVAL);
                dg.setColor(Color.WHITE); dg.setStroke(dp(2), TD_INK);
                del.setBackground(dg);
                del.setGravity(Gravity.CENTER);
                FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(28), dp(28),
                        Gravity.TOP | Gravity.RIGHT);
                dlp.topMargin = dp(4); dlp.rightMargin = dp(4);
                del.setLayoutParams(dlp);
                del.setOnClickListener(v -> {
                    JSONArray arr = tdDiary();
                    JSONObject entry = tdDiaryOn(arr, date);
                    if (entry != null) {
                        JSONArray m = entry.optJSONArray("media");
                        JSONArray next = new JSONArray();
                        if (m != null) for (int j = 0; j < m.length(); j++)
                            if (j != idx) next.put(m.optString(j));
                        try { entry.put("media", next); } catch (Exception ignored) {}
                        tdSave("td_diary", arr);
                    }
                    showTodo();
                });
                cell.addView(del);
            }
            row.addView(cell);
        }
        return wrap;
    }

    private void tdLightbox(JSONArray media, int startIdx) {
        final int[] idx = {startIdx};
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.argb(235, 0, 0, 0));
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        iv.setPadding(dp(16), dp(16), dp(16), dp(16));
        root.addView(iv);
        TextView counter = tv("", 12, Color.WHITE, false);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        clp.bottomMargin = dp(24);
        counter.setLayoutParams(clp);
        root.addView(counter);
        Runnable show = () -> {
            String cur = media.optString(idx[0]);
            try {
                if (cur.startsWith("res:")) iv.setImageResource(R.drawable.td_snowman);
                else iv.setImageURI(Uri.parse(cur));
            } catch (Exception ignored) {}
            counter.setText(media.length() > 1 ? (idx[0] + 1) + " / " + media.length() : "");
        };
        show.run();
        TextView close = tdCircleBtn("✕");
        FrameLayout.LayoutParams xlp = new FrameLayout.LayoutParams(dp(40), dp(40),
                Gravity.TOP | Gravity.RIGHT);
        xlp.topMargin = dp(16); xlp.rightMargin = dp(16);
        close.setLayoutParams(xlp);
        close.setOnClickListener(v -> showTodo());
        root.addView(close);
        if (media.length() > 1) {
            TextView prev = tdCircleBtn("‹");
            FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(40), dp(40),
                    Gravity.CENTER_VERTICAL | Gravity.LEFT);
            plp.leftMargin = dp(12);
            prev.setLayoutParams(plp);
            prev.setOnClickListener(v -> {
                idx[0] = (idx[0] - 1 + media.length()) % media.length(); show.run();
            });
            root.addView(prev);
            TextView next = tdCircleBtn("›");
            FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(dp(40), dp(40),
                    Gravity.CENTER_VERTICAL | Gravity.RIGHT);
            nlp.rightMargin = dp(12);
            next.setLayoutParams(nlp);
            next.setOnClickListener(v -> {
                idx[0] = (idx[0] + 1) % media.length(); show.run();
            });
            root.addView(next);
        }
        root.setOnClickListener(v -> showTodo());
        setRoot(root);
    }

    private TextView tdCircleBtn(String label) {
        TextView t = tv(label, 18, Color.WHITE, false);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(Color.argb(153, 0, 0, 0));
        g.setStroke(dp(2), Color.WHITE);
        t.setBackground(g);
        return t;
    }

    private String tdDiarySavedMsg = "";

    private String tdCleanTitle(String out) {
        if (out == null) return "";
        String t = out.trim().split("\n")[0].trim();
        t = t.replaceAll("^[「『《\"']+|[」』》\"']+$", "").trim();
        t = t.replaceAll("[。！!？?]+$", "").trim();
        if (t.length() > 15) t = t.substring(0, 15);
        return t;
    }

    private String tdLocalTitle(String source) {
        if (source == null || source.trim().isEmpty()) return "今天的小日记";
        String t = source.trim().split("[。！？!?\n]")[0].trim();
        t = t.replaceAll("^[，,、：:；;\\s]+", "");
        if (t.length() > 15) t = t.substring(0, 15);
        return t.isEmpty() ? "今天的小日记" : t;
    }

    private void tdWriteDiary(LinearLayout box) {
        String today = tdToday();
        if (tdDiaryDate == null) tdDiaryDate = today;
        JSONArray entries = tdDiary();
        JSONObject entry = tdDiaryOn(entries, tdDiaryDate);
        box.addView(tdWashi(false));
        LinearLayout card = tdCardStar(20, 5, 46, -54, 8, 12, 77); // 星 top-2 right-2 op-30
        ((LinearLayout.LayoutParams) card.getLayoutParams()).bottomMargin = 0;
        LinearLayout head = tdRow();
        head.addView(tdImg(R.drawable.td_cat_icon_3, 41, 34)); // CatFace size34
        head.addView(tdSpacer(8, 1));
        head.addView(tdLine(tdTv("写日记", 20, TD_INK, true), 28));
        head.addView(tdSpacer(8, 1));
        head.addView(tdText("写给今天的自己", 12, TD_DIM, false, 16));
        View sp = new View(this);
        sp.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
        head.addView(sp);
        head.addView(tdDiaryBadges(entries));
        card.addView(head);
        LinearLayout dateRow = tdRow();
        dateRow.setPadding(0, dp(12), 0, 0); // mt-3
        dateRow.addView(tdText("日期", 12, TD_DIM, false, 16));
        dateRow.addView(tdSpacer(6, 1)); // gap-1.5
        TextView dateBtn = tdChip(tdDiaryDate, false, null);
        dateBtn.setTextColor(TD_INK);
        ((LinearLayout.LayoutParams) dateBtn.getLayoutParams()).bottomMargin = 0;
        ((LinearLayout.LayoutParams) dateBtn.getLayoutParams()).rightMargin = dp(8);
        dateBtn.setOnClickListener(v -> tdPickDate(tdDiaryDate, d -> {
            if (d.compareTo(today) <= 0) { tdDiaryDate = d; tdDiarySavedMsg = ""; showTodo(); }
        }));
        dateRow.addView(dateBtn);
        dateRow.addView(tdText(tdDiaryDate.equals(today) ? "今天" : tdFormatCn(tdDiaryDate), 12, TD_INK, false, 16));
        if (!tdDiaryDate.equals(today)) {
            TextView back = tdText("回到今天", 12, TD_DIM, false, 16);
            back.setPaintFlags(back.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
            back.setPadding(dp(8), 0, dp(8), 0);
            back.setOnClickListener(v -> { tdDiaryDate = today; tdDiarySavedMsg = ""; showTodo(); });
            dateRow.addView(back);
        }
        card.addView(dateRow);
        final String[] moodVal = {entry != null ? entry.optString("mood") : tdDiaryMood};
        TdFlow moodRow = new TdFlow(6); // flex-wrap gap-1.5
        moodRow.setPadding(0, dp(12), 0, 0); // mt-3
        moodRow.addView(tdText("心情", 12, TD_DIM, false, 16));
        for (String m : TD_MOODS) {
            TextView chip = tdChip(m, m.equals(moodVal[0]), null);
            chip.setPadding(dp(12), dp(4), dp(12), dp(4)); // px-3 py-1
            chip.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            chip.setOnClickListener(v -> {
                moodVal[0] = m.equals(moodVal[0]) ? "" : m;
                tdDiaryMood = moodVal[0];
                showTodo();
            });
            moodRow.addView(chip);
        }
        card.addView(moodRow);
        EditText titleIn = tdInput("标题，比如：堆雪人（留空保存时小猫帮你想）",
                entry != null ? tdDiaryTitle(entry) : "", false);
        titleIn.setTextSize(17);
        TextView titleLabel = tdText("标题", 12, TD_DIM, false, 16);
        titleLabel.setPadding(0, dp(12), 0, dp(4));
        card.addView(titleLabel);
        ((LinearLayout.LayoutParams) titleIn.getLayoutParams()).bottomMargin = 0;
        card.addView(titleIn);
        TextView contentLabel = tdText("内容", 12, TD_DIM, false, 16);
        contentLabel.setPadding(0, dp(12), 0, dp(4));
        card.addView(contentLabel);
        EditText content = tdInput("今天发生了什么？开心的小事、累的瞬间、随口一提的想法，都可以写下来，小猫陪你记着…",
                entry != null ? entry.optString("content") : "", true);
        content.setPadding(dp(14), dp(12), dp(14), dp(12)); // px-3.5 py-3
        if (android.os.Build.VERSION.SDK_INT >= 28) content.setLineHeight(dp(24)); // leading-6
        ((LinearLayout.LayoutParams) content.getLayoutParams()).bottomMargin = 0;
        card.addView(content);
        LinearLayout mediaHead = tdRow();
        mediaHead.setPadding(0, dp(12), 0, 0); // mt-3
        mediaHead.addView(tdText("照片和视频", 12, TD_DIM, false, 16));
        mediaHead.addView(tdSpacer(8, 1));
        mediaHead.addView(tdWhiteBtn("＋ 加照片/视频", v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true); // 微信式相册多选（最多9张）
            intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try { startActivityForResult(intent, 1011); } catch (Exception ignored) {}
        }));
        mediaHead.addView(tdSpacer(8, 1));
        mediaHead.addView(tdText("图片 9MB 内 · 视频 24MB 内 · 可多选", 11, TD_DIM, false, 15));
        card.addView(mediaHead);
        JSONArray media = entry != null ? entry.optJSONArray("media") : null;
        card.addView(tdMediaGrid(media, true, tdDiaryDate));
        EditText schedule = tdInput("今天的行程（可不填）比如：下午绘本课，晚上背单词",
                entry != null ? entry.optString("schedule") : "", false);
        tdSoftInput(schedule);
        TextView schedLabel = tdText("今天的行程（可不填）", 12, TD_DIM, false, 16);
        schedLabel.setPadding(0, dp(10), 0, dp(4)); // mt-2.5 gap-1
        card.addView(schedLabel);
        ((LinearLayout.LayoutParams) schedule.getLayoutParams()).bottomMargin = 0;
        card.addView(schedule);
        EditText ielts = tdInput("雅思小记（可不填）比如：听了一篇 BBC，identify 记住了",
                entry != null ? entry.optString("ielts_note") : "", false);
        tdSoftInput(ielts);
        TextView ieltsLabel = tdText("雅思小记（可不填）", 12, TD_DIM, false, 16);
        ieltsLabel.setPadding(0, dp(8), 0, dp(4));
        card.addView(ieltsLabel);
        ((LinearLayout.LayoutParams) ielts.getLayoutParams()).bottomMargin = 0;
        card.addView(ielts);
        TextView err = tdText("", 12, TD_INK, true, 16);
        LinearLayout btns = tdRow();
        btns.setPadding(0, dp(12), 0, 0); // mt-3
        btns.addView(tdBlackBtn("🐾 保存日记", v -> {
            String ttl = titleIn.getText().toString().trim();
            String c = content.getText().toString().trim();
            String s = schedule.getText().toString().trim();
            String i2 = ielts.getText().toString().trim();
            JSONArray cur = tdDiary();
            JSONObject curEntry = tdDiaryOn(cur, tdDiaryDate);
            JSONArray curMedia = curEntry != null ? curEntry.optJSONArray("media") : null;
            if (ttl.isEmpty() && c.isEmpty() && s.isEmpty() && i2.isEmpty() && moodVal[0].isEmpty()
                    && (curMedia == null || curMedia.length() == 0)) {
                err.setText("写点什么再保存吧，哪怕一句话");
                return;
            }
            java.util.function.Consumer<String> doSave = finalTitle -> {
                JSONObject o = curEntry != null ? curEntry : new JSONObject();
                try {
                    o.put("date", tdDiaryDate);
                    o.put("title", finalTitle);
                    o.put("content", c);
                    o.put("schedule", s); o.put("ielts_note", i2); o.put("mood", moodVal[0]);
                    if (o.optJSONArray("media") == null) o.put("media", new JSONArray());
                } catch (Exception ignored) {}
                if (curEntry == null) cur.put(o);
                tdSave("td_diary", cur);
                showTodo();
            };
            if (!ttl.isEmpty()) {
                tdDiarySavedMsg = "保存好啦，小猫替你收好了";
                doSave.accept(ttl);
                return;
            }
            // 没填标题：优先用已接入模型总结一句，失败本地兜底；生成后填回标题栏可改
            err.setText("小猫正在帮你想标题…");
            toast("小猫正在帮你想标题…");
            String source = !c.isEmpty() ? c : (!s.isEmpty() ? s : i2);
            new Thread(() -> {
                String gen = "";
                try {
                    Contact def = contacts.isEmpty() ? null : contacts.get(0);
                    if (def != null && hasApi(def) && !source.isEmpty()) {
                        JSONArray h = new JSONArray();
                        h.put(new JSONObject().put("role", "user").put("content", source));
                        String out = chatAny(def,
                                "把这篇日记总结成一句不超过15个字的标题，像日记标题一样自然具体。只输出标题本身，不要引号、书名号、句号或任何解释。",
                                h);
                        gen = tdCleanTitle(out);
                    }
                } catch (Exception ignored) {}
                if (gen.isEmpty()) gen = tdLocalTitle(source);
                final String finalGen = gen;
                runOnUiThread(() -> {
                    titleIn.setText(finalGen);
                    tdDiarySavedMsg = "标题是小猫帮你想的，不喜欢可以改";
                    doSave.accept(finalGen);
                });
            }).start();
        }));
        btns.addView(tdSpacer(8, 1)); // gap-2
        btns.addView(tdText(content.getText().length() + " 字", 12, TD_DIM, false, 16));
        if (!tdDiarySavedMsg.isEmpty()) {
            btns.addView(tdSpacer(10, 1));
            btns.addView(tdImg(R.drawable.td_heart_solid, 14, 14));
            btns.addView(tdSpacer(4, 1));
            btns.addView(tdText(tdDiarySavedMsg, 12, TD_INK, false, 16));
            TextView go = tdText("去看我的日记", 12, TD_INK, false, 16);
            go.setPaintFlags(go.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
            go.setPadding(dp(8), 0, dp(8), 0);
            go.setOnClickListener(v -> { tdView = "my-diary"; showTodo(); });
            btns.addView(go);
        }
        card.addView(btns);
        card.addView(err);
        box.addView(card);
    }

    private String tdConfirmDiaryDel = null;

    private void tdMyDiary(LinearLayout box) {
        String today = tdToday();
        JSONArray entries = tdDiary();
        java.util.List<JSONObject> list = new ArrayList<>();
        for (int i = 0; i < entries.length(); i++) {
            JSONObject o = entries.optJSONObject(i);
            if (o != null) list.add(o);
        }
        list.sort((a, b) -> b.optString("date").compareTo(a.optString("date")));
        box.addView(tdWashi(true));
        LinearLayout card = tdCard(20, 5);
        ((LinearLayout.LayoutParams) card.getLayoutParams()).bottomMargin = 0;
        LinearLayout head = tdRow();
        head.addView(tdImg(R.drawable.td_cat_icon_3, 41, 34));
        head.addView(tdSpacer(8, 1));
        head.addView(tdLine(tdTv("我的日记", 20, TD_INK, true), 28));
        head.addView(tdSpacer(8, 1));
        head.addView(tdText("一天一天，小猫都记着", 12, TD_DIM, false, 16));
        View sp = new View(this);
        sp.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
        head.addView(sp);
        head.addView(tdDiaryBadges(entries));
        card.addView(head);
        if (list.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(0, dp(16), 0, 0); // mt-4
            empty.addView(tdImg(R.drawable.td_cat_icon_2, 144, 120));
            TextView em1 = tdText("还没有日记，写下第一篇吧", 14, TD_INK, false, 20);
            em1.setPadding(0, dp(8), 0, 0);
            empty.addView(em1);
            TextView em2 = tdText("不用写很长，一句话也是今天的记录", 12, TD_DIM, false, 16);
            em2.setPadding(0, dp(4), 0, 0);
            empty.addView(em2);
            TextView write = tdBlackBtn("✎ 写第一篇", v -> {
                tdDiaryDate = today; tdView = "write-diary"; showTodo();
            });
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wlp.topMargin = dp(12);
            write.setLayoutParams(wlp);
            empty.addView(write);
            card.addView(empty);
        } else {
            boolean firstItem = true;
            for (JSONObject entry : list) {
                String date = entry.optString("date");
                LinearLayout item = tdCard(16, 3);
                item.setPadding(dp(12), dp(12), dp(12) + dp(3), dp(12) + dp(3));
                LinearLayout.LayoutParams itemLp =
                        (LinearLayout.LayoutParams) item.getLayoutParams();
                itemLp.topMargin = dp(firstItem ? 16 : 0); // ul mt-4
                itemLp.bottomMargin = dp(10); // gap-2.5
                firstItem = false;
                LinearLayout r = tdRow();
                r.addView(tdLine(tdTv(tdFormatCn(date), 15, TD_INK, true), 22));
                r.addView(tdSpacer(6, 1)); // gap-1.5
                int diff = tdDiff(date, today);
                String rel = diff == 0 ? "今天" : diff == 1 ? "昨天" : diff == 2 ? "前天" : diff + " 天前";
                r.addView(tdPill(rel, date.equals(today) ? TD_INK : TD_ALT,
                        date.equals(today) ? Color.WHITE : TD_DIM));
                if (!entry.optString("mood").isEmpty()) {
                    LinearLayout mood = tdRow();
                    mood.addView(tdImg(R.drawable.td_paw_solid, 10, 10));
                    mood.addView(tdSpacer(3, 1));
                    mood.addView(tdText(entry.optString("mood"), 11, TD_INK, false, 15));
                    GradientDrawable mg = new GradientDrawable();
                    mg.setColor(TD_ALT); mg.setCornerRadius(dp(999));
                    mood.setBackground(mg);
                    mood.setPadding(dp(8), dp(2), dp(8), dp(2));
                    r.addView(mood);
                }
                View sp2 = new View(this);
                sp2.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
                r.addView(sp2);
                TextView edit = tdText("✎", 14, TD_DIM, false, 28);
                edit.setGravity(Gravity.CENTER);
                edit.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(28)));
                edit.setOnClickListener(v -> {
                    tdDiaryDate = date; tdDiarySavedMsg = ""; tdView = "write-diary"; showTodo();
                });
                r.addView(edit);
                if (date.equals(tdConfirmDiaryDel)) {
                    TextView del = tdText("删除", 12, TD_INK, true, 28);
                    del.setGravity(Gravity.CENTER);
                    del.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(28)));
                    del.setOnClickListener(v -> {
                        JSONArray arr = tdDiary();
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.optJSONObject(i);
                            if (o != null && date.equals(o.optString("date"))) {
                                try { o.put("deleted", true); } catch (Exception ignored) {}
                            }
                        }
                        tdSave("td_diary", arr);
                        tdConfirmDiaryDel = null;
                        showTodo();
                    });
                    r.addView(del);
                    TextView cancel = tdText("算了", 12, TD_DIM, false, 28);
                    cancel.setGravity(Gravity.CENTER);
                    cancel.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(28)));
                    cancel.setOnClickListener(v -> { tdConfirmDiaryDel = null; showTodo(); });
                    r.addView(cancel);
                } else {
                    TextView del = tdText("✕", 14, TD_DIM, false, 28);
                    del.setGravity(Gravity.CENTER);
                    del.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(28)));
                    del.setOnClickListener(v -> { tdConfirmDiaryDel = date; showTodo(); });
                    r.addView(del);
                }
                item.addView(r);
                LinearLayout titleRow = tdRow();
                titleRow.setPadding(0, dp(6), 0, 0); // mt-1.5
                TextView titleTv = tdTv(tdDiaryTitle(entry), 17, TD_INK, true);
                titleTv.setSingleLine(true);
                titleTv.setEllipsize(android.text.TextUtils.TruncateAt.END);
                titleTv.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                titleRow.addView(titleTv);
                JSONArray mediaArr = entry.optJSONArray("media");
                if (mediaArr != null && mediaArr.length() > 0) {
                    int vids = 0;
                    for (int j = 0; j < mediaArr.length(); j++)
                        if (tdIsVideo(mediaArr.optString(j))) vids++;
                    String mLabel = vids > 0 && vids == mediaArr.length() ? "▶ " + vids
                            : vids > 0 ? "图/视频 " + mediaArr.length()
                            : "图 " + mediaArr.length();
                    titleRow.addView(tdPill(mLabel, TD_ALT, TD_DIM));
                }
                titleRow.addView(tdText("›", 18, TD_DIM, false, 24));
                item.addView(titleRow);
                item.setOnClickListener(v -> {
                    tdDiaryDate = date; tdView = "diary-detail"; showTodo();
                });
                card.addView(item);
            }
        }
        box.addView(card);
    }

    private void tdDiaryDetail(LinearLayout box) {
        JSONArray entries = tdDiary();
        JSONObject entry = tdDiaryDate == null ? null : tdDiaryOn(entries, tdDiaryDate);
        box.addView(tdWashi(true));
        LinearLayout card = tdCard(20, 5);
        LinearLayout head = tdRow();
        TextView back = tdChip("‹ 我的日记", false, v -> { tdView = "my-diary"; showTodo(); });
        head.addView(back);
        View sp = new View(this);
        sp.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
        head.addView(sp);
        if (entry != null) {
            head.addView(tdChip("✎ 编辑", false, v -> {
                tdDiarySavedMsg = ""; tdView = "write-diary"; showTodo();
            }));
        }
        card.addView(head);
        if (entry == null) {
            card.addView(tv("这篇日记不见啦", 14, TD_INK, true));
            box.addView(card);
            return;
        }
        TextView title = tdTv(tdDiaryTitle(entry), 22, TD_INK, true);
        title.setPadding(0, dp(10), 0, 0);
        card.addView(title);
        LinearLayout meta = tdRow();
        meta.setPadding(0, dp(8), 0, 0);
        meta.addView(tdPill(tdFormatCn(entry.optString("date")), TD_ALT, TD_DIM));
        if (!entry.optString("mood").isEmpty())
            meta.addView(tdPill(entry.optString("mood"), TD_INK, Color.WHITE));
        card.addView(meta);
        if (!entry.optString("content").isEmpty()) {
            TextView c = tv(entry.optString("content"), 15, TD_INK, false);
            c.setPadding(0, dp(12), 0, 0);
            c.setLineSpacing(dp(5), 1f);
            card.addView(c);
        }
        card.addView(tdMediaGrid(entry.optJSONArray("media"), false, entry.optString("date")));
        if (!entry.optString("schedule").isEmpty()) {
            TextView t = tv("行程：" + entry.optString("schedule"), 13, TD_DIM, false);
            t.setPadding(0, dp(10), 0, 0);
            card.addView(t);
        }
        if (!entry.optString("ielts_note").isEmpty()) {
            TextView t = tv("雅思：" + entry.optString("ielts_note"), 13, TD_DIM, false);
            t.setPadding(0, dp(4), 0, 0);
            card.addView(t);
        }
        box.addView(card);
    }

    private void tdAddTaskPage(LinearLayout box) {
        String today = tdToday();
        if (tdAddDate == null) tdAddDate = today;
        box.addView(tdWashi(true));
        LinearLayout card = tdCard(20, 5);
        ((LinearLayout.LayoutParams) card.getLayoutParams()).bottomMargin = 0;
        LinearLayout head = tdRow();
        head.addView(tdImg(R.drawable.td_cat_icon_0, 41, 34)); // CatFace size34
        head.addView(tdSpacer(8, 1));
        head.addView(tdLine(tdTv("加一件待办", 20, TD_INK, true), 28));
        head.addView(tdSpacer(8, 1));
        head.addView(tdText("写下来就不怕忘", 12, TD_DIM, false, 16));
        card.addView(head);
        String[][] presets = {
            {"不背单词：复习 + 新词", "雅思"},
            {"BBC 6 Minute English 精听 1 篇", "雅思"},
            {"检查作业提交文件", "作业"},
        };
        TdFlow presetRow = new TdFlow(6); // flex-wrap gap-1.5
        presetRow.setPadding(0, dp(12), 0, 0); // mt-3
        for (String[] p : presets) {
            TextView chip = tdText("+ " + p[0], 12, TD_DIM, false, 16);
            GradientDrawable g = new GradientDrawable();
            g.setColor(Color.TRANSPARENT); g.setCornerRadius(dp(999));
            g.setStroke(dp(1), TD_DIM, dp(4), dp(3));
            chip.setBackground(g);
            chip.setPadding(dp(10), dp(4), dp(10), dp(4)); // px-2.5 py-1
            chip.setOnClickListener(v -> { tdAddTitle = p[0]; tdAddCat = p[1]; showTodo(); });
            presetRow.addView(chip);
        }
        card.addView(presetRow);
        EditText titleIn = tdInput("要做什么？比如：交丝路短片", tdAddTitle, false);
        LinearLayout titleRow = tdRow();
        titleRow.setPadding(0, dp(12), 0, 0); // form mt-3
        titleIn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        titleRow.addView(titleIn);
        titleRow.addView(tdSpacer(8, 1));
        final String[] timeVal = {""};
        final boolean[] starVal = {false};
        EditText noteIn = tdInput("备注（可不填），比如：视频 + 描述 PDF", "", false);
        TextView err = tdText("", 12, TD_INK, true, 16);
        err.setPadding(0, dp(4), 0, 0);
        titleRow.addView(tdBlackBtn("🐾 添加", v -> {
            String title = titleIn.getText().toString().trim();
            if (title.isEmpty()) { err.setText("先写下要做的事哦"); return; }
            JSONArray arr = tdTasks();
            long maxId = tdRawMaxTaskId(); // 含墓碑，免得新任务和已删的撞 int id
            arr.put(tdTask(maxId + 1, tdAddDate, title,
                    noteIn.getText().toString().trim(), tdAddCat, starVal[0], timeVal[0], false));
            tdSave("td_tasks", arr);
            tdAddTitle = ""; tdShowMore = false;
            tdFilter = "all"; tdCat = "全部类别"; tdSelDate = null; tdSearch = "";
            tdView = "home";
            tdNotice = "加好啦，已经在清单里啦";
            showTodo();
        }));
        card.addView(titleRow);
        LinearLayout dcRow = tdRow();
        dcRow.setPadding(0, dp(10), 0, 0); // gap-2.5
        dcRow.addView(tdText("日期", 12, TD_DIM, false, 16));
        dcRow.addView(tdSpacer(6, 1));
        TextView dateBtn = tdChip(tdAddDate, false, null);
        dateBtn.setTextColor(TD_INK);
        ((LinearLayout.LayoutParams) dateBtn.getLayoutParams()).bottomMargin = 0;
        dateBtn.setOnClickListener(v -> tdPickDate(tdAddDate, d -> {
            tdAddDate = d; dateBtn.setText(d);
        }));
        dcRow.addView(dateBtn);
        dcRow.addView(tdText("类别", 12, TD_DIM, false, 16));
        dcRow.addView(tdSpacer(6, 1));
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        LinearLayout catInner = tdRow();
        for (String c : TD_CATS)
            catInner.addView(tdChip(c, c.equals(tdAddCat), v -> {
                tdAddTitle = titleIn.getText().toString();
                tdAddCat = c;
                showTodo();
            }));
        hsv.addView(catInner);
        dcRow.addView(hsv);
        card.addView(dcRow);
        TextView more = tdText(tdShowMore ? "收起备注 / 时间 / 重要" : "备注 / 时间 / 标重要", 12, TD_DIM, false, 16);
        more.setPaintFlags(more.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        more.setPadding(0, dp(10), 0, 0); // gap-2.5
        more.setOnClickListener(v -> {
            tdAddTitle = titleIn.getText().toString();
            tdShowMore = !tdShowMore;
            showTodo();
        });
        card.addView(more);
        if (tdShowMore) {
            LinearLayout r = tdRow();
            TextView timeBtn = tdChip("截止时间（可不填）", false, null);
            timeBtn.setOnClickListener(v -> tdPickTime(timeVal[0], tm -> {
                timeVal[0] = tm; timeBtn.setText(tm);
            }));
            r.addView(timeBtn);
            CheckBox starBox = new CheckBox(this);
            starBox.setText("★ 重要");
            starBox.setTextColor(TD_INK);
            starBox.setOnCheckedChangeListener((b, checked) -> starVal[0] = checked);
            r.addView(starBox);
            card.addView(r);
            card.addView(noteIn);
        }
        card.addView(err);
        box.addView(card);
    }

    private View tdNavCell(int iconRes, String label, boolean active, View.OnClickListener click) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setPadding(0, dp(4), 0, dp(4)); // py-1
        cell.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        FrameLayout iconWrap = new FrameLayout(this);
        iconWrap.setClipChildren(false);
        iconWrap.setClipToPadding(false);
        iconWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(40))); // h-10 w-auto
        ImageView icon = tdImg(iconRes, 48, 40);
        icon.setLayoutParams(new FrameLayout.LayoutParams(dp(48), dp(40), Gravity.CENTER));
        iconWrap.addView(icon);
        if (active) {
            View dot = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(Color.rgb(138, 138, 138));
            g.setStroke(dp(2), Color.WHITE);
            dot.setBackground(g);
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(dp(10), dp(10),
                    Gravity.TOP | Gravity.RIGHT);
            dlp.topMargin = -dp(2); dlp.rightMargin = -dp(6); // -top-0.5 -right-1.5
            dot.setLayoutParams(dlp);
            iconWrap.addView(dot);
        }
        cell.addView(iconWrap);
        TextView navLabel = tdText(label, 11, active ? TD_INK : TD_DIM, active, 16);
        navLabel.setPadding(0, dp(2), 0, 0); // gap-0.5
        navLabel.setGravity(Gravity.CENTER);
        navLabel.setSingleLine(true);
        navLabel.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        cell.addView(navLabel);
        cell.setOnClickListener(click);
        return cell;
    }

    private void showTodo() {
        boolean tdEntering = !"todo".equals(screen);
        screen = "todo";
        // 同空间版：默认开，进待办页自动放（安卓无自动播放限制）；她关过才不放
        if (tdEntering && tdMusicEnabled() && !tdMusicOn) tdMusicStart();
        FrameLayout root = new FrameLayout(this);
        root.setBackground(tdDotBg());
        root.setClipChildren(false);
        root.setClipToPadding(false);
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        momentsScrollView = scroll;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(20), dp(16), dp(144)); // px-4 pt-5 pb-36
        tdEnsureDailyVocabTask();
        JSONArray tasks = tdTasks();
        switch (tdView) {
            case "vocab": tdVocabPage(box); break;
            case "write-diary": tdWriteDiary(box); break;
            case "my-diary": tdMyDiary(box); break;
            case "diary-detail": tdDiaryDetail(box); break;
            case "add-task": tdAddTaskPage(box); break;
            default: tdHome(box, tasks); break;
        }
        scroll.addView(box);
        root.addView(scroll);
        // 加号菜单
        if (tdPlusOpen) {
            View dim = new View(this);
            dim.setBackgroundColor(Color.argb(64, 0, 0, 0));
            dim.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            dim.setOnClickListener(v -> { tdPlusOpen = false; showTodo(); });
            root.addView(dim);
            LinearLayout menu = tdCard(20, 5);
            menu.setOrientation(LinearLayout.HORIZONTAL);
            menu.setPadding(dp(12), dp(12), dp(12) + dp(5), dp(12) + dp(5));
            FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            mlp.bottomMargin = dp(96); // pb-24
            menu.setLayoutParams(mlp);
            String[][] items = {{"写日记", "write-diary"}, {"加待办", "add-task"}};
            int[] icons = {R.drawable.td_cat_icon_3, R.drawable.td_cat_icon_0};
            for (int i = 0; i < items.length; i++) {
                final String target = items[i][1];
                LinearLayout item = new LinearLayout(this);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setGravity(Gravity.CENTER_HORIZONTAL);
                GradientDrawable g = new GradientDrawable();
                g.setColor(Color.WHITE); g.setCornerRadius(dp(16)); g.setStroke(dp(2), TD_INK);
                item.setBackground(g);
                item.setPadding(dp(12), dp(12), dp(12), dp(12)); // px-3 py-3
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(112),
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                ilp.rightMargin = i == 0 ? dp(12) : 0;
                item.setLayoutParams(ilp);
                item.addView(tdImg(icons[i], 43, 36)); // CatFace size36 高
                TextView label = tdText(items[i][0], 14, TD_INK, false, 20);
                label.setPadding(0, dp(6), 0, 0); // gap-1.5
                item.addView(label);
                item.setOnClickListener(v -> {
                    tdPlusOpen = false;
                    if (target.equals("write-diary")) tdDiaryDate = tdToday();
                    tdView = target;
                    showTodo();
                });
                menu.addView(item);
            }
            root.addView(menu);
        }
        // 底部五格猫头导航
        LinearLayout nav = new LinearLayout(this) {
            @Override protected void dispatchDraw(Canvas c) {
                try {
                    android.graphics.Bitmap bmp = android.graphics.BitmapFactory
                            .decodeResource(getResources(), R.drawable.td_halftone_star);
                    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                    paint.setAlpha(89); // opacity-35
                    int w = getWidth(), h = getHeight();
                    c.save();
                    c.clipRect(0, 0, w, h);
                    // size130 left-[8%] -bottom-14
                    float x1 = w * 0.08f, y1 = h + dp(56) - dp(130);
                    c.drawBitmap(bmp, null, new android.graphics.RectF(
                            x1, y1, x1 + dp(130), y1 + dp(130)), paint);
                    // size110 -right-6 -bottom-12 rotate-12
                    float x2 = w + dp(24) - dp(110), y2 = h + dp(48) - dp(110);
                    c.rotate(12, x2 + dp(55), y2 + dp(55));
                    c.drawBitmap(bmp, null, new android.graphics.RectF(
                            x2, y2, x2 + dp(110), y2 + dp(110)), paint);
                    c.restore();
                } catch (Exception ignored) {}
                super.dispatchDraw(c);
            }
        };
        nav.setOrientation(LinearLayout.VERTICAL);
        // nav 不能裁切子视图，不然中间上移的圆形加号会被底栏上沿截断（同空间）
        nav.setClipChildren(false);
        nav.setClipToPadding(false);
        nav.setBackgroundColor(Color.argb(242, 255, 255, 255)); // surface/95
        FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        nav.setLayoutParams(nlp);
        View navLine = new View(this);
        navLine.setBackgroundColor(TD_INK);
        navLine.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));
        nav.addView(navLine);
        LinearLayout navRow = tdRow();
        navRow.setClipChildren(false);
        navRow.setClipToPadding(false);
        navRow.setGravity(Gravity.BOTTOM);
        navRow.setPadding(dp(8), dp(6), dp(8), 0); // px-2 pt-1.5（底部 safe 区由系统栏外边距承担）
        boolean homeActive = tdView.equals("home") && !tdFilter.equals("done");
        boolean doneActive = tdView.equals("home") && tdFilter.equals("done");
        navRow.addView(tdNavCell(R.drawable.td_cat_icon_0, "首页", homeActive, v -> {
            tdPlusOpen = false; tdView = "home"; tdFilter = "all"; showTodo();
        }));
        navRow.addView(tdNavCell(R.drawable.td_cat_icon_1, "背单词", tdView.equals("vocab"), v -> {
            tdPlusOpen = false; tdView = "vocab"; showTodo();
        }));
        // 中间 CD 加号
        LinearLayout plus = new LinearLayout(this);
        plus.setOrientation(LinearLayout.VERTICAL);
        plus.setGravity(Gravity.CENTER_HORIZONTAL);
        plus.setClipChildren(false);
        plus.setClipToPadding(false);
        plus.setPadding(0, dp(4), 0, dp(4)); // py-1（同空间）
        plus.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (tdView.equals("write-diary") || tdView.equals("add-task") || tdPlusOpen) {
            GradientDrawable pg = new GradientDrawable();
            pg.setColor(TD_ALT); pg.setCornerRadius(dp(16));
            plus.setBackground(pg);
        }
        FrameLayout cdWrap = new FrameLayout(this);
        cdWrap.setClipChildren(false);
        cdWrap.setClipToPadding(false);
        LinearLayout.LayoutParams cdWrapLp = new LinearLayout.LayoutParams(dp(58), dp(58));
        cdWrapLp.topMargin = -dp(14); // -mt-3.5，唱片探出导航顶边（同空间）
        cdWrap.setLayoutParams(cdWrapLp);
        ImageView cd = tdImg(R.drawable.td_cd, 58, 58);
        cd.setLayoutParams(new FrameLayout.LayoutParams(dp(58), dp(58), Gravity.CENTER));
        cdWrap.addView(cd);
        View plusMark = new View(this) {
            @Override protected void onDraw(Canvas c) {
                Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                paint.setColor(Color.WHITE);
                c.drawCircle(getWidth() / 2f, getHeight() / 2f, dp(16), paint);
                paint.setColor(TD_INK);
                // 空间 SVG path M9 3h6v6h6v6h-6v6h-6v-6H3v-6h6Z（24 网格，18 显示）
                float u = dp(18) / 24f, ox = getWidth() / 2f - dp(9), oy = getHeight() / 2f - dp(9);
                android.graphics.Path path = new android.graphics.Path();
                float[][] pts = {{9,3},{15,3},{15,9},{21,9},{21,15},{15,15},
                        {15,21},{9,21},{9,15},{3,15},{3,9},{9,9}};
                for (int i = 0; i < pts.length; i++) {
                    float x = ox + pts[i][0] * u, y = oy + pts[i][1] * u;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                c.drawPath(path, paint);
            }
        };
        plusMark.setLayoutParams(new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));
        cdWrap.addView(plusMark);
        plus.addView(cdWrap);
        TextView plusLabel = tdText("添加", 11, TD_INK, true, 16);
        plusLabel.setPadding(0, dp(2), 0, 0); // gap-0.5
        plusLabel.setGravity(Gravity.CENTER);
        plusLabel.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        plus.addView(plusLabel);
        plus.setOnClickListener(v -> { tdPlusOpen = !tdPlusOpen; showTodo(); });
        navRow.addView(plus);
        navRow.addView(tdNavCell(R.drawable.td_cat_icon_2, "已完成", doneActive, v -> {
            tdPlusOpen = false; tdView = "home"; tdFilter = "done"; showTodo();
        }));
        navRow.addView(tdNavCell(R.drawable.td_cat_icon_3, "我的日记",
                tdView.equals("my-diary") || tdView.equals("diary-detail"), v -> {
            tdPlusOpen = false; tdView = "my-diary"; showTodo();
        }));
        nav.addView(navRow);
        root.addView(nav);
        setRoot(root);
        if (tdEntering) {
            // 进待办页拉取合并；失败静默（下次进入补），没填令牌完全不联网。
            // 正在编辑/写日记时不刷新界面，免得冲掉没保存的输入。
            SyncClient.syncOnEnter(this, prefs, (ok, msg, changed) -> {
                if (!ok || !"todo".equals(screen)) return;
                boolean safeToRefresh = tdEditId < 0
                        && !"write-diary".equals(tdView) && !"add-task".equals(tdView);
                if (msg.contains("没同步上")) tdNotice = msg;
                if ((changed || msg.contains("没同步上")) && safeToRefresh) showTodo();
            });
        }
    }

    private void showThemePicker() {
        // 只留怡宝勾选的默认/半调星星/灰底爱心 + 液态玻璃五变体（v7.30 加黑白）
        final int[] ids = {0, 1, 4, 7, 8, 9, 10, 11};
        String[] names = {"默认主题", "半调星星", "灰底爱心",
                "灰蓝水纹", "冰雪液态玻璃", "雾紫液态玻璃", "薄荷液态玻璃", "黑白液态玻璃"};
        int checked = 0;
        for (int i = 0; i < ids.length; i++) if (ids[i] == themeId()) checked = i;
        new AlertDialog.Builder(this)
                .setTitle("选择主题")
                .setSingleChoiceItems(names, checked, (d, which) -> {
                    prefs.edit().putInt("theme_id", ids[which])
                            .putBoolean("theme_star", ids[which] == 1).apply();
                    applyThemeColors();
                    d.dismiss();
                    toast("换上" + names[which] + "啦");
                    showTab("me");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private LinearLayout menuRow(String title, String sub, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (glassTheme()) { row.setBackground(glassInset(16, 200, 14, 3)); row.setElevation(dp(2)); }
        else row.setBackgroundColor(cardColor());
        row.setPadding(dp(glassTheme() ? 28 : 16), dp(13), dp(glassTheme() ? 28 : 16), dp(13));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(8);
        row.setLayoutParams(rp);
        TextView t = tv(title, 16, TEXT, false);
        t.setSingleLine(true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(t);
        TextView subTv = tv(sub, 14, GREY, false);
        subTv.setSingleLine(true);
        row.addView(subTv);
        row.addView(tv("  ›", 18, GREY, false));
        row.setOnClickListener(click);
        return row;
    }

    private LinearLayout contactRow(Contact c) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (glassTheme()) {
            row.setBackground(glassInset(16, isPinned(c) ? 230 : 200, 12, 3));
            row.setElevation(dp(2));
        } else if (isPinned(c)) row.setBackgroundColor(Color.rgb(247, 247, 247));
        // padding 必须在 setBackground 之后：InsetDrawable 的内缩会覆盖先设的 padding，
        // 之前时间文字正好贴卡右缘被裁（v7.29 截图）。右=内缩12+14，左同。
        row.setPadding(dp(glassTheme() ? 26 : 14), dp(9), dp(glassTheme() ? 26 : 14), dp(9));

        FrameLayout avatarWrap = new FrameLayout(this);
        avatarWrap.setClipChildren(false);
        avatarWrap.setClipToPadding(false);
        avatarWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
        ImageView rowAvatar = avatarView(c, 52);
        FrameLayout.LayoutParams avp = new FrameLayout.LayoutParams(dp(52), dp(52));
        avp.gravity = Gravity.CENTER;
        avatarWrap.addView(rowAvatar, avp);
        int unread = unreadOf(c);
        boolean muted = prefs.getBoolean("mute_" + c.id, false);
        if (unread > 0 && muted) {
            // 微信：免打扰未读是灰色小圆点，不显示数字
            TextView badge = tv("", 6, Color.WHITE, true);
            badge.setBackground(round(Color.rgb(180, 180, 180), 6));
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(11), dp(11));
            bp.gravity = Gravity.TOP | Gravity.END;
            avatarWrap.addView(badge, bp);
        } else if (unread > 0) {
            TextView badge = tv(unread > 99 ? "99+" : String.valueOf(unread), 11, Color.WHITE, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(round(Color.rgb(250, 81, 81), 10));
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                    unread > 9 ? dp(26) : dp(19), dp(19));
            bp.gravity = Gravity.TOP | Gravity.END;
            bp.topMargin = 0; bp.rightMargin = 0;
            badge.setLayoutParams(bp);
            avatarWrap.addView(badge);
        }
        // 聊天列表点头像和点整行一致，直接进会话（怡宝 12-31 13:07 反馈）；
        // 不看大图、不进主页。通讯录/朋友圈/聊天内头像进主页的行为不变。
        // 左滑已展开时点头像先收起。长按仍弹列表菜单。
        rowAvatar.setContentDescription(displayName(c) + "的头像，点击进入会话");
        View.OnClickListener avatarClick = v -> {
            if (openSwipeContent != null) { closeOpenSwipe(); return; }
            openChat(c);
        };
        avatarWrap.setClickable(true);
        avatarWrap.setOnClickListener(avatarClick);
        rowAvatar.setOnClickListener(avatarClick);
        rowAvatar.setOnLongClickListener(v -> { showChatListMenu(c); return true; });
        for (int i = 0; i < avatarWrap.getChildCount(); i++) {
            View child = avatarWrap.getChildAt(i);
            if (child != rowAvatar) child.setOnClickListener(avatarClick); // 未读角标也算头像区
        }
        row.addView(avatarWrap);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(12), 0, dp(8), 0);
        mid.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        String rowName = displayName(c);
        if (isGroup(c) && prefs.getBoolean("group_fold", false))
            rowName += "  [已折叠]";
        mid.addView(tv(rowName, 17, TEXT, false));
        TextView last = tv(lastMessage(c), 14, GREY, false);
        last.setSingleLine(true);
        last.setPadding(0, dp(3), 0, 0);
        mid.addView(last);
        row.addView(mid);
        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        rightCol.setGravity(Gravity.END);
        rightCol.addView(tv(lastTimeOf(c), 12, GREY, false));
        if (muted) {
            TextView bell = tv("🔕", 11, GREY, false);
            bell.setGravity(Gravity.END);
            bell.setPadding(0, dp(4), 0, 0);
            rightCol.addView(bell);
        }
        row.addView(rightCol);
        row.setOnClickListener(v -> openChat(c));
        row.setOnLongClickListener(v -> { showChatListMenu(c); return true; });
        return swipeWrap(c, row);
    }

    /** 收起当前左滑展开的行，动画结束后把三按钮藏回去（玻璃卡半透明，不藏会透色）。 */
    private void closeOpenSwipe() {
        if (openSwipeContent == null) return;
        final View content = openSwipeContent, actions = openSwipeActions;
        openSwipeContent = null; openSwipeActions = null;
        content.animate().translationX(0).setDuration(160)
                .withEndAction(() -> { if (actions != null) actions.setVisibility(View.INVISIBLE); })
                .start();
    }

    /** 微信聊天列表左滑：标为已读/未读、不显示、删除。
     *  三按钮平时 INVISIBLE，只在左滑拖动/展开时可见——v7.32 玻璃卡半透明，
     *  按钮常驻底下会透出蓝黄红色块（怡宝截图）。颜色按主题派生，不用蓝黄红。 */
    private LinearLayout swipeWrap(Contact c, LinearLayout content) {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setVisibility(View.INVISIBLE);
        FrameLayout.LayoutParams ap = new FrameLayout.LayoutParams(dp(192),
                ViewGroup.LayoutParams.MATCH_PARENT);
        ap.gravity = Gravity.END;
        // 与玻璃卡内缩对齐（右12/上下3），滑开后按钮正好落在卡片区域内
        if (glassTheme()) ap.setMargins(0, dp(3), dp(12), dp(3));
        actions.setLayoutParams(ap);
        boolean unread = unreadOf(c) > 0;
        int markColor, hideColor, deleteColor;
        if (glassTheme()) {
            markColor = mix(GLASS_ACCENT, GLASS_DEEP, 0.55f);
            hideColor = mix(mix(GLASS_ACCENT, GREY, 0.5f), TEXT, 0.2f);
            deleteColor = mix(Color.rgb(205, 105, 105), GLASS_DEEP, 0.2f);
        } else {
            markColor = Color.rgb(118, 128, 138);
            hideColor = Color.rgb(158, 158, 158);
            deleteColor = Color.rgb(205, 105, 105);
        }
        String[] labels = {unread ? "标为已读" : "标为未读", "不显示", "删除"};
        int[] colors = {markColor, hideColor, deleteColor};
        for (int i = 0; i < labels.length; i++) {
            final String label = labels[i];
            TextView btn = tv(label, 13, Color.WHITE, false);
            btn.setGravity(Gravity.CENTER);
            btn.setBackground(round(colors[i], 12));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1);
            if (i > 0) bp.leftMargin = dp(3);
            btn.setLayoutParams(bp);
            btn.setOnClickListener(v -> {
                if (label.startsWith("标为")) {
                    if (unread) markChatRead(c);
                    else prefs.edit().putBoolean("manual_unread_" + c.id, true).apply();
                    showList();
                } else if ("不显示".equals(label)) {
                    prefs.edit().putLong("hidden_at_" + c.id, System.currentTimeMillis()).apply();
                    toast("已不显示，有新消息会回来");
                    showList();
                } else deleteChatConfirm(c);
            });
            actions.addView(btn);
        }
        wrap.addView(actions);
        if (glassTheme()) content.setBackground(glassInset(16, isPinned(c) ? 245 : 235, 12, 3));
        else if (content.getBackground() == null) content.setBackgroundColor(cardColor());
        // 重设背景会把行 padding 覆盖成 InsetDrawable 内缩值（12/3），头像贴卡左缘、
        // 时间贴卡右缘（v7.33 截图）。背景设完必须把内容 padding 重新设回去。
        content.setPadding(dp(glassTheme() ? 26 : 14), dp(9), dp(glassTheme() ? 26 : 14), dp(9));
        wrap.addView(content);
        final float[] down = new float[2];
        final boolean[] dragging = new boolean[1];
        content.setOnLongClickListener(v -> {
            if (dragging[0] || content.getTranslationX() != 0) return true; // 滑动中不弹长按菜单
            showChatListMenu(c);
            return true;
        });
        content.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    down[0] = e.getRawX(); down[1] = e.getRawY(); dragging[0] = false;
                    if (openSwipeContent != null && openSwipeContent != content) closeOpenSwipe();
                    break;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - down[0], dy = e.getRawY() - down[1];
                    if (Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8)) v.cancelLongPress();
                    if (!dragging[0] && Math.abs(dx) > dp(12) && Math.abs(dx) > Math.abs(dy) * 1.6f) {
                        dragging[0] = true;
                        v.cancelLongPress(); // 左滑只出功能按钮，长按菜单不能跟着弹（v7.33 截图）
                        actions.setVisibility(View.VISIBLE); // 开始左滑才露按钮
                        if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    if (dragging[0]) {
                        float base = openSwipeContent == content ? -dp(192) : 0;
                        content.setTranslationX(Math.max(-dp(192), Math.min(0, base + dx)));
                        return true;
                    }
                    break;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dragging[0]) {
                        boolean open = content.getTranslationX() < -dp(70);
                        if (open) {
                            content.animate().translationX(-dp(192)).setDuration(160).start();
                            openSwipeContent = content; openSwipeActions = actions;
                        } else {
                            content.animate().translationX(0).setDuration(160)
                                    .withEndAction(() -> actions.setVisibility(View.INVISIBLE))
                                    .start();
                            if (openSwipeContent == content) {
                                openSwipeContent = null; openSwipeActions = null;
                            }
                        }
                        return true;
                    }
                    if (openSwipeContent == content) {
                        closeOpenSwipe(); // 已展开时点行本身收起，不进聊天
                        return true;
                    }
                    break;
            }
            return false;
        });
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.addView(wrap);
        return outer;
    }

    /** 微信聊天列表长按菜单。 */
    private void showChatListMenu(Contact c) {
        boolean pinned = isPinned(c);
        boolean muted = prefs.getBoolean("mute_" + c.id, false);
        boolean unread = unreadOf(c) > 0;
        String[] items = {pinned ? "取消置顶" : "置顶聊天",
                unread ? "标为已读" : "标为未读",
                muted ? "取消消息免打扰" : "消息免打扰",
                "删除该聊天"};
        new AlertDialog.Builder(this).setItems(items, (d, which) -> {
            if (which == 0) prefs.edit().putBoolean("pinned_" + c.id, !pinned).apply();
            else if (which == 1) {
                if (unread) markChatRead(c);
                else prefs.edit().putBoolean("manual_unread_" + c.id, true).apply();
            } else if (which == 2) prefs.edit().putBoolean("mute_" + c.id, !muted).apply();
            else { deleteChatConfirm(c); return; }
            showList();
        }).show();
    }
    private void deleteChatConfirm(Contact c) {
        new AlertDialog.Builder(this)
                .setMessage("删除和" + displayName(c) + "的聊天？聊天记录会一起删掉，联系人还在通讯录里。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (d, w) -> {
                    saveHistory(c.id, new JSONArray());
                    prefs.edit().putLong("hidden_at_" + c.id, System.currentTimeMillis())
                            .putBoolean("manual_unread_" + c.id, false).apply();
                    toast("删掉啦");
                    showList();
                }).show();
    }


    /** 微信搜索：搜联系人 + 聊天记录关键词，点结果直达。 */
    private void showSearch(String originTab) {
        screen = "search";
        searchOriginTab = originTab;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(topBackground());
        bar.setPadding(dp(14), dp(8), dp(6), dp(8));
        EditText kw = new EditText(this);
        kw.setHint("搜索");
        kw.setTextSize(16);
        kw.setSingleLine(true);
        kw.setBackground(glassTheme() ? glassDrawable(18, 215) : round(Color.WHITE, 18));
        kw.setPadding(dp(14), dp(8), dp(14), dp(8));
        kw.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(kw);
        TextView cancel = tv("取消", 16, TEXT, false);
        cancel.setGravity(Gravity.CENTER);
        cancel.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(40)));
        cancel.setOnClickListener(v -> { hideKeyboard(); showTab(searchOriginTab); });
        bar.addView(cancel);
        root.addView(bar);
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        if (!glassTheme()) box.setBackgroundColor(cardColor());
        scroll.addView(box);
        root.addView(scroll);
        Runnable render = () -> {
            box.removeAllViews();
            String q = kw.getText().toString().trim();
            if (q.isEmpty()) {
                TextView hint = tv("搜小猫名字，或者聊天里说过的话", 14, GREY, false);
                hint.setGravity(Gravity.CENTER);
                hint.setPadding(dp(20), dp(36), dp(20), dp(20));
                box.addView(hint);
                return;
            }
            boolean any = false;
            for (Contact c : visibleContacts()) {
                if (displayName(c).contains(q) || c.name.contains(q)) {
                    any = true;
                    box.addView(contactRowSimple(c));
                }
            }
            for (Contact c : visibleContacts()) {
                JSONArray h = history(c.id);
                int hit = 0; String lastHit = ""; long lastHitTime = 0;
                for (int i = 0; i < h.length(); i++) {
                    JSONObject o = h.optJSONObject(i);
                    if (o == null) continue;
                    String content = o.optString("content");
                    if (content.contains(q) && !content.startsWith("[")) {
                        hit++; lastHit = content; lastHitTime = o.optLong("time", 0);
                    }
                }
                if (hit > 0) {
                    any = true;
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    if (glassTheme()) { row.setBackground(glassInset(16, 200, 12, 3)); row.setElevation(dp(2)); }
                    row.setPadding(dp(glassTheme() ? 26 : 14), dp(9), dp(glassTheme() ? 26 : 14), dp(9));
                    row.addView(avatarView(c, 44));
                    LinearLayout mid = new LinearLayout(this);
                    mid.setOrientation(LinearLayout.VERTICAL);
                    mid.setPadding(dp(12), 0, 0, 0);
                    mid.addView(tv(displayName(c), 16, TEXT, false));
                    TextView sub = tv(hit + "条相关聊天记录 · " + lastHit, 13, GREY, false);
                    sub.setSingleLine(true);
                    sub.setPadding(0, dp(3), 0, 0);
                    mid.addView(sub);
                    row.addView(mid);
                    final String hitContent = lastHit; final long hitTime = lastHitTime;
                    row.setOnClickListener(v -> {
                        locateMsgTime = hitTime; locateMsgContent = hitContent;
                        hideKeyboard(); openChat(c);
                    });
                    box.addView(row);
                }
            }
            if (!any) {
                TextView none = tv("没搜到，换个词试试", 14, GREY, false);
                none.setGravity(Gravity.CENTER);
                none.setPadding(dp(20), dp(36), dp(20), dp(20));
                box.addView(none);
            }
        };
        kw.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence cs, int a, int b, int c) {}
            public void onTextChanged(CharSequence cs, int a, int b, int c) { render.run(); }
            public void afterTextChanged(Editable e) {
                if (current != null)
                    prefs.edit().putString("draft_" + current.id, e.toString()).apply();
            }
        });
        render.run();
        setRoot(root);
        kw.requestFocus();
        kw.postDelayed(() -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(kw, InputMethodManager.SHOW_IMPLICIT);
        }, 120);
    }

    private LinearLayout bottomTabs(String active) {
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        if (glassTheme()) {
            tabs.setBackground(new InsetDrawable(glassDrawable(26, 215), dp(14), dp(4), dp(14), dp(8)));
            tabs.setElevation(dp(6));
        } else tabs.setBackground(themed() ? topBackground() : new ColorDrawable(Color.rgb(247,247,247)));
        tabs.setPadding(0, dp(4), 0, dp(6));
        String[][] items = {{"wechat", "chat", "微信"}, {"contacts", "contacts", "通讯录"},
                {"discover", "discover", "发现"}, {"me", "me", "我"}};
        for (String[] item : items) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            boolean selected = item[0].equals(active);
            int color = selected ? (glassTheme() ? GLASS_DEEP : TEXT) : GREY;
            ImageView icon = new ImageView(this);
            // 液态玻璃每变体有自己色调的底栏图标（t7灰蓝/t8冰蓝/t9雾紫/t10薄荷/t11黑白）
            String iconName = themed()
                    ? "tab_t" + themeId() + "_" + item[1] + (selected ? "_on" : "_off")
                    : "tab_" + item[1] + (selected ? "_on" : "_off");
            int resId = getResources().getIdentifier(iconName, "drawable", getPackageName());
            icon.setImageResource(resId);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(26), dp(26));
            ip.gravity = Gravity.CENTER_HORIZONTAL;
            icon.setLayoutParams(ip);
            TextView label = tv(item[2], 11, color, selected);
            label.setGravity(Gravity.CENTER);
            FrameLayout iconWrap = new FrameLayout(this);
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(dp(34), dp(30));
            wp.gravity = Gravity.CENTER_HORIZONTAL;
            iconWrap.setLayoutParams(wp);
            iconWrap.addView(icon);
            if ("wechat".equals(item[0])) {
                int total = totalUnread();
                if (total > 0) {
                    TextView badge = tv(String.valueOf(total), 10, Color.WHITE, true);
                    badge.setGravity(Gravity.CENTER);
                    badge.setBackground(round(Color.rgb(250, 81, 81), 9));
                    FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                            total > 9 ? dp(25) : dp(18), dp(18));
                    bp.gravity = Gravity.TOP | Gravity.END;
                    badge.setLayoutParams(bp);
                    iconWrap.addView(badge);
                }
            }
            if ("discover".equals(item[0]) && momentsHasUnread()) {
                TextView dot = tv("", 6, TEXT, false);
                dot.setBackground(round(Color.rgb(250, 81, 81), 5));
                FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(9), dp(9));
                bp.gravity = Gravity.TOP | Gravity.END;
                bp.topMargin = dp(1); bp.rightMargin = dp(1);
                dot.setLayoutParams(bp);
                iconWrap.addView(dot);
            }
            cell.addView(iconWrap);
            cell.addView(label);
            cell.setOnClickListener(v -> showTab(item[0]));
            tabs.addView(cell);
        }
        return tabs;
    }


    // ---------- v2.1: 首页加号菜单 / 通讯录 / 表情 / 朋友圈 ----------
    private void showPlusMenu(View anchor) {
        String[][] items = {{"💬", "发起群聊"}, {"＋👤", "添加朋友"},
                {"◎", "扫一扫"}, {"⇄", "收付款"}, {"⚙", "API 设置"}};
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setBackground(round(Color.rgb(64, 64, 64), 10));
        menu.setPadding(dp(6), dp(6), dp(6), dp(6));
        android.widget.PopupWindow pop = new android.widget.PopupWindow(menu,
                dp(190), ViewGroup.LayoutParams.WRAP_CONTENT, true);
        for (String[] item : items) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(13), dp(14), dp(13));
            TextView icon = tv(item[0], 17, Color.WHITE, false);
            icon.setLayoutParams(new LinearLayout.LayoutParams(dp(42), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(icon);
            row.addView(tv(item[1], 16, Color.WHITE, false));
            row.setOnClickListener(v -> {
                pop.dismiss();
                if ("发起群聊".equals(item[1])) showGroupCreate();
                else if ("添加朋友".equals(item[1])) showAddFriend();
                else if ("扫一扫".equals(item[1])) toast("小猫没有二维码，扫我头像嘛");
                else if ("收付款".equals(item[1])) toast("小猫不收钱，陪聊免费");
                else showSettings();
            });
            menu.addView(row);
        }
        pop.setElevation(dp(8));
        pop.showAsDropDown(anchor, -dp(150), dp(4));
    }

    private void loadCustomContacts() {
        try {
            JSONArray arr = new JSONArray(prefs.getString("custom_contacts", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                contacts.add(new Contact(o.optString("id"), o.optString("name"),
                        R.drawable.avatar_bodian, "新朋友，来打个招呼吧", "刚刚", 0,
                        o.optString("persona")));
            }
        } catch (Exception ignored) {}
    }

    private void addFriendDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), dp(4));
        EditText name = new EditText(this);
        name.setHint("给新小猫起个名字");
        box.addView(name);
        EditText persona = new EditText(this);
        persona.setHint("它的人设，比如：毒舌但心软，爱聊F1");
        persona.setMinLines(2);
        box.addView(persona);
        new AlertDialog.Builder(this)
                .setTitle("添加朋友")
                .setView(box)
                .setNegativeButton("再想想", null)
                .setPositiveButton("添加", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) { toast("先起个名字嘛"); return; }
                    String id = "custom_" + System.currentTimeMillis();
                    String per = persona.getText().toString().trim();
                    if (per.isEmpty()) per = "用简体中文陪怡宝聊天，回复简短真实。";
                    per = "你是" + n + "。" + per;
                    try {
                        JSONArray arr = new JSONArray(prefs.getString("custom_contacts", "[]"));
                        JSONObject o = new JSONObject();
                        o.put("id", id); o.put("name", n); o.put("persona", per);
                        arr.put(o);
                        prefs.edit().putString("custom_contacts", arr.toString()).apply();
                    } catch (Exception ignored) {}
                    Contact c = new Contact(id, n, R.drawable.avatar_bodian,
                            "新朋友，来打个招呼吧", "刚刚", 0, per);
                    contacts.add(c);
                    toast("新朋友来啦");
                    openChat(c);
                }).show();
    }

    /** 通讯录按备注名排序：备注优先（displayName），取拼音首字母分组。 */
    private String contactLetter(Contact c) {
        String n = displayName(c).trim();
        if (n.isEmpty()) return "#";
        char ch = n.charAt(0);
        if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z'))
            return String.valueOf(Character.toUpperCase(ch));
        return pinyinInitial(ch);
    }

    /** 汉字拼音首字母（GB2312 一级字库区位表）；查不到归 #。 */
    private static String pinyinInitial(char ch) {
        try {
            byte[] gb = String.valueOf(ch).getBytes("GB2312");
            if (gb.length < 2) return "#";
            int b0 = gb[0] & 0xFF, b1 = gb[1] & 0xFF;
            if (b0 < 0xB0 || b1 < 0xA1) return "#";
            int code = (b0 - 160) * 100 + (b1 - 160);
            if (code >= 5600) return "#"; // 二级字不在拼音区位表内
            int[] secPos = {1601,1637,1833,2078,2274,2302,2433,2594,2787,3106,3212,
                    3472,3635,3722,3730,3858,4027,4086,4390,4558,4684,4925,5249,5600};
            String[] letters = {"A","B","C","D","E","F","G","H","J","K","L","M","N",
                    "O","P","Q","R","S","T","W","X","Y","Z"};
            for (int i = secPos.length - 2; i >= 0; i--) // 5600 是 Z 区结束哨兵
                if (code >= secPos[i]) return letters[i];
            return "#";
        } catch (Exception e) {
            return "#";
        }
    }

    /** 同字母内按备注名拼音序（中文 Collator 即拼音序）。 */
    private static int compareByRemark(String a, String b) {
        return java.text.Collator.getInstance(java.util.Locale.CHINA).compare(a, b);
    }

    private LinearLayout contactEntryRow(String icon, String title) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (glassTheme()) { row.setBackground(glassInset(16, 200, 12, 3)); row.setElevation(dp(2)); }
        row.setPadding(dp(glassTheme() ? 26 : 14), dp(9), dp(glassTheme() ? 26 : 14), dp(9));
        TextView iconView = tv(icon, 20, Color.WHITE, true);
        iconView.setGravity(Gravity.CENTER);
        iconView.setBackground(round(TEXT, 12));
        iconView.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        row.addView(iconView);
        TextView t = tv(title, 17, TEXT, false);
        t.setPadding(dp(14), 0, 0, 0);
        row.addView(t);
        row.setOnClickListener(v -> {
            if ("新的朋友".equals(title)) showAddFriend();
            else if ("群聊".equals(title)) {
                Contact g = contactById(GROUP_ID);
                if (g != null && prefs.getBoolean("group_saved_contacts", false)
                        && !prefs.getBoolean("deleted_" + GROUP_ID, false)) openChat(g);
                else showGroupCreate();
            }
            else if ("标签".equals(title)) showTagList();
            else if ("仅聊天的朋友".equals(title)) showChatOnlyList();
        });
        return row;
    }

    private void showTagList() {
        screen = "search"; searchOriginTab = "contacts";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar("标签", true, null, ""));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        if (!glassTheme()) box.setBackgroundColor(cardColor());
        java.util.Map<String, Integer> tags = new java.util.TreeMap<>();
        for (Contact c : visibleContacts()) {
            String tag = prefs.getString("tag_" + c.id, "");
            if (tag.isEmpty()) tag = "小猫朋友";
            tags.put(tag, tags.containsKey(tag) ? tags.get(tag) + 1 : 1);
        }
        for (java.util.Map.Entry<String, Integer> e : tags.entrySet())
            box.addView(menuRow(e.getKey(), e.getValue() + "只小猫", v -> showTab("contacts")));
        root.addView(box);
        setRoot(root);
    }
    private void showChatOnlyList() {
        screen = "search"; searchOriginTab = "contacts";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar("仅聊天的朋友", true, null, ""));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        if (!glassTheme()) box.setBackgroundColor(cardColor());
        TextView hint = tv("小猫们都对你公开朋友圈，这里先空着", 14, GREY, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(20), dp(36), dp(20), dp(20));
        box.addView(hint);
        root.addView(box);
        setRoot(root);
    }
    private LinearLayout contactRowSimple(Contact c) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (glassTheme()) { row.setBackground(glassInset(16, 200, 12, 3)); row.setElevation(dp(2)); }
        row.setPadding(dp(glassTheme() ? 26 : 14), dp(8), dp(glassTheme() ? 26 : 14), dp(8));
        ImageView simpleAvatar = avatarView(c, 48);
        // 联系人页面点头像进该联系人主页/资料页（群进群信息）；聊天列表点头像进会话，两处不同
        simpleAvatar.setOnClickListener(v -> openProfileFrom(c,
                "search".equals(screen) ? "search" : "contacts"));
        row.addView(simpleAvatar);
        TextView t = tv(displayName(c), 17, TEXT, false);
        t.setPadding(dp(14), 0, 0, 0);
        row.addView(t);
        row.setOnClickListener(v -> {
            if (isGroup(c)) openChat(c);
            else openProfileFrom(c, "search".equals(screen) ? "search" : "contacts");
        });
        return row;
    }

    // 内置种子朋友圈：{contactId,id,text,首次锚定时往前推的小时数}。
    // 时间只在第一次见到时按原相对位置锚定并落盘，之后更新/重开都读同一个 ts，
    // 不再每次用当前时间重算，帖子不会越更新越“新”、顺序也不会漂。
    private static final Object[][] SEED_MOMENTS = {
            {"niannian", "cat1", "今天的波点也是圆圆的，晒了会儿太阳，心情不错。", 1L},
            {"niannian", "cat1b", "新学了一个词：serendipity，不期而遇的美好。像你突然来找我聊天一样。", 26L},
            {"bodian", "cat2", "新唱片到了，黑白的，越听越困……", 3L},
            {"tuanzi", "cat3", "新买的零食真好吃，明天还要吃。", 25L},
            {"xiaoxiao", "cat4", "哈哈哈今天在草地上滚了三圈，头发里全是草。", 2L},
            {"shuangmao", "cat5", "今晚开黑，缺一个，有人来吗？", 27L},
            {"yunyun", "cat6", "睡醒了……又困了……", 72L},
    };

    private void ensureSeedMomentTimes(long now) {
        if (prefs == null) return;
        synchronized (momentsTimeLock) {
            SharedPreferences.Editor ed = null;
            for (Object[] seed : SEED_MOMENTS) {
                String key = "moment_seed_ts_" + seed[1];
                Object saved = prefs.getAll().get(key);
                long savedTs = saved instanceof Number ? ((Number) saved).longValue() : 0L;
                if (savedTs <= 0L) {
                    if (ed == null) ed = prefs.edit();
                    ed.putLong(key, now - ((Long) seed[3]) * 3600_000L);
                }
            }
            // commit 而不是 apply：锚定完立刻落盘，紧接着更新/杀进程也不会再锚一次。
            if (ed != null) ed.commit();
        }
    }

    private long seedMomentTs(String id, long offsetHours, long now) {
        ensureSeedMomentTimes(now);
        if (prefs == null) return now - offsetHours * 3600_000L;
        Object saved = prefs.getAll().get("moment_seed_ts_" + id);
        long ts = saved instanceof Number ? ((Number) saved).longValue() : 0L;
        return ts > 0L ? ts : now - offsetHours * 3600_000L;
    }

    /**
     * 只读已落盘的朋友圈帖子，ts 原样保留、永不改写。
     * 缺失/非法 ts 不拿当前时间冒充新帖：显示“时间未知”、排在最后，
     * 也不参与未读水位和自动点赞评论，免得旧帖被误当刚发的。
     */
    private JSONArray storedMomentPosts(String key) {
        if (prefs == null) return new JSONArray();
        try { return new JSONArray(prefs.getString(key, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    private static boolean validMomentTs(long ts, long now) {
        return ts > 0L && ts <= now + 5 * 60_000L;
    }

    // 动态小猫朋友圈：{id,text,imageRes,timeLabel,imageFileUri,ts}
    private JSONArray catMomentPosts() {
        return storedMomentPosts("cat_moments");
    }

    private java.util.List<String[]> catPosts(Contact c) {
        java.util.List<String[]> posts = new ArrayList<>();
        long now = System.currentTimeMillis();
        ensureSeedMomentTimes(now);
        JSONArray dyn = catMomentPosts();
        for (int i = 0; i < dyn.length(); i++) {
            JSONObject o = dyn.optJSONObject(i);
            if (o == null || !c.id.equals(o.optString("contactId"))) continue;
            long rawTs = o.optLong("ts", 0L);
            long ts = rawTs > 0L ? rawTs : 0L;
            String file = o.optString("imageFile", "");
            String uri = file.isEmpty() ? "" : Uri.fromFile(new File(file)).toString();
            StringBuilder joined = new StringBuilder();
            JSONArray files = o.optJSONArray("imageFiles");
            if (files != null) for (int j = 0; j < files.length(); j++) {
                String fp = files.optString(j, "");
                if (!fp.isEmpty()) {
                    if (joined.length() > 0) joined.append("\n");
                    joined.append(Uri.fromFile(new File(fp)).toString());
                }
            }
            if (joined.length() == 0 && !uri.isEmpty()) joined.append(uri);
            posts.add(new String[]{o.optString("id"), o.optString("text"), "0",
                    CatMoments.timeLabel(ts, now), uri, String.valueOf(ts),
                    o.optString("linkUrl", ""), o.optString("linkTitle", ""),
                    o.optString("linkKind", ""), o.optString("coverUrl", ""),
                    o.optString("platform", ""), joined.toString()});
        }
        for (Object[] seed : SEED_MOMENTS) {
            if (!c.id.equals(seed[0])) continue;
            long ts = seedMomentTs((String) seed[1], (Long) seed[3], now);
            posts.add(new String[]{(String) seed[1], (String) seed[2], "0",
                    CatMoments.timeLabel(ts, now), "", String.valueOf(ts)});
        }
        posts.sort((a, b) -> {
            int byTime = Long.compare(Long.parseLong(b[5]), Long.parseLong(a[5]));
            return byTime != 0 ? byTime : a[0].compareTo(b[0]);
        });
        return posts;
    }

    private volatile boolean catMomentsRunning = false;

    /** 打开 App/朋友圈时补发到期的小猫朋友圈：每只猫错峰、每天约1-2条，节日当天必发一条。 */
    private void maybeCatMoments() {
        if (prefs == null || catMomentsRunning) return;
        catMomentsRunning = true;
        new Thread(() -> {
            try {
                long now = System.currentTimeMillis();
                String fest = Holidays.festivalToday(now);
                java.util.List<Contact> due = new ArrayList<>();
                SharedPreferences.Editor ed = prefs.edit();
                for (Contact c : visibleContacts()) {
                    if (isGroup(c) || c.id.startsWith("group_")) continue; // 群本身不发朋友圈
                    String key = "moment_next_" + c.id;
                    if (!prefs.contains(key)) {
                        // 首次启用：节日当天几分钟内错峰发节日帖，否则 0.5-6 小时错开
                        long delay = fest != null
                                ? (1 + Math.abs(c.id.hashCode() % 15)) * 60_000L
                                : CatMoments.firstDelayMs(c.id, new Random());
                        ed.putLong(key, now + delay);
                        continue;
                    }
                    boolean holidayDue = fest != null && !holidayPostedToday(c.id, fest, now);
                    if (now >= prefs.getLong(key, Long.MAX_VALUE) || holidayDue) due.add(c);
                }
                ed.apply();
                int made = 0;
                for (Contact c : due) {
                    if (made >= 3) break; // 一次最多补3条，不刷屏，其余下次打开再补
                    if (generateCatMoment(c, now)) made++;
                    prefs.edit().putLong("moment_next_" + c.id,
                            now + CatMoments.nextIntervalMs(c.id, new Random())).apply();
                }
                if (made > 0) {
                    // 正看着朋友圈时新帖直接刷新出来并算已看，不再点亮发现红点
                    if (!"moments".equals(screen))
                        prefs.edit().putBoolean("moments_new", true).apply();
                    runOnUiThread(() -> { if ("moments".equals(screen)) showMomentsPreservingScroll(); });
                }
            } catch (Exception ignored) {
            } finally { catMomentsRunning = false; }
        }).start();
    }

    private boolean holidayPostedToday(String contactId, String fest, long now) {
        JSONArray dyn = catMomentPosts();
        java.util.Calendar today = java.util.Calendar.getInstance();
        today.setTimeInMillis(now);
        for (int i = 0; i < dyn.length(); i++) {
            JSONObject o = dyn.optJSONObject(i);
            if (o == null || !contactId.equals(o.optString("contactId"))) continue;
            if (!("节日:" + fest).equals(o.optString("theme"))) continue;
            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.setTimeInMillis(o.optLong("ts", 0));
            if (cal.get(java.util.Calendar.YEAR) == today.get(java.util.Calendar.YEAR)
                    && cal.get(java.util.Calendar.DAY_OF_YEAR) == today.get(java.util.Calendar.DAY_OF_YEAR))
                return true;
        }
        return false;
    }

    /** 这只猫上一条朋友圈是否提过怡宝（念念不能每条都 cue 她）。 */
    private boolean lastMomentCuedYibao(String contactId) {
        JSONArray dyn = catMomentPosts();
        for (int i = dyn.length() - 1; i >= 0; i--) {
            JSONObject o = dyn.optJSONObject(i);
            if (o == null || !contactId.equals(o.optString("contactId"))) continue;
            String t = o.optString("text", "");
            return t.contains("怡宝") || t.contains("想你")
                    || t.contains("带你") || t.contains("给你");
        }
        return false;
    }

    /** 近 24 小时别人发的朋友圈文案/配图主体，同质化守卫用（主题可撞，雷同才拦）。 */
    private void recentMomentTexts(String selfId, long now,
                                   java.util.List<String> texts,
                                   java.util.List<String> subjects) {
        JSONArray dyn = catMomentPosts();
        for (int i = dyn.length() - 1; i >= 0 && texts.size() < 12; i--) {
            JSONObject o = dyn.optJSONObject(i);
            if (o == null || selfId.equals(o.optString("contactId"))) continue;
            if (now - o.optLong("ts", 0) > 24 * 3600_000L) continue;
            texts.add(o.optString("text", ""));
            subjects.add(o.optString("imageSubject", ""));
        }
    }

    private boolean generateCatMoment(Contact c, long now) {
        Random rnd = new Random(now ^ c.id.hashCode());
        String fest = Holidays.festivalToday(now);
        boolean holidayDone = fest == null || holidayPostedToday(c.id, fest, now);
        String trait = CatPersona.trait(c.id, c.name, c.persona, ownExtra(c));
        String theme = CatMoments.pickThemeFor(trait, now, rnd, holidayDone);
        boolean niannian = CatPersona.isNiannian(c.id, c.name, c.persona, ownExtra(c));
        boolean recentCue = niannian && lastMomentCuedYibao(c.id);
        // 念念单独抽牌：这条想发什么（内容/爱好方向/感受基调）全看牌面
        String[] tarot = niannian ? CatPersona.tarotMomentDraw(rnd) : null;
        String tarotNote = tarot == null ? null : tarot[0];
        String tarotMood = tarot == null ? null : tarot[1];
        java.util.List<String> recentTexts = new ArrayList<>();
        java.util.List<String> recentSubjects = new ArrayList<>();
        recentMomentTexts(c.id, now, recentTexts, recentSubjects);
        // 偶尔分享视频/链接：按各自爱好搜公开真实视频（笑笑搞笑、boli 治愈、
        // 小白美食、晕晕深夜音乐、波点手工、念念按牌意氛围），搜不到就正常发帖
        int sharePct = CatPersona.XIAOXIAO.equals(trait) ? 45
                : CatPersona.YUNYUN.equals(trait) ? 30 : 25;
        if (!theme.startsWith("节日:") && rnd.nextInt(100) < sharePct) {
            LinkShare.Share fetched = rnd.nextInt(100) < 75
                    ? LinkShare.fetchVideoShare(prefs, rnd, trait)
                    : LinkShare.fetchShare(prefs, rnd);
            if (fetched == null) fetched = LinkShare.fetchShare(prefs, rnd);
            // 分享文案按发帖这只猫的性格说，不用通用池
            LinkShare.Share share = fetched == null ? null
                    : fetched.forCat(c.id, c.name, c.persona, ownExtra(c), rnd);
            // 分享帖也过 cue 守卫：其他猫不硬带她，摘不干净就走正常发帖
            if (share != null && CatPersona.momentHomogeneous(share.why,
                    recentTexts, null, recentSubjects)) share = null;
            if (share != null && CatPersona.momentCueSuspect(share.why, niannian, recentCue)) {
                String stripped = CatPersona.stripCueClauses(share.why, niannian);
                share = (!stripped.isEmpty()
                        && !CatPersona.momentCueSuspect(stripped, niannian, recentCue))
                        ? new LinkShare.Share(share.topic, share.title, share.url, stripped)
                        : null;
            }
            if (share != null) {
                try {
                    JSONArray dyn = catMomentPosts();
                    JSONObject o = new JSONObject();
                    o.put("id", "cm_" + c.id + "_" + now);
                    o.put("contactId", c.id);
                    o.put("text", share.why);
                    o.put("theme", "分享:" + share.topic);
                    o.put("imageFile", "");
                    o.put("linkUrl", share.url);
                    o.put("linkTitle", share.title);
                    o.put("linkKind", share.video ? "video" : "link");
                    o.put("coverUrl", share.coverUrl);
                    o.put("platform", share.platform);
                    if (tarotMood != null) o.put("tarotMood", tarotMood);
                    o.put("ts", now);
                    dyn.put(o);
                    while (dyn.length() > 200) {
                        JSONObject old = dyn.optJSONObject(0);
                        if (old != null) deleteMomentFiles(old);
                        dyn.remove(0);
                    }
                    prefs.edit().putString("cat_moments", dyn.toString()).apply();
                    return true;
                } catch (Exception ignored) {}
            }
        }
        // 先定配图计划（猫图约两三成，其余按主题非猫图），文案按配图主体写
        CatMoments.ImagePlan plan = CatMoments.wantsImage(theme, rnd)
                ? CatMoments.planImageFor(trait, theme, rnd) : null;
        String text = null;
        if (hasApi(c)) {
            String persona = personaFor(c); // 人设+补充+长期记忆+口吻+一致性
            for (int attempt = 0; attempt < 3 && text == null; attempt++) {
                try {
                    JSONArray h = new JSONArray();
                    JSONObject m = new JSONObject();
                    m.put("role", "user");
                    m.put("content", CatMoments.modelPrompt(theme, now, plan,
                            displayName(c), niannian, recentCue, tarotNote,
                            CatPersona.personaMomentAngle(trait))
                            + (attempt == 0 ? "" : "上一稿被退回（硬 cue 她、或和别人刚发的太像），"
                                    + "这稿换你自己的角度：主题可以一样，但文案、感受和画面不能和别人雷同，"
                                    + "只自然分享你自己的日常，不要提她、不要喊话。"));
                    h.put(m);
                    String out = cleanFor(c, chatAny(c, persona, h));
                    if (out == null || out.length() > 300) continue;
                    boolean homogeneous = CatPersona.momentHomogeneous(out,
                            recentTexts, plan == null ? null : plan.subject, recentSubjects);
                    if (!homogeneous && !CatPersona.momentCueSuspect(out, niannian, recentCue)) {
                        text = out;
                    } else if (attempt == 2 && !homogeneous) {
                        String stripped = CatPersona.stripCueClauses(out, niannian);
                        if (!stripped.isEmpty() && !CatPersona.momentCueSuspect(
                                stripped, niannian, recentCue)) text = stripped;
                    }
                } catch (Exception ignored) { break; }
            }
        }
        if (text == null) text = CatMoments.localText(c.id, c.name, c.persona,
                ownExtra(c), theme, rnd, plan, recentCue,
                recentTexts, recentSubjects, tarotMood);
        String id = "cm_" + c.id + "_" + now;
        String imageFile = "";
        JSONArray imageFiles = new JSONArray();
        if (plan != null) {
            // 配图张数 varied：1-3 张为主，偶尔 4/6，极少 9（按人设主题搜一组图）
            int want = CatMoments.momentImageCount(rnd);
            for (File f : fetchMomentImages(plan.query, id, rnd, want)) {
                imageFiles.put(f.getAbsolutePath());
                if (imageFile.isEmpty()) imageFile = f.getAbsolutePath();
            }
        }
        try {
            JSONArray dyn = catMomentPosts();
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("contactId", c.id); o.put("text", text);
            o.put("theme", theme); o.put("imageFile", imageFile);
            o.put("imageFiles", imageFiles); o.put("ts", now);
            o.put("imageSubject", plan == null ? "" : plan.subject);
            if (tarotMood != null) o.put("tarotMood", tarotMood);
            dyn.put(o);
            // 只留最近 200 条，旧图文件一并清掉
            while (dyn.length() > 200) {
                JSONObject old = dyn.optJSONObject(0);
                if (old != null) deleteMomentFiles(old);
                dyn.remove(0);
            }
            prefs.edit().putString("cat_moments", dyn.toString()).apply();
            return true;
        } catch (Exception e) { return false; }
    }

    /** 网上搜真实公开图并缓存本地：Wikimedia Commons -> Openverse，搜不到返回 null 纯文字，绝不生成图凑数。 */
    private void deleteMomentFiles(JSONObject o) {
        if (!o.optString("imageFile", "").isEmpty())
            new File(o.optString("imageFile")).delete();
        JSONArray files = o.optJSONArray("imageFiles");
        if (files != null) for (int i = 0; i < files.length(); i++)
            new File(files.optString(i, "")).delete();
    }

    /** 一组真实图：同一主题搜一组、去重下载至多 count 张，搜不到几张就几张。 */
    private java.util.List<File> fetchMomentImages(String query, String id,
                                                   Random rnd, int count) {
        java.util.List<File> out = new ArrayList<>();
        java.util.List<String> urls = fetchMomentImageUrls(query, rnd);
        for (String u : urls) {
            if (out.size() >= count) break;
            File f = downloadMomentImage(u, id + "_" + out.size());
            if (f != null) out.add(f);
        }
        return out;
    }

    private java.util.List<String> fetchMomentImageUrls(String query, Random rnd) {
        java.util.List<String> urls = new ArrayList<>();
        try { // Commons（CC 图库，免登录）
            String api = "https://commons.wikimedia.org/w/api.php?action=query&format=json"
                    + "&generator=search&gsrnamespace=6&gsrlimit=12&prop=imageinfo"
                    + "&iiprop=url%7Cmime&iiurlwidth=700&gsrsearch="
                    + java.net.URLEncoder.encode(query + " filetype:bitmap", "UTF-8");
            JSONObject r = new JSONObject(httpGetText(api));
            JSONObject pages = r.optJSONObject("query") == null ? null
                    : r.optJSONObject("query").optJSONObject("pages");
            if (pages != null) {
                java.util.Iterator<String> keys = pages.keys();
                while (keys.hasNext()) {
                    JSONObject pg = pages.optJSONObject(keys.next());
                    JSONArray ii = pg == null ? null : pg.optJSONArray("imageinfo");
                    if (ii == null || ii.length() == 0) continue;
                    JSONObject info = ii.optJSONObject(0);
                    String mime = info.optString("mime", "");
                    if (!mime.startsWith("image/jpeg") && !mime.startsWith("image/png")) continue;
                    String u = info.optString("thumburl", "");
                    String title = pg.optString("title", "").toLowerCase(Locale.US);
                    if (title.contains("ai-generated") || title.contains("ai generated")
                            || title.contains("midjourney") || title.contains("dall-e")
                            || title.contains("stable diffusion")) continue;
                    if (!u.isEmpty()) urls.add(u);
                }
            }
        } catch (Exception ignored) {}
        if (urls.isEmpty()) try { // Openverse（CC 图库，免登录有额度）
            String api = "https://api.openverse.org/v1/images/?page_size=12&fields=url&license_type=all&q="
                    + java.net.URLEncoder.encode(query, "UTF-8");
            JSONObject r = new JSONObject(httpGetText(api));
            JSONArray results = r.optJSONArray("results");
            if (results != null) for (int i = 0; i < results.length(); i++) {
                String u = results.optJSONObject(i) == null ? ""
                        : results.optJSONObject(i).optString("url", "");
                if (u.startsWith("https://")) urls.add(u);
            }
        } catch (Exception ignored) {}
        java.util.Collections.shuffle(urls, rnd);
        // 搜不到真实图片就纯文字帖，绝不拿随机图/AI 图凑数（怡宝 2026-12-26）
        return urls;
    }

    private String httpGetText(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(10000); conn.setReadTimeout(15000);
        conn.setRequestProperty("User-Agent", "NiannianApp/7.12 (personal moments)");
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                conn.getInputStream(), StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder(); String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        } finally { conn.disconnect(); }
    }

    private File downloadMomentImage(String url, String id) {
        try {
            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(10000); conn.setReadTimeout(20000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "NiannianApp/7.12 (personal moments)");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) { conn.disconnect(); return null; }
            File dir = new File(getFilesDir(), "moment_images");
            if (!dir.exists()) dir.mkdirs();
            File out = new File(dir, id + ".img");
            long total = 0;
            try (InputStream is = conn.getInputStream(); FileOutputStream fos = new FileOutputStream(out)) {
                byte[] buf = new byte[8192]; int n;
                while ((n = is.read(buf)) != -1) {
                    total += n;
                    if (total > 3_000_000) { fos.close(); out.delete(); conn.disconnect(); return null; }
                    fos.write(buf, 0, n);
                }
            }
            conn.disconnect();
            BitmapFactory.Options opt = new BitmapFactory.Options();
            opt.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(out.getAbsolutePath(), opt);
            if (opt.outWidth < 100 || opt.outHeight < 100) { out.delete(); return null; }
            return out;
        } catch (Exception e) { return null; }
    }

    private String extractUrl(String text) {
        if (text == null) return "";
        int i = text.indexOf("http://");
        int j = text.indexOf("https://");
        int start = i < 0 ? j : (j < 0 ? i : Math.min(i, j));
        if (start < 0) return "";
        int end = start;
        while (end < text.length() && !Character.isWhitespace(text.charAt(end))) end++;
        return text.substring(start, end);
    }

    // 大图查看：双指缩放、双击放大/还原、放大后拖动、长按保存/取消、单击返回
    // 朋友圈与聊天图片共用此页
    /** 后台采样解码图片（file/content/http），最长边不超过 maxPx，失败返回 null。 */
    private Bitmap decodeSampled(String uri, int maxPx) {
        try {
            byte[] bytes;
            if (uri.startsWith("http")) {
                HttpURLConnection conn = (HttpURLConnection) new URL(uri).openConnection();
                conn.setConnectTimeout(10000); conn.setReadTimeout(20000);
                conn.setInstanceFollowRedirects(true);
                conn.setRequestProperty("User-Agent", "NiannianApp");
                try (InputStream is = conn.getInputStream();
                     java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream()) {
                    byte[] buf = new byte[16384]; int n;
                    while ((n = is.read(buf)) != -1) {
                        bos.write(buf, 0, n);
                        if (bos.size() > 12_000_000) break;
                    }
                    bytes = bos.toByteArray();
                } finally { conn.disconnect(); }
            } else {
                try (InputStream is = getContentResolver().openInputStream(Uri.parse(uri));
                     java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream()) {
                    if (is == null) return null;
                    byte[] buf = new byte[16384]; int n;
                    while ((n = is.read(buf)) != -1) {
                        bos.write(buf, 0, n);
                        if (bos.size() > 20_000_000) break;
                    }
                    bytes = bos.toByteArray();
                }
            }
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            int sample = 1;
            while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxPx)
                sample *= 2;
            BitmapFactory.Options opt = new BitmapFactory.Options();
            opt.inSampleSize = sample;
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length, opt);
        } catch (Exception e) { return null; }
    }

    private void showImageLightbox(int imageRes, String imageUri) {
        java.util.List<String> one = new ArrayList<>();
        if (imageUri != null && !imageUri.isEmpty()) one.add(imageUri);
        showImageLightboxGroup(imageRes, one, 0);
    }

    /** 大图查看（可一组）：左右滑看全组，单击退出回原位置，左边缘滑返回。 */
    private void showImageLightboxGroup(int imageRes, java.util.List<String> uris, int startIndex) {
        final java.util.List<String> group = uris == null ? new ArrayList<>() : uris;
        final int[] cur = {Math.max(0, Math.min(startIndex, Math.max(0, group.size() - 1)))};
        final String imageUri = group.isEmpty() ? "" : group.get(cur[0]);
        // 保存点开前的整页和朋友圈滚动位置：退出时原样恢复，不重建列表，
        // 不会卡回顶部（怡宝 12-31 凌晨反馈看图退出跳顶）
        lightboxReturnView = rootView;
        lightboxReturnScreen = screen;
        lightboxReturnCurrent = current;
        lightboxFromMoments = "moments".equals(screen);
        if (lightboxFromMoments && momentsScrollView != null)
            momentsRestoreY = momentsScrollView.getScrollY();
        screen = "lightbox";
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        final ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.MATRIX);
        img.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final TextView[] counterRef = {null};
        final Runnable[] fitRef = {null};
        final java.util.function.Consumer<String> loadOne = uri -> {
            if (uri == null || uri.isEmpty()) {
                if (imageRes != 0) img.setImageResource(imageRes);
                return;
            }
            // 后台采样解码（最长边约 1600px）：全尺寸主线程解码会让打开/退出卡住没反应
            new Thread(() -> {
                Bitmap bmp = decodeSampled(uri, 1600);
                runOnUiThread(() -> {
                    if (!"lightbox".equals(screen)) return;
                    if (bmp != null) img.setImageBitmap(bmp);
                    else if (imageRes != 0) img.setImageResource(imageRes);
                    if (fitRef[0] != null) fitRef[0].run();
                });
            }).start();
        };
        loadOne.accept(imageUri);
        final Matrix matrix = new Matrix();
        final float[] scale = {1f};
        final float[] baseScale = {1f};
        final boolean[] fitted = {false};
        Runnable fit = () -> {
            Drawable d = img.getDrawable();
            if (d == null || img.getWidth() == 0) return;
            int dw = d.getIntrinsicWidth(), dh = d.getIntrinsicHeight();
            if (dw <= 0 || dh <= 0) return;
            float sc = Math.min((float) img.getWidth() / dw, (float) img.getHeight() / dh);
            baseScale[0] = sc; scale[0] = 1f;
            matrix.reset();
            matrix.postScale(sc, sc);
            matrix.postTranslate((img.getWidth() - dw * sc) / 2f,
                    (img.getHeight() - dh * sc) / 2f);
            img.setImageMatrix(matrix);
            fitted[0] = true;
        };
        fitRef[0] = fit;
        img.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, orr, ob) -> {
            if (!fitted[0] || scale[0] == 1f) fit.run();
        });
        // 图片异步加载完后也要 fit 一次（解码完成 setImageBitmap 会触发 layout 监听）
        ScaleGestureDetector pinch = new ScaleGestureDetector(this,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override public boolean onScale(ScaleGestureDetector det) {
                        float ns = Math.max(1f, Math.min(6f, scale[0] * det.getScaleFactor()));
                        float f = ns / scale[0];
                        scale[0] = ns;
                        matrix.postScale(f, f, det.getFocusX(), det.getFocusY());
                        if (ns == 1f) fit.run(); else img.setImageMatrix(matrix);
                        return true;
                    }
                });
        final float[] last = new float[2];
        final Runnable[] pendingExit = {null};
        GestureDetector gestures = new GestureDetector(this,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override public boolean onDown(MotionEvent e) {
                        last[0] = e.getX(); last[1] = e.getY();
                        if (pendingExit[0] != null) img.removeCallbacks(pendingExit[0]);
                        return true;
                    }
                    @Override public boolean onScroll(MotionEvent e1, MotionEvent e2,
                            float dx, float dy) {
                        if (scale[0] > 1f) {
                            matrix.postTranslate(-dx, -dy);
                            img.setImageMatrix(matrix);
                        }
                        return true;
                    }
                    @Override public boolean onDoubleTap(MotionEvent e) {
                        if (scale[0] > 1.05f) { fit.run(); }
                        else {
                            scale[0] = 2.5f;
                            matrix.postScale(2.5f, 2.5f, e.getX(), e.getY());
                            img.setImageMatrix(matrix);
                        }
                        return true;
                    }
                    @Override public boolean onSingleTapUp(MotionEvent e) {
                        if (scale[0] <= 1.05f) {
                            // 180ms 内没第二下就退出；第二下按下会取消（双击放大不受影响）
                            pendingExit[0] = () -> {
                                if ("lightbox".equals(screen) && scale[0] <= 1.05f) goBack();
                            };
                            img.postDelayed(pendingExit[0], 180);
                        }
                        return true;
                    }
                    @Override public void onLongPress(MotionEvent e) {
                        new AlertDialog.Builder(MainActivity.this)
                                .setItems(new String[]{"保存到相册", "取消"}, (d, w) -> {
                                    if (w == 0) saveLightboxImage(img, imageRes,
                                            group.isEmpty() ? imageUri : group.get(cur[0]));
                                }).show();
                    }
                });
        final float[] downX = {0};
        img.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) downX[0] = e.getX();
            pinch.onTouchEvent(e);
            gestures.onTouchEvent(e);
            if (e.getAction() == MotionEvent.ACTION_UP && group.size() > 1
                    && scale[0] <= 1.05f && downX[0] > dp(28)) {
                float dx = e.getX() - downX[0];
                int next = cur[0];
                if (dx < -dp(56) && cur[0] < group.size() - 1) next = cur[0] + 1;
                else if (dx > dp(56) && cur[0] > 0) next = cur[0] - 1;
                if (next != cur[0]) {
                    cur[0] = next;
                    fitted[0] = false;
                    loadOne.accept(group.get(cur[0]));
                    if (counterRef[0] != null) counterRef[0].setText(
                            (cur[0] + 1) + "/" + group.size()
                                    + " · 左右滑看全组 · 单击退出 · 双击放大");
                }
            }
            return true;
        });
        root.addView(img);
        TextView hint = tv(group.size() > 1
                ? (cur[0] + 1) + "/" + group.size() + " · 左右滑看全组 · 单击退出 · 双击放大"
                : "双指或双击放大 · 长按保存", 12, Color.rgb(200, 200, 200), false);
        counterRef[0] = hint;
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hp.bottomMargin = dp(26);
        hint.setLayoutParams(hp);
        root.addView(hint);
        setRoot(root);
    }

    private void saveLightboxImage(ImageView img, int imageRes, String imageUri) {
        new Thread(() -> {
            Bitmap bmp = null;
            try {
                if (imageUri != null && imageUri.startsWith("file://"))
                    bmp = BitmapFactory.decodeFile(Uri.parse(imageUri).getPath());
                else if (imageUri != null && imageUri.startsWith("/"))
                    bmp = BitmapFactory.decodeFile(imageUri);
                else if (imageUri != null && imageUri.startsWith("content://"))
                    bmp = MediaStore.Images.Media.getBitmap(getContentResolver(), Uri.parse(imageUri));
                if (bmp == null && img.getDrawable() instanceof BitmapDrawable)
                    bmp = ((BitmapDrawable) img.getDrawable()).getBitmap();
                if (bmp == null && imageRes != 0)
                    bmp = BitmapFactory.decodeResource(getResources(), imageRes);
            } catch (Exception ignored) {}
            final Bitmap fb = bmp;
            runOnUiThread(() -> {
                if (fb == null) { toast("图片还没加载好，稍等再保存"); return; }
                try {
                    String url = MediaStore.Images.Media.insertImage(
                            getContentResolver(), fb, "念念图片", "");
                    toast(url != null ? "保存到相册啦" : "保存失败");
                } catch (Exception e) { toast("保存失败：" + shortError(e)); }
            });
        }).start();
    }


    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && getCurrentFocus() != null)
                imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        } catch (Exception ignored) {}
    }
    private void showKeyboard() {
        if (input == null) return;
        input.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
    }
    /** 微信逻辑：面板原地开合，不重建聊天页，滚动位置和草稿都不动。 */
    private void closeChatPanels() {
        emojiPanelOpen = false; plusPanelOpen = false;
        if (emojiPanelView != null && emojiPanelView.getParent() != null)
            ((ViewGroup) emojiPanelView.getParent()).removeView(emojiPanelView);
        if (plusPanelView != null && plusPanelView.getParent() != null)
            ((ViewGroup) plusPanelView.getParent()).removeView(plusPanelView);
        emojiPanelView = null; plusPanelView = null;
    }
    private void toggleEmojiPanel(Contact c) {
        if (emojiPanelOpen) { closeChatPanels(); showKeyboard(); return; }
        closeChatPanels();
        hideKeyboard();
        emojiPanelOpen = true;
        emojiPanelView = emojiPanel(c);
        if (chatRoot != null) chatRoot.addView(emojiPanelView);
        scrollBottom();
    }
    private void togglePlusPanel(Contact c) {
        if (plusPanelOpen) { closeChatPanels(); return; }
        closeChatPanels();
        hideKeyboard();
        plusPanelOpen = true;
        plusPanelView = plusPanel(c);
        if (chatRoot != null) chatRoot.addView(plusPanelView);
        scrollBottom();
    }
    /** 微信加号面板：网格入口，和表情盘等高切换不跳动。 */
    private LinearLayout plusPanel(Contact c) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        if (glassTheme()) panel.setBackground(glassBar()); else panel.setBackgroundColor(Color.rgb(247,247,247));
        panel.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(300)));
        panel.setPadding(dp(18), dp(20), dp(18), dp(10));
        String[][] items = {{"◎","拍摄"},{"▦","相册"},{"✎","让他画一张"}};
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (String[] it : items) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setLayoutParams(new LinearLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView icon = tv(it[0], 26, TEXT, false);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(glassTheme() ? glassState(16, 200) : round(Color.WHITE, 14));
            icon.setLayoutParams(new LinearLayout.LayoutParams(dp(60), dp(60)));
            cell.addView(icon);
            TextView label = tv(it[1], 13, GREY, false);
            label.setGravity(Gravity.CENTER);
            label.setPadding(0, dp(7), 0, 0);
            cell.addView(label);
            cell.setOnClickListener(v -> {
                closeChatPanels();
                if ("拍摄".equals(it[1])) showCaptureSheet(c);
                else if ("相册".equals(it[1])) {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("image/*");
                    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                            | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                    try { startActivityForResult(intent, 1007); }
                    catch (Exception e) { toast("相册打不开"); }
                } else {
                    EditText promptInput = new EditText(this);
                    promptInput.setHint("想让他画什么？");
                    new AlertDialog.Builder(this).setTitle("让他画一张")
                            .setView(promptInput)
                            .setPositiveButton("画", (d2, w2) -> {
                                String prompt = promptInput.getText().toString().trim();
                                if (!prompt.isEmpty()) generateAndSendImage(c, prompt);
                            }).setNegativeButton("取消", null).show();
                }
            });
            row.addView(cell);
        }
        panel.addView(row);
        return panel;
    }
    /** 引用摘要：表情/图片/视频/语音显示占位，文字截断。 */
    private String quoteSummary(String text) {
        if (text == null) return "";
        String q = text.replaceAll("\\[表情包:[^\\]]+\\]", "[表情]")
                .replaceAll("\\[图片表情\\]\\S*", "[表情]")
                .replaceAll("\\[图片\\][^ ]*", "[图片]")
                .replaceAll("\\[视频\\]\\S*", "[视频]")
                .replaceAll("\\|{2,}", " ").replace("\n", " ").trim();
        return q.length() > 60 ? q.substring(0, 60) + "…" : q;
    }

    private void putQuote(JSONObject o, QuoteRef q) {
        if (q == null || !q.valid()) return;
        try {
            o.put("quoteSenderId", q.senderId);
            o.put("quoteSenderName", q.senderName);
            o.put("quoteText", q.text);
            o.put("quoteTime", q.time);
            o.put("quoteIndex", q.index);
        } catch (Exception ignored) {}
    }

    private QuoteRef quoteOf(JSONObject o) {
        if (o == null) return null;
        String qt = o.optString("quoteText", "");
        if (!qt.isEmpty()) return new QuoteRef(o.optString("quoteSenderId", ""),
                o.optString("quoteSenderName", ""), qt,
                o.optLong("quoteTime", 0), o.optInt("quoteIndex", -1));
        // 旧版引用拼在正文「…」\n 里：显示时拆成引用块
        String content = o.optString("content", "");
        if (content.startsWith("「")) {
            int end = content.indexOf("」\n");
            if (end > 1) return new QuoteRef("", "",
                    content.substring(1, end), 0, -1);
        }
        return null;
    }

    private String stripLegacyQuote(String content) {
        if (content != null && content.startsWith("「")) {
            int end = content.indexOf("」\n");
            if (end > 1) return content.substring(end + 2);
        }
        return content == null ? "" : content;
    }

    private void setBubbleQuote(QuoteRef q) {
        bubbleQuoteName = q == null ? "" : q.senderName;
        bubbleQuoteText = q == null ? "" : q.text;
        bubbleQuoteTime = q == null ? 0 : q.time;
        bubbleQuoteIndex = q == null ? -1 : q.index;
    }

    /** 微信式引用块：气泡下方灰块「名字：原话」，点击跳转原消息并高亮。 */
    private View wrapWithQuote(View content, boolean mine, String qName,
                               String qText, long qTime, int qIndex) {
        if (qText == null || qText.isEmpty()) return content;
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(mine ? Gravity.END : Gravity.START);
        col.addView(content);
        String label = (qName == null || qName.isEmpty() ? "" : qName + "：")
                + quoteSummary(qText);
        TextView qv = tv(label, 13, GREY, false);
        qv.setMaxWidth(dp(262));
        qv.setMaxLines(2);
        qv.setEllipsize(android.text.TextUtils.TruncateAt.END);
        qv.setBackground(round(glassTheme()
                ? Color.argb(170, 238, 242, 245) : Color.rgb(240, 240, 240), 6));
        qv.setPadding(dp(9), dp(6), dp(9), dp(6));
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        qp.topMargin = dp(4);
        qv.setLayoutParams(qp);
        qv.setContentDescription("引用" + label + "，点击跳转原消息");
        qv.setOnClickListener(v -> jumpToQuoted(qTime, qIndex, qText));
        col.addView(qv);
        return col;
    }

    /** 点引用块跳回原消息：按时间+下标定位行，滚动并闪烁高亮。 */
    private void jumpToQuoted(long qTime, int qIndex, String qText) {
        if (msgBox == null || msgScroll == null) return;
        View target = null;
        if (qTime > 0) {
            // 删除消息会让下标平移：先按时间在当前历史里重定位下标，再精确匹配行
            int curIndex = qIndex;
            if (current != null) {
                JSONArray hh = history(current.id);
                for (int i = 0; i < hh.length(); i++) {
                    JSONObject o = hh.optJSONObject(i);
                    if (o != null && o.optLong("time", 0) == qTime) { curIndex = i; break; }
                }
            }
            for (int i = 0; i < msgBox.getChildCount(); i++) {
                Object tag = msgBox.getChildAt(i).getTag();
                if (tag != null && tag.toString().equals("msg:" + qTime + ":" + curIndex)) {
                    target = msgBox.getChildAt(i); break;
                }
            }
        }
        if (target == null) { toast("原消息找不到了"); return; }
        final View tv2 = target;
        msgScroll.post(() -> {
            msgScroll.smoothScrollTo(0, Math.max(0, tv2.getTop() - dp(90)));
            int[] flashes = {0};
            Runnable flash = new Runnable() {
                public void run() {
                    tv2.setBackgroundColor(flashes[0] % 2 == 0
                            ? Color.rgb(255, 243, 180) : Color.TRANSPARENT);
                    if (++flashes[0] < 6) tv2.postDelayed(this, 260);
                    else tv2.setBackgroundColor(Color.TRANSPARENT);
                }
            };
            flash.run();
        });
    }

    /** 微信引用：输入框上方引用条，可取消，发送时带上引用。 */
    private void showQuoteBar(String text) { showQuoteBar(text, "", "", 0, -1); }

    private void showQuoteBar(String text, String senderName, String senderId,
                              long msgTime, int msgIndex) {
        quoteText = text;
        quoteSenderName = senderName == null ? "" : senderName;
        quoteSenderId = senderId == null ? "" : senderId;
        quoteMsgTime = msgTime;
        quoteMsgIndex = msgIndex;
        if (quoteBarView != null && quoteBarView.getParent() != null)
            ((ViewGroup) quoteBarView.getParent()).removeView(quoteBarView);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(glassTheme() ? Color.argb(200, 248, 251, 253) : Color.rgb(240,240,240));
        bar.setPadding(dp(14), dp(7), dp(8), dp(7));
        String q = quoteSummary(text);
        if (q.length() > 42) q = q.substring(0, 42) + "…";
        TextView t = tv("引用" + (quoteSenderName.isEmpty() ? "" : " " + quoteSenderName)
                + "：" + q, 13, GREY, false);
        t.setSingleLine(true);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(t);
        TextView x = tv("✕", 15, GREY, false);
        x.setGravity(Gravity.CENTER);
        x.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(30)));
        x.setOnClickListener(v -> clearQuote());
        bar.addView(x);
        quoteBarView = bar;
        if (chatRoot != null) {
            int idx = chatRoot.getChildCount();
            // 插在输入栏上方（面板若开着在最后，引用条在面板之上、输入栏之下也可）
            chatRoot.addView(bar, Math.max(0, idx - ((emojiPanelOpen || plusPanelOpen) ? 2 : 1)));
        }
        showKeyboard();
    }
    private void clearQuote() {
        quoteText = ""; quoteSenderName = ""; quoteSenderId = "";
        quoteMsgTime = 0; quoteMsgIndex = -1;
        if (quoteBarView != null && quoteBarView.getParent() != null)
            ((ViewGroup) quoteBarView.getParent()).removeView(quoteBarView);
        quoteBarView = null;
    }

    private void openChatKeepPanel(Contact c) {
        String draft = input == null ? "" : input.getText().toString();
        openChat(c);
        if (input != null) {
            input.setText(draft);
            input.setSelection(draft.length());
        }
    }

    private LinearLayout emojiPanel(Contact c) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        if (glassTheme()) panel.setBackground(glassBar()); else panel.setBackgroundColor(Color.rgb(247, 247, 247));
        panel.setPadding(dp(10), dp(8), dp(10), dp(10));

        java.util.List<String> tabs = new java.util.ArrayList<>();
        tabs.add("🔍"); tabs.add("😀"); tabs.add("♡");
        // 不再单设「我的」：那几张大眼猫已并入大眼灰猫套系，我乖乖的并入森贝儿Milo
        try {
            java.util.Iterator<String> keys = stickerCatalog().keys();
            while (keys.hasNext()) tabs.add(keys.next());
        } catch (Exception ignored) {}
        // 套系顺序：长按拖拽排的顺序持久保存，新套系自动排到后面
        try {
            String saved = prefs.getString("sticker_tab_order", "");
            if (saved != null && !saved.isEmpty()) {
                java.util.List<String> rest = new java.util.ArrayList<>(tabs.subList(3, tabs.size()));
                java.util.List<String> ordered = new java.util.ArrayList<>();
                for (String name : saved.split("\n"))
                    if (!ordered.contains(name) && rest.remove(name)) ordered.add(name);
                ordered.addAll(rest);
                tabs.subList(3, tabs.size()).clear();
                tabs.addAll(ordered);
            }
        } catch (Exception ignored) {}

        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setGravity(Gravity.CENTER_VERTICAL);
        tabScroll.addView(tabRow);
        panel.addView(tabScroll);

        panel.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(300)));
        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                // 点空白处（没命中表情格子）时事件直接落到这里，
                // 同样要能左右划切套系，不能只靠 intercept。
                if (!swipeLocked[0]) {
                    if (e.getAction() == MotionEvent.ACTION_DOWN) {
                        swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                        swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        float dx0 = e.getRawX() - swipeDown[0];
                        float dy0 = e.getRawY() - swipeDown[1];
                        if (Math.abs(dx0) > dp(6) && Math.abs(dx0) > Math.abs(dy0) * 1.05f) {
                            swipeLocked[0] = true;
                        } else if (Math.abs(dy0) > dp(6)) {
                            return super.onTouchEvent(e); // 竖滑交给滚动
                        } else return true;
                    } else return super.onTouchEvent(e);
                }
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setFillViewport(true);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(box);
        panel.addView(scroll);

        java.util.List<View> tabViews = new java.util.ArrayList<>();
        // 选中标签明显化：深色胶囊底+白字加粗；未选中灰字无底。
        // 不能用 LayerDrawable+InsetDrawable 做指示条：setBackground 会把
        // inset 当 padding 应用，白字正好压在白条上看不见，标签还变大。
        java.util.function.BiConsumer<View, Boolean> styleTab = (v, sel) -> {
            v.setSelected(sel);
            if (sel) {
                GradientDrawable pill = new GradientDrawable();
                pill.setColor(Color.rgb(38, 44, 52));
                pill.setCornerRadius(dp(18));
                v.setBackground(pill);
                v.setPadding(dp(12), dp(7), dp(12), dp(7));
                if (v instanceof ImageView) v.setPadding(dp(8), dp(6), dp(8), dp(6));
                if (v instanceof TextView) {
                    ((TextView) v).setTextColor(Color.WHITE);
                    ((TextView) v).setTypeface(Typeface.DEFAULT_BOLD);
                    ((TextView) v).setGravity(Gravity.CENTER);
                }
                if (v instanceof ImageView) ((ImageView) v).setColorFilter(Color.WHITE);
            } else {
                v.setBackgroundColor(Color.TRANSPARENT);
                v.setPadding(dp(12), dp(7), dp(12), dp(7));
                if (v instanceof ImageView) v.setPadding(dp(8), dp(6), dp(8), dp(6));
                if (v instanceof TextView) {
                    ((TextView) v).setTextColor(GREY);
                    ((TextView) v).setTypeface(Typeface.DEFAULT);
                    ((TextView) v).setGravity(Gravity.CENTER);
                }
                if (v instanceof ImageView) ((ImageView) v).clearColorFilter();
            }
        };
        for (String tab : tabs) {
            View t;
            int iconRes = "🔍".equals(tab) ? R.drawable.icon_stk_search
                    : "😀".equals(tab) ? R.drawable.icon_stk_smile
                    : "♡".equals(tab) ? R.drawable.icon_stk_heart : 0;
            if (iconRes != 0) {
                ImageView iv = new ImageView(this);
                iv.setImageResource(iconRes);
                iv.setContentDescription("🔍".equals(tab) ? "表情搜索"
                        : "😀".equals(tab) ? "表情" : "收藏");
                iv.setPadding(dp(8), dp(6), dp(8), dp(6));
                iv.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(44), dp(36));
                ilp.gravity = Gravity.CENTER_VERTICAL;
                iv.setLayoutParams(ilp);
                t = iv;
            } else {
                TextView tvv = tv(tab, 14, GREY, false);
                tvv.setPadding(dp(12), dp(7), dp(12), dp(7));
                tvv.setGravity(Gravity.CENTER);
                tvv.setSingleLine(true);
                tvv.setMaxWidth(dp(160));
                tvv.setEllipsize(android.text.TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
                tlp.gravity = Gravity.CENTER_VERTICAL;
                tvv.setLayoutParams(tlp);
                t = tvv;
            }
            tabViews.add(t);
            tabRow.addView(t);
        }
        final int[] curTab = curTabRef;
        java.util.function.IntConsumer selectTab = idx -> {
            if (idx < 0 || idx >= tabs.size()) return;
            curTab[0] = idx;
            for (int k = 0; k < tabViews.size(); k++) styleTab.accept(tabViews.get(k), k == idx);
            final View ft2 = tabViews.get(idx);
            // 选中标签自动滚动到标签栏正中间
            tabScroll.post(() -> tabScroll.smoothScrollTo(Math.max(0,
                    ft2.getLeft() + ft2.getWidth() / 2 - tabScroll.getWidth() / 2), 0));
            showEmojiTab(c, box, tabs.get(idx));
            scroll.scrollTo(0, 0);
        };
        selectTabRef[0] = selectTab;
        for (int i = 0; i < tabViews.size(); i++) {
            // 按当前下标选（拖拽排序后下标会变，不能用创建时捕获的）
            tabViews.get(i).setOnClickListener(v -> selectTab.accept(tabViews.indexOf(v)));
        }
        // 长按套系拖拽排序：连续跟手，松手落到最近位置（前3个搜索/表情/收藏固定）
        final View[] dragView = {null};
        final float[] dragStartRawX = {0};
        final float[] lastDownRawX = {0};
        final int[] dragFrom = {-1};
        final int[] dragTarget = {-1};
        final java.util.List<Integer> dragLefts = new java.util.ArrayList<>();
        final java.util.List<Integer> dragWidths = new java.util.ArrayList<>();
        final int[] dragStartScroll = {0};
        final float[] dragLastRawX = {0};
        final Runnable[] edgeTask = {null};
        for (int i = 3; i < tabViews.size(); i++) {
            View tv3 = tabViews.get(i);
            // 手动长按判定：按下先禁止父容器拦截，否则横向滚动容器抢走 MOVE，
            // 长按永远触发不了（真机拖不动的根因）。移动超阈值且未触发长按时
            // 取消计时并放行父容器滚动；触发后全程跟手拖。
            final float[] downRaw = {0, 0};
            final float[] lastRawX = {0};
            final boolean[] longFired = {false};
            final Runnable[] longTask = {null};
            tv3.setOnTouchListener((v, e) -> {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN: {
                        downRaw[0] = e.getRawX(); downRaw[1] = e.getRawY();
                        lastRawX[0] = e.getRawX(); longFired[0] = false;
                        tabScroll.requestDisallowInterceptTouchEvent(true);
                        longTask[0] = () -> {
                            longFired[0] = true;
                            dragView[0] = v;
                            dragStartRawX[0] = lastRawX[0]; dragLastRawX[0] = lastRawX[0];
                            dragStartScroll[0] = tabScroll.getScrollX();
                            dragFrom[0] = tabViews.indexOf(v);
                            dragTarget[0] = dragFrom[0];
                            dragLefts.clear(); dragWidths.clear();
                            for (View tv4 : tabViews) {
                                dragLefts.add(tv4.getLeft());
                                dragWidths.add(tv4.getWidth());
                            }
                            v.setScaleX(1.18f); v.setScaleY(1.18f);
                            v.setElevation(dp(6));
                            styleTab.accept(v, true);
                            try {
                                android.os.Vibrator vib = (android.os.Vibrator) getSystemService(VIBRATOR_SERVICE);
                                if (vib != null) vib.vibrate(30);
                            } catch (Exception ignored) {}
                            toast("拖到哪松手就放哪");
                        };
                        v.postDelayed(longTask[0], 350);
                        return true;
                    }
                    case MotionEvent.ACTION_MOVE: {
                        lastRawX[0] = e.getRawX();
                        if (!longFired[0]) {
                            if (Math.abs(e.getRawX() - downRaw[0]) > dp(10)
                                    || Math.abs(e.getRawY() - downRaw[1]) > dp(10)) {
                                if (longTask[0] != null) v.removeCallbacks(longTask[0]);
                                tabScroll.requestDisallowInterceptTouchEvent(false);
                            }
                            return true;
                        }
                        if (dragView[0] != v) return true;
                        dragLastRawX[0] = e.getRawX();
                        float tx = e.getRawX() - dragStartRawX[0]
                                + (tabScroll.getScrollX() - dragStartScroll[0]);
                        v.setTranslationX(tx);
                        float center = dragLefts.get(dragFrom[0]) + tx
                                + dragWidths.get(dragFrom[0]) / 2f;
                        int target = 3;
                        for (int k = 3; k < tabViews.size(); k++) {
                            if (k == dragFrom[0]) continue;
                            if (center > dragLefts.get(k) + dragWidths.get(k) / 2f) target++;
                        }
                        target = Math.max(3, Math.min(tabViews.size() - 1, target));
                        if (target != dragTarget[0]) {
                            dragTarget[0] = target;
                            for (int k = 3; k < tabViews.size(); k++) {
                                if (k == dragFrom[0]) continue;
                                float shift = 0;
                                if (dragFrom[0] < target && k > dragFrom[0] && k <= target)
                                    shift = -dragWidths.get(dragFrom[0]);
                                else if (dragFrom[0] > target && k >= target && k < dragFrom[0])
                                    shift = dragWidths.get(dragFrom[0]);
                                tabViews.get(k).animate().translationX(shift).setDuration(130).start();
                            }
                        }
                        // 边缘持续自动滚动：手指停在边缘也滚，滚动量补偿进
                        // translationX，拖拽视图始终跟手不消失
                        if (edgeTask[0] == null) {
                            edgeTask[0] = new Runnable() {
                                public void run() {
                                    if (dragView[0] == null) { edgeTask[0] = null; return; }
                                    int[] loc = new int[2];
                                    tabScroll.getLocationOnScreen(loc);
                                    int dx = 0;
                                    if (dragLastRawX[0] < loc[0] + dp(52)) dx = -dp(10);
                                    else if (dragLastRawX[0] > loc[0] + tabScroll.getWidth() - dp(52)) dx = dp(10);
                                    if (dx != 0) {
                                        int before = tabScroll.getScrollX();
                                        tabScroll.scrollBy(dx, 0);
                                        int moved = tabScroll.getScrollX() - before;
                                        if (moved != 0 && dragView[0] != null)
                                            dragView[0].setTranslationX(dragView[0].getTranslationX() + moved);
                                    }
                                    tabScroll.postDelayed(this, 16);
                                }
                            };
                            tabScroll.post(edgeTask[0]);
                        }
                        return true;
                    }
                    case MotionEvent.ACTION_UP: {
                        if (longTask[0] != null) v.removeCallbacks(longTask[0]);
                        tabScroll.requestDisallowInterceptTouchEvent(false);
                        if (!longFired[0]) { v.performClick(); return true; }
                        int from = dragFrom[0], to = dragTarget[0];
                        dragView[0] = null; longFired[0] = false;
                        for (View tv4 : tabViews) { tv4.animate().cancel(); tv4.setTranslationX(0); }
                        v.setScaleX(1f); v.setScaleY(1f); v.setElevation(0);
                        if (from >= 3 && to >= 3 && from != to) {
                            String name = tabs.remove(from); tabs.add(to, name);
                            tabViews.remove(from); tabViews.add(to, v);
                            tabRow.removeView(v); tabRow.addView(v, to);
                            if (curTab[0] == from) curTab[0] = to;
                            else if (from < curTab[0] && to >= curTab[0]) curTab[0]--;
                            else if (from > curTab[0] && to <= curTab[0]) curTab[0]++;
                        }
                        StringBuilder sb = new StringBuilder();
                        for (int k = 3; k < tabs.size(); k++) {
                            if (sb.length() > 0) sb.append("\n");
                            sb.append(tabs.get(k));
                        }
                        prefs.edit().putString("sticker_tab_order", sb.toString()).apply();
                        tabRow.requestLayout();
                        selectTab.accept(tabViews.indexOf(v));
                        return true;
                    }
                    case MotionEvent.ACTION_CANCEL: {
                        if (longTask[0] != null) v.removeCallbacks(longTask[0]);
                        tabScroll.requestDisallowInterceptTouchEvent(false);
                        dragView[0] = null; longFired[0] = false;
                        for (View tv4 : tabViews) { tv4.animate().cancel(); tv4.setTranslationX(0); }
                        v.setScaleX(1f); v.setScaleY(1f); v.setElevation(0);
                        selectTab.accept(curTab[0]); // 恢复当前套系高亮
                        return true;
                    }
                }
                return true;
            });
        }
        selectTab.accept(3);
        return panel;
    }


    // ===== 表情智能搜索：情绪簇同义词 / 套系名 / 拼音首字母 / 模糊容错 / 相近推荐 =====
    private static final String[][] EMOTION_CLUSTERS = {
        {"爱你", "爱", "心动", "比心", "抱抱", "亲亲", "喜欢", "想你", "爱心", "mua", "贴贴", "表白", "玫瑰", "抱", "亲", "捧脸", "电晕你"},
        {"开心", "高兴", "快乐", "笑", "嘻嘻", "兴奋", "大笑", "哈哈", "愉快", "眯眼笑"},
        {"委屈", "哭", "流泪", "泪眼", "难过", "伤心", "眼泪", "哭泣", "没事呀", "对不起", "可怜", "强撑"},
        {"想你", "思念", "想念", "惦记", "好想你", "爱心", "亲亲", "喜欢", "mua", "贴贴"},
        {"生气", "愤怒", "不满", "火焰", "拳头", "揍", "怒", "气死", "冒烟", "猫怒"},
        {"晚安", "困", "睡觉", "疲惫", "犯困", "累", "睡", "zzz", "躺平", "休息", "夜晚", "趴着"},
        {"谢谢", "感恩", "感谢", "感激", "鞠躬", "双手合十", "非常感谢"},
        {"加油", "努力", "奋斗", "冲", "坚持", "头巾", "学习"},
        {"震惊", "惊讶", "吓", "惊呆", "张嘴", "oi", "诶", "灵魂出窍", "吓哭了"},
        {"害羞", "脸红", "偷看", "羞", "捂嘴", "陶醉"},
        {"撒娇", "卖萌", "可爱", "呆萌", "乖巧", "大眼睛", "嘟嘴", "眨眼", "乖"},
        {"拒绝", "不要", "No", "不行", "STOP", "停止", "摇头", "不吃这一套", "切", "不屑"},
        {"收到", "OK", "好的", "yes", "同意", "敬礼", "认真", "一键跟随", "跟随", "包在我身上", "靠谱", "点赞", "绝了"},
        {"无语", "疑惑", "问号", "沉默", "发呆", "嫌弃", "扶额", "呵呵", "淡定", "无奈", "服了"},
        {"饿", "吃", "饭", "馋", "吃东西", "饭碗", "包子", "饿饿饭饭", "喝汤"},
        {"摸头", "拍拍", "安慰", "抱抱", "贴贴", "拥抱", "依偎", "被摸头"},
        {"傲娇", "拒绝", "不满", "偷看", "生气", "切", "不屑", "得意", "酷"},
        {"抱抱", "贴贴", "拥抱", "依偎", "抱", "抱爱心"},
        {"崩溃", "抓狂", "累", "瘫倒", "已燃尽", "没电", "脑子已经无法运作了", "emo", "不得劲"},
        {"疑惑", "问号", "不解", "思考", "哈", "歪头", "察觉", "怀疑"},
    };

    private String pinyinInitials(String text) {
        String map = "爱a你n心x动d比b抱b亲q喜x欢h想x开k高g兴x快k乐l笑x委w屈q哭k流l泪l难n过g伤s生s气q晚w安a困k睡s觉j谢x感g恩e加j油y震z惊j害h羞x撒s娇j拒j绝j收s到d这z狗g小x熊x水s豚t噜l音y符f布b丁d河h马m猫m白b黑h灰h团t子z线x条t眼y镜j玩w偶o米m色s真z贴t圆y脸l简j笔b其q他t卖m萌m无w语y摸m头t傲a抱b拍p慰w拥y依y偎w饿e吃c饭f馋c包b手s掌z指z看k盯d星x乖g巧q睡s躺t平p休x息x夜y趴p站z立l走z跑p跳t舞w唱c歌g玩w游y戏x书s学x习x工g作z电d脑n手s机j玫m瑰g花h红h粉f蓝l绿l黄y紫z橙c金j闪s光g太t阳y月y星x梦m想x念n思s惦d记j表b白b捧p电d晕y举j市s场c购g物w眯m张z嘴z泡p澡z洗x浴y缸g破p墙q探t出c发f呆d抱b枕z闭b盆p玩w侧c歪w背b影y屁p股g滑h梯t吐t舌s搞g怪g做z鬼g脸l淡d定d冷l静j默m契q脑n法f桀j阴y险x点d群q复f制z墨m酷k流l汗h灵l魂h出c窍q墨m镜j头t巾j努n力l奋f斗d余y额e穷q饿e碗w厨c师s端d锅g乱l粥z跟g随s路l过g准z备b更g坏h俺a不b得d劲j黑h底d看k饿e饭f非f常c乱l一y锅g粥z包b身s上s燃r尽j摸m头t玫m瑰g呜w哇w玩w偶o包b身s上s啪p嗒d趴p我w想x跟g你n好h停t止z手s掌z好h想x你n诶e互h相x指z脑n子z已y经j无w法f运y作z了l学x习x写x字z书s本b顶d书s噢o抱b着z激j动d大d眼y睛j泪l眼y卖m萌m可k怜l酷k得d意y闪s光g跳t服f了l趴p下x流l泪l无w奈n问w号h思s考k勉m强q敷f衍y嘶s溜l舔t坏h笑x挑t衅x扶f额e疲p惫b嫌x弃q是s我w的d伸s手s感g恩e躺t下x双s手s合h十s收r到d敬j礼l认r真z睡s觉j趴p着z察c觉j盯d怀h疑y跑p了l太t阳y挥h手s溜l捂w嘴z抱b抱b开k心x脸l红h哈h歪w头t切q坐z着z不b屑x冒m烟y叉c腰y愤f怒n";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if ((ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z')) { sb.append(Character.toLowerCase(ch)); continue; }
            int idx = map.indexOf(ch);
            if (idx >= 0 && idx + 1 < map.length()) sb.append(map.charAt(idx + 1));
        }
        return sb.toString();
    }

    private boolean isSubsequence(String q, String text) {
        int i = 0;
        for (int j = 0; j < text.length() && i < q.length(); j++)
            if (q.charAt(i) == text.charAt(j)) i++;
        return i == q.length();
    }

    private int editDistance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] cur = new int[b.length() + 1];
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            prev = cur;
        }
        return prev[b.length()];
    }

    private void searchStickers(String qRaw, java.util.List<String> out, boolean[] approx) {
        String q = qRaw.trim().toLowerCase();
        if (q.isEmpty()) return;
        // 情绪簇展开
        java.util.LinkedHashSet<String> terms = new java.util.LinkedHashSet<>();
        terms.add(qRaw.trim());
        for (String[] cluster : EMOTION_CLUSTERS) {
            boolean hit = false;
            for (String w : cluster)
                if (w.equals(qRaw.trim()) || (qRaw.trim().length() >= 2 && w.contains(qRaw.trim()))
                        || (w.length() >= 2 && qRaw.trim().contains(w))) { hit = true; break; }
            if (hit) for (String w : cluster) terms.add(w);
        }
        boolean pinyinQuery = q.matches("[a-z]+");
        java.util.Map<String, Integer> score = new java.util.HashMap<>();
        java.util.Map<String, String> allTags = new java.util.LinkedHashMap<>();
        String[][] mine = {{"我乖乖的", "乖巧 乖 卖萌 撒娇 可爱"}, {"抱爱心", "爱心 喜欢 抱 抱抱 爱你 心动"},
                {"拍拍", "拍拍 安慰 摸头 抱抱"}, {"星星眼", "星星眼 期待 崇拜 开心"},
                {"心动", "心动 喜欢 爱心 爱你 亲亲"}, {"盯", "盯 看 偷看 害羞"}};
        for (String[] m : mine) allTags.put(m[0], m[1]);
        try {
            JSONObject tags = stickerTags();
            java.util.Iterator<String> keys = tags.keys();
            while (keys.hasNext()) { String n = keys.next(); allTags.put(n, tags.optString(n)); }
        } catch (Exception ignored) {}
        // 套系名搜：组名/别名命中整组
        java.util.Map<String, String[]> aliases = new java.util.HashMap<>();
        aliases.put("这狗", new String[]{"这狗"});
        aliases.put("开开", new String[]{"小熊开开"});
        aliases.put("小熊", new String[]{"小熊开开"});
        aliases.put("水豚", new String[]{"水豚噜噜"});
        aliases.put("噜噜", new String[]{"水豚噜噜"});
        aliases.put("音符", new String[]{"黑白猫"});
        aliases.put("布丁", new String[]{"黑白猫"});
        aliases.put("黑白", new String[]{"黑白猫"});
        aliases.put("线条", new String[]{"线条小狗"});
        aliases.put("大眼", new String[]{"大眼灰猫"});
        aliases.put("森贝儿", new String[]{"森贝儿Milo"});
        aliases.put("河马", new String[]{"水豚噜噜"});
        try {
            JSONObject cat = stickerCatalog();
            java.util.Iterator<String> gkeys = cat.keys();
            java.util.List<String> groupsHit = new java.util.ArrayList<>();
            while (gkeys.hasNext()) {
                String g = gkeys.next();
                if (g.contains(qRaw.trim()) || qRaw.trim().contains(g)) groupsHit.add(g);
            }
            if (aliases.containsKey(qRaw.trim()))
                for (String g : aliases.get(qRaw.trim())) if (!groupsHit.contains(g)) groupsHit.add(g);
            for (String g : groupsHit) {
                JSONArray arr = cat.optJSONArray(g);
                if (arr != null) for (int i = 0; i < arr.length(); i++)
                    score.put(arr.optString(i), Math.max(score.containsKey(arr.optString(i)) ? score.get(arr.optString(i)) : 0, 90));
            }
        } catch (Exception ignored) {}
        for (java.util.Map.Entry<String, String> e : allTags.entrySet()) {
            String name = e.getKey(), tag = e.getValue();
            int sc = score.containsKey(name) ? score.get(name) : 0;
            if (name.contains(qRaw.trim())) sc = Math.max(sc, 95);
            for (String term : terms) {
                if (tag.contains(term)) sc = Math.max(sc, term.equals(qRaw.trim()) ? 80 : 60);
                if (name.contains(term)) sc = Math.max(sc, 70);
            }
            if (pinyinQuery && q.length() >= 2) {
                if (pinyinInitials(name).startsWith(q) || isSubsequence(q, pinyinInitials(name))) sc = Math.max(sc, 55);
                for (String tok : tag.split(" "))
                    if (pinyinInitials(tok).startsWith(q)) { sc = Math.max(sc, 50); break; }
            }
            if (sc == 0 && qRaw.trim().length() >= 2) {
                if (isSubsequence(qRaw.trim(), name) || isSubsequence(qRaw.trim(), tag)) sc = 30;
                else {
                    for (String tok : tag.split(" "))
                        if (Math.abs(tok.length() - qRaw.trim().length()) <= 1
                                && editDistance(qRaw.trim(), tok) <= 1) { sc = 25; break; }
                }
            }
            if (sc > 0) score.put(name, sc);
        }
        java.util.List<String> ranked = new java.util.ArrayList<>(score.keySet());
        java.util.Collections.sort(ranked, (a, b) -> score.get(b) - score.get(a));
        if (ranked.size() > 40) ranked = ranked.subList(0, 40);
        out.addAll(ranked);
        // 相近推荐：结果太少时按标签重叠补几张
        if (out.size() < 6) {
            approx[0] = true;
            java.util.Set<String> seedTokens = new java.util.HashSet<>(terms);
            for (String n : new java.util.ArrayList<>(out)) {
                String t = allTags.get(n);
                if (t != null) for (String tok : t.split(" ")) seedTokens.add(tok);
            }
            java.util.Map<String, Integer> rec = new java.util.HashMap<>();
            for (java.util.Map.Entry<String, String> e : allTags.entrySet()) {
                if (out.contains(e.getKey())) continue;
                int overlap = 0;
                for (String tok : e.getValue().split(" ")) if (seedTokens.contains(tok)) overlap++;
                if (overlap > 0) rec.put(e.getKey(), overlap);
            }
            java.util.List<String> recRanked = new java.util.ArrayList<>(rec.keySet());
            java.util.Collections.sort(recRanked, (a, b) -> rec.get(b) - rec.get(a));
            for (String n : recRanked) {
                if (out.size() >= 12) break;
                out.add(n);
            }
            if (out.isEmpty()) {
                // 实在没有：给一组常用情绪的
                for (String n : new String[]{"心动", "抱爱心", "我乖乖的", "拍拍", "星星眼", "盯"})
                    if (!out.contains(n)) out.add(n);
            }
        }
    }

    private void showEmojiTab(Contact c, LinearLayout box, String tab) {
        box.removeAllViews();
        if ("🔍".equals(tab)) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            EditText query = new EditText(this);
            query.setHint("搜索表情");
            query.setSingleLine(true);
            query.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(query);
            TextView onlineBtn = tv("联网搜", 14, Color.rgb(90, 110, 135), true);
            onlineBtn.setPadding(dp(12), dp(7), dp(12), dp(7));
            onlineBtn.setBackground(round(Color.argb(160, 226, 233, 240), 999));
            row.addView(onlineBtn);
            box.addView(row);
            LinearLayout results = new LinearLayout(this);
            results.setOrientation(LinearLayout.VERTICAL);
            box.addView(results);
            // 本地搜索只按每张表情的真实内容/图上文字标签匹配，不靠分类
            Runnable doSearch = () -> {
                results.removeAllViews();
                String q = query.getText().toString().trim();
                if (q.isEmpty()) return;
                java.util.List<String> found = new java.util.ArrayList<>();
                boolean[] approx = new boolean[1];
                searchStickers(q, found, approx);
                if (found.isEmpty())
                    results.addView(tv("本地没找到，点右上角联网搜试试", 13, GREY, false));
                else {
                    if (approx[0]) results.addView(tv("没找到完全一样的，给你相近的", 13, GREY, false));
                    String[][] items = new String[found.size()][1];
                    int i = 0; for (String n : found) items[i++][0] = n;
                    results.addView(stickerGrid(c, items));
                }
            };
            query.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s2, int a, int b, int cc) {}
                public void onTextChanged(CharSequence s2, int a, int b, int cc) { doSearch.run(); }
                public void afterTextChanged(android.text.Editable e) {}
            });
            onlineBtn.setOnClickListener(v -> {
                String q = query.getText().toString().trim();
                if (q.isEmpty()) { toast("先输入关键词"); return; }
                onlineStickerSearch(c, results, q);
            });
            return;
        }
        if ("😀".equals(tab)) {
            String recent = prefs.getString("recent_emojis", "");
            if (!recent.isEmpty()) {
                box.addView(tv("最近使用", 13, GREY, false));
                box.addView(emojiGrid(c, recent));
            }
            String all = "😀😁😂🤣😊😍😘😎🤔😴😭😡🥺😳🙄😏🤤😇🥳🤯"
                    + "👍👎👏🙏💪👌✌️🤞👀❤️💔💯🔥✨🎉🐱🐶🌙☀️"
                    + "🍰🍜☕🍓🌸⭐💤💢💦🫠🥲😌😋🤗🫡😤😱🤩🥰";
            box.addView(emojiGrid(c, all));
            return;
        }
        if ("♡".equals(tab)) {
            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            TextView title = tv("添加的单个表情", 13, GREY, false);
            title.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            head.addView(title);
            TextView importBtn = tv("＋ 添加", 14, Color.rgb(70, 90, 120), true);
            importBtn.setPadding(dp(10), dp(6), dp(10), dp(6));
            importBtn.setOnClickListener(v -> {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("image/*");
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                        | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                try { startActivityForResult(intent, 1006); }
                catch (Exception e) { toast("相册打不开"); }
            });
            head.addView(importBtn);
            box.addView(head);
            try {
                JSONArray arr = new JSONArray(prefs.getString("custom_emojis", "[]"));
                LinearLayout row = null;
                for (int i = 0; i < arr.length(); i++) {
                    if (i % 5 == 0) {
                        row = new LinearLayout(this);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        box.addView(row);
                    }
                    String uri = arr.optString(i);
                    ImageView img = new ImageView(this);
                    loadUriImage(img, uri);
                    img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(64), dp(64));
                    ip.setMargins(dp(4), dp(4), dp(4), dp(4));
                    img.setLayoutParams(ip);
                    img.setOnClickListener(v -> sendImageEmoji(c, uri));
                    row.addView(img);
                }
                if (arr.length() == 0)
                    box.addView(tv("还没有，点右上角添加你喜欢的表情图，动图也可以", 13, GREY, false));
            } catch (Exception ignored) {}
            return;
        }
        if ("我的".equals(tab)) {
            box.addView(stickerGrid(c, new String[][]{{"我乖乖的"}, {"抱爱心"}, {"拍拍"},
                    {"星星眼"}, {"心动"}, {"盯"}}));
            return;
        }
        try {
            JSONArray arr = stickerCatalog().optJSONArray(tab);
            if (arr != null) {
                String[][] items = new String[arr.length()][1];
                for (int i = 0; i < arr.length(); i++) items[i][0] = arr.getString(i);
                box.addView(stickerGrid(c, items));
            }
        } catch (Exception ignored) {}
    }

    // 联网搜表情包：公开来源 Openverse（CC 开放图片，无需 Key）
    private void onlineStickerSearch(Contact c, LinearLayout results, String q) {
        results.removeAllViews();
        results.addView(tv("联网搜索中…", 13, GREY, false));
        java.util.Map<String, String> en = new java.util.HashMap<>();
        en.put("猫", "cat"); en.put("小猫", "kitten"); en.put("狗", "dog"); en.put("小狗", "puppy");
        en.put("哭", "crying"); en.put("委屈", "sad"); en.put("开心", "happy"); en.put("笑", "laughing");
        en.put("爱", "love heart"); en.put("想你", "love"); en.put("困", "sleepy"); en.put("睡", "sleeping");
        en.put("生气", "angry"); en.put("害羞", "shy"); en.put("可爱", "cute"); en.put("熊", "bear");
        en.put("兔", "rabbit"); en.put("河马", "hippo");
        String term = en.containsKey(q) ? en.get(q) : q;
        String url = "https://api.openverse.org/v1/images/?q="
                + Uri.encode(term + " cute cartoon sticker")
                + "&page_size=20&filter_dead=true";
        new Thread(() -> {
            java.util.List<String[]> items = new java.util.ArrayList<>();
            String err = null;
            try {
                java.net.HttpURLConnection conn =
                        (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                conn.setConnectTimeout(10000); conn.setReadTimeout(15000);
                conn.setRequestProperty("User-Agent", "niannian-app/1.0");
                java.io.InputStream in = conn.getInputStream();
                java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[8192]; int n;
                while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                in.close();
                JSONArray arr = new JSONObject(bos.toString("UTF-8")).optJSONArray("results");
                if (arr != null) for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    String thumb = o.optString("thumbnail", "");
                    String full = o.optString("url", "");
                    if (!thumb.isEmpty() && !full.isEmpty())
                        items.add(new String[]{thumb, full, o.optString("title", "")});
                }
            } catch (Exception e) { err = e.getMessage(); }
            final String ferr = err;
            runOnUiThread(() -> {
                results.removeAllViews();
                if (items.isEmpty()) {
                    results.addView(tv(ferr == null ? "联网没搜到，换个词试试"
                            : "联网搜索失败，检查网络再试", 13, GREY, false));
                    return;
                }
                results.addView(tv("联网结果 · 点开预览，可添加或直接发送", 12, GREY, false));
                LinearLayout grid = new LinearLayout(this);
                grid.setOrientation(LinearLayout.VERTICAL);
                LinearLayout grow = null;
                for (int i = 0; i < items.size(); i++) {
                    if (i % 5 == 0) {
                        grow = new LinearLayout(this);
                        grow.setOrientation(LinearLayout.HORIZONTAL);
                        grid.addView(grow);
                    }
                    String[] it = items.get(i);
                    ImageView img = new ImageView(this);
                    img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(0, dp(64), 1);
                    ip.setMargins(dp(3), dp(3), dp(3), dp(3));
                    img.setLayoutParams(ip);
                    img.setBackground(round(Color.argb(120, 226, 233, 240), 10));
                    loadNetImage(img, it[0]);
                    img.setOnClickListener(v -> previewOnlineSticker(c, it[1], it[2]));
                    grow.addView(img);
                }
                results.addView(grid);
            });
        }).start();
    }

    private void loadNetImage(ImageView img, String url) {
        new Thread(() -> {
            try {
                java.net.HttpURLConnection conn =
                        (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                conn.setConnectTimeout(8000); conn.setReadTimeout(12000);
                conn.setRequestProperty("User-Agent", "niannian-app/1.0");
                java.io.InputStream in = conn.getInputStream();
                Bitmap bmp = BitmapFactory.decodeStream(in); in.close();
                if (bmp != null) runOnUiThread(() -> img.setImageBitmap(bmp));
            } catch (Exception ignored) {}
        }).start();
    }

    private void previewOnlineSticker(Contact c, String fullUrl, String title) {
        LinearLayout box2 = new LinearLayout(this);
        box2.setOrientation(LinearLayout.VERTICAL);
        box2.setGravity(Gravity.CENTER);
        box2.setPadding(dp(20), dp(16), dp(20), dp(8));
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        img.setLayoutParams(new LinearLayout.LayoutParams(dp(200), dp(200)));
        loadNetImage(img, fullUrl);
        box2.addView(img);
        if (title != null && !title.isEmpty()) {
            TextView t = tv(title, 12, GREY, false);
            t.setGravity(Gravity.CENTER);
            box2.addView(t);
        }
        new AlertDialog.Builder(this).setView(box2)
                .setPositiveButton("直接发送", (d, w) ->
                        downloadOnlineSticker(fullUrl, uri -> {
                            if (uri != null) sendImageEmoji(c, uri);
                        }))
                .setNeutralButton("添加到表情", (d, w) ->
                        downloadOnlineSticker(fullUrl, uri -> {
                            if (uri == null) return;
                            try {
                                JSONArray arr = new JSONArray(
                                        prefs.getString("custom_emojis", "[]"));
                                arr.put(uri);
                                prefs.edit().putString("custom_emojis", arr.toString()).apply();
                                toast("添加好啦，在表情盘爱心页里");
                            } catch (Exception ignored) {}
                        }))
                .setNegativeButton("取消", null)
                .show();
    }

    private interface UriCallback { void onUri(String uri); }

    private void downloadOnlineSticker(String fullUrl, UriCallback cb) {
        toast("下载中…");
        new Thread(() -> {
            String uri = null;
            try {
                java.net.HttpURLConnection conn =
                        (java.net.HttpURLConnection) new java.net.URL(fullUrl).openConnection();
                conn.setConnectTimeout(10000); conn.setReadTimeout(20000);
                conn.setRequestProperty("User-Agent", "niannian-app/1.0");
                java.io.InputStream in = conn.getInputStream();
                java.io.File dir = new java.io.File(getFilesDir(), "online_stickers");
                if (!dir.exists()) dir.mkdirs();
                String ext = fullUrl.toLowerCase().contains(".png") ? ".png"
                        : fullUrl.toLowerCase().contains(".gif") ? ".gif" : ".jpg";
                java.io.File f = new java.io.File(dir,
                        "stk_" + System.currentTimeMillis() + ext);
                java.io.FileOutputStream out = new java.io.FileOutputStream(f);
                byte[] buf = new byte[8192]; int n; long total = 0;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > 8 * 1024 * 1024) throw new Exception("too big");
                    out.write(buf, 0, n);
                }
                out.close(); in.close();
                uri = Uri.fromFile(f).toString();
            } catch (Exception ignored) {}
            final String furi = uri;
            runOnUiThread(() -> {
                if (furi == null) toast("下载失败，再试一次");
                cb.onUri(furi);
            });
        }).start();
    }

    // 缩略图内存缓存 + 固定小线程池：列表/朋友圈滚动和切页不再反复解码、不再一图一线程
    private static final android.util.LruCache<String, Bitmap> thumbCache =
            new android.util.LruCache<String, Bitmap>(24 * 1024) {
                @Override protected int sizeOf(String k, Bitmap b) {
                    return Math.max(1, b.getByteCount() / 1024);
                }
            };
    private static final java.util.concurrent.ExecutorService imgPool =
            java.util.concurrent.Executors.newFixedThreadPool(3);

    private void loadThumb(ImageView img, String uri) { loadThumb(img, uri, 420); }

    /** 缩略图后台采样解码 + 缓存，不堵主线程；同一图二次出现直接命中缓存。 */
    private void loadThumb(ImageView img, String uri, int maxPx) {
        if (uri == null || uri.isEmpty()) return;
        String key = uri + "@" + maxPx;
        img.setTag(key);
        Bitmap hit = thumbCache.get(key);
        if (hit != null) { img.setImageBitmap(hit); return; }
        imgPool.execute(() -> {
            Bitmap bmp = decodeSampled(uri, maxPx);
            if (bmp != null) thumbCache.put(key, bmp);
            runOnUiThread(() -> {
                if (key.equals(img.getTag()) && bmp != null) img.setImageBitmap(bmp);
            });
        });
    }

    private void loadUriImage(ImageView img, String uri) {
        // 非动图走后台采样+缓存：之前主线程全尺寸解码是点击卡一下的主因之一
        if (uri != null && !uri.toLowerCase(Locale.US).contains(".gif")) {
            loadThumb(img, uri, 900);
            return;
        }
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            try {
                android.graphics.ImageDecoder.Source src = android.graphics.ImageDecoder
                        .createSource(getContentResolver(), Uri.parse(uri));
                android.graphics.drawable.Drawable d =
                        android.graphics.ImageDecoder.decodeDrawable(src);
                img.setImageDrawable(d);
                if (d instanceof android.graphics.drawable.Animatable)
                    ((android.graphics.drawable.Animatable) d).start();
                return;
            } catch (Exception ignored) {}
        }
        img.setImageURI(Uri.parse(uri));
    }

    private LinearLayout stickerGrid(Contact c, String[][] items) {
        // 微信式左对齐网格：6列固定格宽，最后一行靠左不拉伸、不居中；不加文字标签
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setGravity(Gravity.START);
        int cols = 6;
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int cellW = (screenW - dp(24)) / cols;
        LinearLayout row = null;
        for (int i = 0; i < items.length; i++) {
            if (i % cols == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.START);
                grid.addView(row);
            }
            String name = items[i][0];
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setLayoutParams(new LinearLayout.LayoutParams(cellW, cellW));
            ImageView img = new ImageView(this);
            loadSticker(img, name);
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int imgSize = cellW - dp(10);
            img.setLayoutParams(new LinearLayout.LayoutParams(imgSize, imgSize));
            cell.addView(img);
            cell.setOnClickListener(v -> sendSticker(c, name));
            cell.setOnLongClickListener(v -> { previewSticker(c, name); return true; });
            cell.setOnTouchListener((v, e) -> {
                if (e.getAction() == android.view.MotionEvent.ACTION_DOWN)
                    v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90).start();
                else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                        || e.getAction() == android.view.MotionEvent.ACTION_CANCEL)
                    v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                return false;
            });
            row.addView(cell);
        }
        return grid;
    }

    /** 长按表情放大预览（微信式）：大图会动，点发送直接发，点外面关。 */
    private void previewSticker(Contact c, String name) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(20), dp(16), dp(20), dp(8));
        ImageView img = new ImageView(this);
        if (!loadSticker(img, name)) {
            String uri = customStickerUri(name);
            if (uri != null) loadUriImage(img, uri);
        }
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setLayoutParams(new LinearLayout.LayoutParams(dp(220), dp(220)));
        box.addView(img);
        TextView label = tv(name, 13, GREY, false);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, dp(8), 0, 0);
        box.addView(label);
        android.app.AlertDialog dlg = new android.app.AlertDialog.Builder(this)
                .setView(box)
                .setPositiveButton(c != null ? "发送" : "好", (d, w) -> { if (c != null) sendSticker(c, name); })
                .setNegativeButton(c != null ? "关闭" : null, null)
                .create();
        dlg.show();
        img.setOnClickListener(v -> { dlg.dismiss(); if (c != null) sendSticker(c, name); });
    }

    private void sendSticker(Contact c, String name) {
        String content = "[表情包:" + name + "]";
        QuoteRef sentQuote = quoteText.isEmpty() ? null
                : new QuoteRef(quoteSenderId, quoteSenderName, quoteText,
                        quoteMsgTime, quoteMsgIndex);
        clearQuote();
        JSONArray h = history(c.id);
        final long sentTime = System.currentTimeMillis();
        try {
            JSONObject o = new JSONObject();
            o.put("role", "user");
            o.put("content", content);
            o.put("time", sentTime);
            putQuote(o, sentQuote);
            h.put(o);
        } catch (Exception ignored) {}
        saveHistory(c.id, h);
        final int sentIndex = h.length() - 1;
        bubbleMsgIndex = sentIndex; bubbleMsgTime = sentTime;
        setBubbleQuote(sentQuote);
        addBubble(true, content, false);
        addReadLabel(false, true);
        if (isGroup(c)) { groupReply(c, "表情包", sentQuote); return; }
        TextView typing = addBubble(false, "正在输入…", true);
        new Thread(() -> {
            String reply;
            synchronized (replyLock(c.id)) {
                JSONArray ctx = contextUpTo(c.id, sentIndex, sentTime);
                try { reply = hasApi() ? callApi(c, ctx) : localReply(c, "表情包", ctx); }
                catch (Exception e) { reply = CatPersona.stickerReply("", recentAssistantOf(ctx), java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), new Random()); }
                deliverPaced(c, reply, typing, null);
            }
        }).start();
    }

    private LinearLayout emojiGrid(Contact c, String emojis) {
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        java.util.List<String> list = new ArrayList<>();
        int i = 0;
        while (i < emojis.length()) {
            int cp = emojis.codePointAt(i);
            int end = i + Character.charCount(cp);
            if (end < emojis.length() && emojis.charAt(end) == '\uFE0F') end++;
            list.add(emojis.substring(i, end));
            i = end;
        }
        LinearLayout row = null;
        for (int k = 0; k < list.size(); k++) {
            if (k % 8 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(row);
            }
            String emoji = list.get(k);
            TextView cell = tv(emoji, 26, TEXT, false);
            cell.setGravity(Gravity.CENTER);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0, dp(46), 1));
            cell.setOnClickListener(v -> {
                if (input != null) input.append(emoji);
                String recent = prefs.getString("recent_emojis", "");
                recent = emoji + recent.replace(emoji, "");
                if (recent.length() > 32) recent = recent.substring(0, 32);
                prefs.edit().putString("recent_emojis", recent).apply();
            });
            row.addView(cell);
        }
        return grid;
    }


    // ---------- v7.6 拍摄 / 录制视频发送（系统相机，文件存 App 私有目录） ----------
    private void showCaptureSheet(Contact c) {
        new AlertDialog.Builder(this)
                .setItems(new String[]{"拍照片", "录制视频"}, (d, which) ->
                        startCapture(c, which == 0 ? "photo" : "video"))
                .show();
    }

    private void startCapture(Contact c, String kind) {
        pendingCaptureKind = kind;
        pendingCaptureContactId = c.id;
        java.util.List<String> need = new ArrayList<>();
        if (checkSelfPermission(android.Manifest.permission.CAMERA)
                != android.content.pm.PackageManager.PERMISSION_GRANTED)
            need.add(android.Manifest.permission.CAMERA);
        if ("video".equals(kind)
                && checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                != android.content.pm.PackageManager.PERMISSION_GRANTED)
            need.add(android.Manifest.permission.RECORD_AUDIO);
        if (!need.isEmpty()) {
            requestPermissions(need.toArray(new String[0]), 2002);
            return;
        }
        launchCapture(c, kind);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != 2002) return;
        boolean ok = grantResults.length > 0;
        for (int r : grantResults)
            if (r != android.content.pm.PackageManager.PERMISSION_GRANTED) ok = false;
        Contact c = contactById(pendingCaptureContactId);
        if (c == null) c = current;
        if (ok && c != null && !pendingCaptureKind.isEmpty()) {
            launchCapture(c, pendingCaptureKind);
        } else {
            new AlertDialog.Builder(this)
                    .setTitle("需要相机权限")
                    .setMessage("video".equals(pendingCaptureKind)
                            ? "录视频要用到相机和麦克风，允许了才能拍。也可以去系统设置里给念念打开。"
                            : "拍照片要用到相机，允许了才能拍。也可以去系统设置里给念念打开。")
                    .setNegativeButton("先不拍了", null)
                    .setPositiveButton("去设置", (d, w) -> {
                        try {
                            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:" + getPackageName()));
                            startActivity(i);
                        } catch (Exception ignored) {}
                    }).show();
        }
    }

    private void launchCapture(Contact c, String kind) {
        try {
            java.io.File dir = new java.io.File(getFilesDir(), "chat_media");
            if (!dir.exists()) dir.mkdirs();
            boolean photo = "photo".equals(kind);
            java.io.File f = new java.io.File(dir, (photo ? "photo_" : "video_")
                    + System.currentTimeMillis() + (photo ? ".jpg" : ".mp4"));
            pendingCaptureKind = kind;
            pendingCapturePath = f.getAbsolutePath();
            pendingCaptureContactId = c.id;
            // 拍摄时进程可能被系统回收，待处理信息落盘，回来还能接着预览发送
            prefs.edit().putString("pending_capture_kind", kind)
                    .putString("pending_capture_path", pendingCapturePath)
                    .putString("pending_capture_contact", c.id).apply();
            Uri uri = Uri.parse("content://com.yibao.niannian.fileprovider/chat_media/"
                    + Uri.encode(f.getName()));
            Intent intent = new Intent(photo ? MediaStore.ACTION_IMAGE_CAPTURE
                    : MediaStore.ACTION_VIDEO_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_OUTPUT, uri);
            if (!photo) {
                intent.putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 1);
                intent.putExtra(MediaStore.EXTRA_DURATION_LIMIT, 180);
            }
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            intent.setClipData(ClipData.newRawUri("capture", uri));
            java.util.List<android.content.pm.ResolveInfo> apps = getPackageManager()
                    .queryIntentActivities(intent,
                            android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if (apps.isEmpty()) { toast("这台手机没有可用的相机"); return; }
            for (android.content.pm.ResolveInfo ri : apps) {
                try {
                    grantUriPermission(ri.activityInfo.packageName, uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                } catch (Exception ignored) {}
            }
            startActivityForResult(intent, photo ? 1012 : 1013);
        } catch (Exception e) {
            toast("相机打不开：" + shortError(e));
        }
    }

    private void restorePendingCapture() {
        if (pendingCapturePath.isEmpty())
            pendingCapturePath = prefs.getString("pending_capture_path", "");
        if (pendingCaptureKind.isEmpty())
            pendingCaptureKind = prefs.getString("pending_capture_kind", "");
        if (pendingCaptureContactId.isEmpty())
            pendingCaptureContactId = prefs.getString("pending_capture_contact", "");
    }

    private void clearPendingCapture(boolean deleteFile) {
        restorePendingCapture();
        if (deleteFile && !pendingCapturePath.isEmpty()) {
            try { new java.io.File(pendingCapturePath).delete(); } catch (Exception ignored) {}
            try { new java.io.File(pendingCapturePath + ".cover.jpg").delete(); }
            catch (Exception ignored) {}
        }
        pendingCaptureKind = ""; pendingCapturePath = ""; pendingCaptureContactId = "";
        prefs.edit().remove("pending_capture_kind").remove("pending_capture_path")
                .remove("pending_capture_contact").apply();
    }

    private void cancelCapture() {
        restorePendingCapture();
        Contact c = contactById(pendingCaptureContactId);
        if (c == null) c = current;
        clearPendingCapture(true);
        if (c != null) openChat(c); else showList();
    }

    // 拍完先处理再预览：照片按 EXIF 转正并压到 2048 内，视频抽封面帧
    private void prepareCapturePreview() {
        restorePendingCapture();
        final String kind = pendingCaptureKind;
        final String path = pendingCapturePath;
        toast("处理中…");
        new Thread(() -> {
            try {
                if ("photo".equals(kind)) normalizePhoto(path);
                else videoCoverPath(path);
            } catch (Exception ignored) {}
            runOnUiThread(() -> showCapturePreview(kind, path));
        }).start();
    }

    private void normalizePhoto(String path) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2;
        BitmapFactory.Options opt = new BitmapFactory.Options();
        opt.inSampleSize = sample;
        Bitmap bmp = BitmapFactory.decodeFile(path, opt);
        if (bmp == null) return;
        int rotate = 0;
        try {
            android.media.ExifInterface exif = new android.media.ExifInterface(path);
            int ori = exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL);
            if (ori == android.media.ExifInterface.ORIENTATION_ROTATE_90) rotate = 90;
            else if (ori == android.media.ExifInterface.ORIENTATION_ROTATE_180) rotate = 180;
            else if (ori == android.media.ExifInterface.ORIENTATION_ROTATE_270) rotate = 270;
        } catch (Exception ignored) {}
        if (rotate != 0) {
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.postRotate(rotate);
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
        }
        java.io.File tmp = new java.io.File(path + ".tmp");
        try (java.io.FileOutputStream os = new java.io.FileOutputStream(tmp)) {
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, os);
        }
        if (tmp.length() > 0) {
            java.io.File orig = new java.io.File(path);
            orig.delete();
            tmp.renameTo(orig);
        } else tmp.delete();
    }

    private void showCapturePreview(String kind, String path) {
        restorePendingCapture();
        final Contact c = contactById(pendingCaptureContactId) != null
                ? contactById(pendingCaptureContactId) : current;
        if (c == null) { clearPendingCapture(true); showList(); return; }
        current = c;
        screen = "capturepreview";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.addView(topBar("photo".equals(kind) ? "预览照片" : "预览视频",
                true, null, ""));
        FrameLayout stage = new FrameLayout(this);
        stage.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        if ("photo".equals(kind)) {
            ImageView img = new ImageView(this);
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            img.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            img.setImageURI(Uri.fromFile(new java.io.File(path)));
            stage.addView(img);
        } else {
            android.widget.VideoView vv = new android.widget.VideoView(this);
            vv.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT,
                    Gravity.CENTER));
            vv.setVideoPath(path);
            android.widget.MediaController mc = new android.widget.MediaController(this);
            mc.setAnchorView(vv);
            vv.setMediaController(mc);
            vv.setOnPreparedListener(mp -> { mp.setLooping(true); vv.start(); });
            stage.addView(vv);
        }
        root.addView(stage);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Color.WHITE);
        bar.setPadding(dp(12), dp(10), dp(12), dp(10));
        Button cancel = bigButton("取消", Color.WHITE, TEXT);
        cancel.setLayoutParams(new LinearLayout.LayoutParams(0, dp(46), 1));
        cancel.setOnClickListener(v -> cancelCapture());
        bar.addView(cancel);
        Button retake = bigButton("重拍", Color.WHITE, TEXT);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, dp(46), 1);
        rlp.leftMargin = dp(10);
        retake.setLayoutParams(rlp);
        retake.setOnClickListener(v -> {
            clearPendingCapture(true);
            startCapture(c, kind);
        });
        bar.addView(retake);
        Button send = bigButton("发送", GREEN, Color.WHITE);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(46), 1);
        slp.leftMargin = dp(10);
        send.setLayoutParams(slp);
        send.setOnClickListener(v -> {
            clearPendingCapture(false);
            openChat(c);
            sendCapturedMedia(c, kind, path);
        });
        bar.addView(send);
        root.addView(bar);
        setRoot(root);
    }

    private void sendCapturedMedia(Contact c, String kind, String path) {
        String content = ("photo".equals(kind) ? "[图片]" : "[视频]") + path;
        JSONArray h = history(c.id);
        final long sentTime = System.currentTimeMillis();
        try {
            JSONObject o = new JSONObject();
            o.put("role", "user"); o.put("content", content);
            o.put("time", sentTime);
            h.put(o);
        } catch (Exception ignored) {}
        saveHistory(c.id, h);
        final int sentIndex = h.length() - 1;
        bubbleMsgIndex = sentIndex; bubbleMsgTime = sentTime;
        addBubble(true, content, false);
        addReadLabel(false, true);
        if (isGroup(c)) {
            groupReply(c, "photo".equals(kind) ? "照片" : "视频");
            return;
        }
        TextView typing = addBubble(false, "正在输入…", true);
        new Thread(() -> {
            String reply;
            synchronized (replyLock(c.id)) {
                JSONArray ctx = contextUpTo(c.id, sentIndex, sentTime);
                try {
                    reply = hasApi(c) ? callApi(c, ctx)
                            : localReply(c, "photo".equals(kind) ? "照片" : "视频", ctx);
                } catch (Exception e) {
                    reply = "photo".equals(kind)
                            ? "照片收到啦，就是我这边没接通看不清，你跟我讲讲拍的什么嘛。"
                            : "视频收到啦，我先看封面，你跟我讲讲里面发生了什么嘛。";
                }
                deliverPaced(c, reply, typing, null);
            }
        }).start();
    }

    // 视频封面帧缓存到视频旁边（.cover.jpg），气泡和视觉识别都用它
    private String videoCoverPath(String videoPath) {
        try {
            java.io.File cover = new java.io.File(videoPath + ".cover.jpg");
            if (cover.exists() && cover.length() > 0) return cover.getAbsolutePath();
            android.media.MediaMetadataRetriever mmr =
                    new android.media.MediaMetadataRetriever();
            mmr.setDataSource(videoPath);
            Bitmap frame = mmr.getFrameAtTime(500000,
                    android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (frame == null) frame = mmr.getFrameAtTime(0);
            mmr.release();
            if (frame == null) return null;
            try (java.io.FileOutputStream os = new java.io.FileOutputStream(cover)) {
                frame.compress(Bitmap.CompressFormat.JPEG, 85, os);
            }
            return cover.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }

    private Bitmap videoCoverBitmap(String videoPath) {
        try {
            String cover = videoCoverPath(videoPath);
            if (cover != null) return BitmapFactory.decodeFile(cover);
        } catch (Exception ignored) {}
        return null;
    }

    private long videoDurationMs(String videoPath) {
        try {
            android.media.MediaMetadataRetriever mmr =
                    new android.media.MediaMetadataRetriever();
            mmr.setDataSource(videoPath);
            String d = mmr.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
            mmr.release();
            return d == null ? 0 : Long.parseLong(d);
        } catch (Exception e) {
            return 0;
        }
    }

    private String formatDuration(long ms) {
        long sec = Math.max(0, ms / 1000);
        return String.format(Locale.US, "%d:%02d", sec / 60, sec % 60);
    }

    private void playChatVideo(String path) {
        if (!new java.io.File(path).exists()) { toast("这个视频文件不见了"); return; }
        screen = "videoplayer";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.addView(topBar("视频", true, null, ""));
        android.widget.VideoView vv = new android.widget.VideoView(this);
        vv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        vv.setVideoPath(path);
        android.widget.MediaController mc = new android.widget.MediaController(this);
        mc.setAnchorView(vv);
        vv.setMediaController(mc);
        vv.setOnPreparedListener(mp -> vv.start());
        vv.setOnClickListener(v -> {
            if (vv.isPlaying()) vv.pause(); else vv.start();
        });
        root.addView(vv);
        setRoot(root);
    }

    private void saveVideoToGallery(String path) {
        try {
            java.io.File src = new java.io.File(path);
            if (!src.exists()) { toast("这个视频文件不见了"); return; }
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(MediaStore.Video.Media.DISPLAY_NAME, src.getName());
            cv.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
            Uri collection;
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                cv.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/念念");
                collection = MediaStore.Video.Media.getContentUri(
                        MediaStore.VOLUME_EXTERNAL_PRIMARY);
            } else {
                collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
            }
            Uri uri = getContentResolver().insert(collection, cv);
            if (uri == null) { toast("保存失败"); return; }
            try (java.io.InputStream in = new java.io.FileInputStream(src);
                 java.io.OutputStream out = getContentResolver().openOutputStream(uri)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            toast("保存到相册啦");
        } catch (Exception e) {
            toast("保存失败：" + shortError(e));
        }
    }

    private void sendImageEmoji(Contact c, String uri) {
        JSONArray h = history(c.id);
        final long sentTime = System.currentTimeMillis();
        try {
            JSONObject o = new JSONObject();
            o.put("role", "user");
            o.put("content", "[图片表情]" + uri);
            o.put("time", sentTime);
            h.put(o);
        } catch (Exception ignored) {}
        saveHistory(c.id, h);
        final int sentIndex = h.length() - 1;
        bubbleMsgIndex = sentIndex; bubbleMsgTime = sentTime;
        addBubble(true, "[图片表情]" + uri, false);
        addReadLabel(false, true);
        if (isGroup(c)) { groupReply(c, "照片"); return; }
        TextView typing = addBubble(false, "正在输入…", true);
        new Thread(() -> {
            String reply;
            synchronized (replyLock(c.id)) {
                JSONArray ctx = contextUpTo(c.id, sentIndex, sentTime);
                try {
                    reply = hasApi() ? callApi(c, ctx) : localReply(c, "表情包", ctx);
                } catch (Exception e) {
                    reply = CatPersona.stickerReply("", recentAssistantOf(ctx),
                            java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
                            new Random());
                }
                deliverPaced(c, reply, typing, null);
            }
        }).start();
    }


    private void showGroupCreate() {
        screen = "groupcreate";
        java.util.Set<String> selected = new java.util.HashSet<>();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8), dp(8), dp(12), dp(8));
        TextView back = tv("‹", 30, TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        back.setOnClickListener(v -> showList());
        bar.addView(back);
        TextView title = tv("发起群聊", 18, TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(title);
        TextView done = tv("完成", 15, GREY, true);
        done.setGravity(Gravity.CENTER);
        done.setBackground(round(Color.rgb(220, 220, 220), 6));
        done.setLayoutParams(new LinearLayout.LayoutParams(dp(62), dp(36)));
        bar.addView(done);
        root.addView(bar);

        FrameLayout frame = new FrameLayout(this);
        frame.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackgroundColor(cardColor());
        TextView search = tv("搜索", 14, GREY, false);
        search.setGravity(Gravity.CENTER);
        search.setBackground(glassTheme() ? glassState(18, 185) : round(Color.WHITE, 6));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        sp.setMargins(dp(10), dp(8), dp(10), dp(8));
        search.setLayoutParams(sp);
        list.addView(search);
        list.addView(groupEntryRow("选择一个已有的群（" + groupName() + "）", v -> {
            for (Contact c : contacts)
                if (GROUP_ID.equals(c.id)) {
                    if (prefs.getBoolean("deleted_" + GROUP_ID, false)) {
                        prefs.edit().putBoolean("deleted_" + GROUP_ID, false).apply();
                        addGroupSystemMsg("怡宝重新加入了群聊");
                    }
                    openChat(c);
                    return;
                }
        }));
        TextView head = tv("创建新群聊", 14, GREY, false);
        head.setBackgroundColor(BG);
        head.setPadding(dp(16), dp(8), dp(16), dp(8));
        list.addView(head);
        list.addView(groupEntryRow("面对面建群", v -> toast("小猫们都在手机里，选下面的朋友就行")));
        list.addView(groupEntryRow("选择群聊中的朋友", v -> toast("在下面勾选小猫朋友")));
        java.util.List<Contact> sorted = visibleContacts();
        java.util.Collections.sort(sorted, (a, b) -> {
            int cmp = contactLetter(a).compareTo(contactLetter(b));
            return cmp != 0 ? cmp : compareByRemark(displayName(a), displayName(b));
        });
        String lastLetter = "";
        for (Contact c : sorted) {
            String letter = contactLetter(c);
            if (!letter.equals(lastLetter)) {
                lastLetter = letter;
                TextView lh = tv(letter, 14, GREY, false);
                lh.setBackgroundColor(BG);
                lh.setPadding(dp(16), dp(6), dp(16), dp(6));
                list.addView(lh);
            }
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(glassTheme() ? 26 : 14), dp(8), dp(glassTheme() ? 22 : 14), dp(8));
            TextView circle = tv("", 14, TEXT, false);
            circle.setGravity(Gravity.CENTER);
            circle.setBackground(roundStroke(Color.WHITE, GREY, 14));
            circle.setLayoutParams(new LinearLayout.LayoutParams(dp(28), dp(28)));
            row.addView(circle);
            ImageView av = avatarView(c, 44);
            av.setContentDescription(displayName(c) + "的头像，点击勾选");
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(44), dp(44));
            ap.leftMargin = dp(14);
            av.setLayoutParams(ap);
            row.addView(av);
            TextView name = tv(displayName(c), 16, TEXT, false);
            name.setPadding(dp(14), 0, 0, 0);
            row.addView(name);
            row.setOnClickListener(v -> {
                if (selected.contains(c.id)) {
                    selected.remove(c.id);
                    circle.setText("");
                    circle.setBackground(roundStroke(Color.WHITE, GREY, 14));
                } else {
                    selected.add(c.id);
                    circle.setText("✓");
                    circle.setTextColor(Color.WHITE);
                    circle.setBackground(round(GREEN, 14));
                }
                boolean has = !selected.isEmpty();
                done.setText(has ? "完成(" + selected.size() + ")" : "完成");
                done.setTextColor(has ? Color.WHITE : GREY);
                done.setBackground(round(has ? GREEN : Color.rgb(220, 220, 220), 6));
            });
            av.setOnClickListener(v -> row.callOnClick());
            list.addView(row);
        }
        scroll.addView(list);
        frame.addView(scroll);
        LinearLayout index = new LinearLayout(this);
        index.setOrientation(LinearLayout.VERTICAL);
        index.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams(dp(22),
                ViewGroup.LayoutParams.MATCH_PARENT);
        ip.gravity = Gravity.END;
        index.setLayoutParams(ip);
        String[] letters = {"↑","☆","A","B","C","D","E","F","G","H","I","J","K","L","M",
                "N","O","P","Q","R","S","T","U","V","W","X","Y","Z","#"};
        for (String letter : letters) {
            TextView lt = tv(letter, 11, GREY, false);
            lt.setGravity(Gravity.CENTER);
            index.addView(lt);
        }
        frame.addView(index);
        root.addView(frame);
        done.setOnClickListener(v -> {
            if (selected.isEmpty()) { toast("先选至少一只小猫"); return; }
            StringBuilder names = new StringBuilder();
            for (Contact c : contacts)
                if (selected.contains(c.id)) {
                    if (names.length() > 0) names.append("、");
                    names.append(displayName(c));
                }
            String id = "group_" + System.currentTimeMillis();
            String groupName = names.toString() + "的群聊";
            String persona = "这是" + names + "和怡宝的群聊。用简体中文聊天，像朋友群一样自然，"
                    + "可以轮流以不同小猫的口吻说话，回复简短。";
            try {
                JSONArray arr = new JSONArray(prefs.getString("custom_contacts", "[]"));
                JSONObject o = new JSONObject();
                o.put("id", id); o.put("name", groupName); o.put("persona", persona);
                arr.put(o);
                prefs.edit().putString("custom_contacts", arr.toString()).apply();
            } catch (Exception ignored) {}
            Contact group = new Contact(id, groupName, R.drawable.avatar_shuangmao,
                    "群聊建好啦", "刚刚", 0, persona);
            contacts.add(group);
            openChat(group);
        });
        setRoot(root);
    }

    private LinearLayout groupEntryRow(String title, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(16), dp(16), dp(16));
        row.addView(tv(title, 16, TEXT, false));
        row.setOnClickListener(click);
        return row;
    }

    private android.graphics.drawable.GradientDrawable roundStroke(int fill, int stroke, int radiusDp) {
        android.graphics.drawable.GradientDrawable d = round(fill, radiusDp);
        d.setStroke(dp(1), stroke);
        return d;
    }

    private void showAddFriend() {
        screen = "addfriend";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar("添加朋友", true, null, ""));
        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        TextView search = tv("微信号/手机号", 15, GREY, false);
        search.setGravity(Gravity.CENTER);
        search.setBackground(glassTheme() ? glassState(18, 185) : round(Color.WHITE, 6));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        sp.setMargins(dp(12), dp(12), dp(12), dp(12));
        search.setLayoutParams(sp);
        box.addView(search);
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(cardColor());
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.addView(tv("新建一只小猫朋友", 16, TEXT, true));
        EditText name = new EditText(this);
        name.setHint("给新小猫起个名字");
        name.setBackground(round(BG, 6));
        name.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.topMargin = dp(12);
        name.setLayoutParams(np);
        card.addView(name);
        EditText persona = new EditText(this);
        persona.setHint("它的人设，比如：毒舌但心软，爱聊F1");
        persona.setMinLines(2);
        persona.setBackground(round(BG, 6));
        persona.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pp.topMargin = dp(10);
        persona.setLayoutParams(pp);
        card.addView(persona);
        Button add = bigButton("添加", GREEN, Color.WHITE);
        add.setOnClickListener(v -> {
            String n = name.getText().toString().trim();
            if (n.isEmpty()) { toast("先起个名字嘛"); return; }
            String id = "custom_" + System.currentTimeMillis();
            String per = persona.getText().toString().trim();
            if (per.isEmpty()) per = "用简体中文陪怡宝聊天，回复简短真实。";
            per = "你是" + n + "。" + per;
            try {
                JSONArray arr = new JSONArray(prefs.getString("custom_contacts", "[]"));
                JSONObject o = new JSONObject();
                o.put("id", id); o.put("name", n); o.put("persona", per);
                arr.put(o);
                prefs.edit().putString("custom_contacts", arr.toString()).apply();
            } catch (Exception ignored) {}
            Contact c = new Contact(id, n, R.drawable.avatar_bodian,
                    "新朋友，来打个招呼吧", "刚刚", 0, per);
            contacts.add(c);
            toast("新朋友来啦");
            openChat(c);
        });
        card.addView(add);
        box.addView(card);
        box.addView(menuRow("雷达加朋友", "小猫就在身边", v -> toast("小猫们都在通讯录里啦")));
        box.addView(menuRow("面对面建群", "和身边的朋友进入同一个群聊", v -> showGroupCreate()));
        box.addView(menuRow("扫一扫", "扫描二维码名片", v -> toast("小猫没有二维码，扫我头像嘛")));
        box.addView(menuRow("手机联系人", "添加通讯录中的朋友", v -> toast("只加小猫，不加真人哦")));
        scroll.addView(box);
        root.addView(scroll);
        setRoot(root);
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("清空全部聊天记录？")
                .setMessage("小猫们的聊天记录都会删掉，API 设置不会动。")
                .setNegativeButton("再想想", null)
                .setPositiveButton("清空", (d, w) -> {
                    SharedPreferences.Editor e = prefs.edit();
                    for (Contact c : contacts) e.remove("history_" + c.id);
                    e.apply();
                    showList();
                    toast("清干净啦");
                })
                .show();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private JSONArray history(String id) {
        String raw = prefs.getString("history_" + id, "[]");
        JSONArray cached = historyCache.get(id);
        if (cached != null && raw.equals(historyRawCache.get(id))) return cached;
        JSONArray parsed;
        try { parsed = new JSONArray(raw); }
        catch (Exception e) { parsed = new JSONArray(); }
        historyCache.put(id, parsed);
        historyRawCache.put(id, raw);
        return parsed;
    }

    private void saveHistory(String id, JSONArray h) {
        String raw = h.toString();
        historyCache.put(id, h);
        historyRawCache.put(id, raw);
        prefs.edit().putString("history_" + id, raw).apply();
    }

    private Object replyLock(String id) {
        return replyLocks.computeIfAbsent(id, k -> new Object());
    }

    /**
     * 连发时组装上下文：以最新历史为准，但排除这条之后她又发的消息
     * （那些由后面的回复处理）；前面排队回复刚追加的 assistant 消息要带上，
     * 这样第二条的上下文不缺上一轮。
     */
    private JSONArray contextUpTo(String id, int sentIndex, long sentTime) {
        JSONArray h = history(id);
        JSONArray out = new JSONArray();
        for (int i = 0; i < h.length(); i++) {
            JSONObject o = h.optJSONObject(i);
            if (o == null) continue;
            if (i > sentIndex && o.optLong("time", 0) > sentTime
                    && !"assistant".equals(o.optString("role"))) continue;
            out.put(o);
        }
        return out;
    }

    private void appendAssistant(Contact c, String reply) {
        appendAssistant(c, reply, false);
    }

    private void appendAssistant(Contact c, String reply, boolean voice) {
        JSONArray h = history(c.id);
        try {
            JSONObject o = new JSONObject();
            o.put("role", "assistant"); o.put("content", reply);
            o.put("time", System.currentTimeMillis());
            if (voice) {
                o.put("voice", true);
                o.put("voiceDur", CatVoice.durationSec(reply, c.id));
            }
            h.put(o);
        } catch (Exception ignored) {}
        saveHistory(c.id, h);
    }

    private int chatRenderLimit = 80;
    private int chatRestoreFromBottom = -1;

    private void openChat(Contact c) { chatRenderLimit = 80; openChatLimited(c); }

    private void openChatLimited(Contact c) {
        current = c;
        chatInfoOrigin = "chat";
        screen = "chat";
        emojiPanelOpen = false; plusPanelOpen = false;
        emojiPanelView = null; plusPanelView = null; quoteText = ""; quoteBarView = null;
        startRelayPolling(c);
        final long prevRead = prefs.getLong("last_read_" + c.id, 0);
        markChatRead(c);

        LinearLayout root = new LinearLayout(this);
        chatRoot = root;
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        String bgUri = prefs.getString("chat_bg_" + c.id, "");
        if (!bgUri.isEmpty()) {
            // 聊天背景后台采样解码，先出页面再贴背景，进会话不卡
            final LinearLayout bgRoot = root;
            imgPool.execute(() -> {
                Bitmap bg = decodeSampled(bgUri, 1440);
                if (bg != null) runOnUiThread(() -> {
                    if ("chat".equals(screen) && rootView == bgRoot)
                        bgRoot.setBackground(new TopCropDrawable(bg,
                                getResources().getDisplayMetrics().widthPixels,
                                getResources().getDisplayMetrics().heightPixels));
                });
            });
        }
        root.addView(topBar(isGroup(c)
                ? displayName(c) + "(" + groupMemberCount() + ")" : displayName(c),
                true, v -> showChatInfo(), "···"));

        msgScroll = new ScrollView(this);
        msgScroll.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        msgBox = new LinearLayout(this);
        msgBox.setOrientation(LinearLayout.VERTICAL);
        msgBox.setPadding(dp(12), dp(12), dp(12), dp(12));
        msgScroll.addView(msgBox);
        // 学 Telegram/WhatsApp：往上翻看旧消息时右下角出「回到底部」钮
        FrameLayout msgFrame = new FrameLayout(this);
        msgFrame.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        msgFrame.addView(msgScroll);
        TextView toBottom = tv("↓", 20, TEXT, true);
        toBottom.setGravity(Gravity.CENTER);
        toBottom.setBackground(glassTheme() ? glassDrawable(22, 225) : round(Color.WHITE, 22));
        toBottom.setElevation(dp(4));
        FrameLayout.LayoutParams tbp = new FrameLayout.LayoutParams(dp(44), dp(44),
                Gravity.BOTTOM | Gravity.END);
        tbp.rightMargin = dp(14); tbp.bottomMargin = dp(14);
        toBottom.setLayoutParams(tbp);
        toBottom.setVisibility(View.GONE);
        toBottom.setOnClickListener(v -> scrollBottom());
        msgFrame.addView(toBottom);
        msgScroll.setOnScrollChangeListener((v, x, y, ox, oy) -> {
            int max = Math.max(0, msgBox.getHeight() - msgScroll.getHeight());
            toBottom.setVisibility(max - y > dp(320) ? View.VISIBLE : View.GONE);
        });
        root.addView(msgFrame);

        JSONArray h = history(c.id);
        if (isGroup(c)) {
            long atTime = 0; int atIndex = -1; String atWho = "";
            for (int i = 0; i < h.length(); i++) {
                JSONObject o = h.optJSONObject(i);
                if (o == null || !"assistant".equals(o.optString("role"))) continue;
                long t = o.optLong("time", 0);
                String content = o.optString("content", "");
                if (t > prevRead && (content.contains("@怡宝")
                        || content.contains("@" + myGroupNick())
                        || content.contains("@所有人"))) {
                    atTime = t; atIndex = i; atWho = o.optString("senderName", "");
                }
            }
            if (atTime > 0) {
                final long fAtTime = atTime; final int fAtIndex = atIndex;
                TextView pill = tv((atWho.isEmpty() ? "有人" : atWho) + " @了你 ↑",
                        13, glassTheme() ? GLASS_DEEP : GREEN, true);
                pill.setGravity(Gravity.CENTER);
                pill.setBackground(glassTheme() ? glassDrawable(16, 235) : round(Color.WHITE, 16));
                pill.setElevation(dp(4));
                pill.setPadding(dp(14), dp(7), dp(14), dp(7));
                FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP | Gravity.CENTER_HORIZONTAL);
                pp.topMargin = dp(10);
                pill.setLayoutParams(pp);
                pill.setOnClickListener(v -> {
                    jumpToQuoted(fAtTime, fAtIndex, "");
                    pill.setVisibility(View.GONE);
                });
                msgFrame.addView(pill);
            }
        }
        int locateChild = -1;
        if (h.length() == 0) {
            if (isGroup(c) && !groupMembers().isEmpty())
                addBubble(false, c.last, false, groupMembers().get(0));
            else addBubble(false, c.last, false);
            addReadLabel(true, false);
        } else {
            long prevTime = 0;
            int startIdx = locateMsgTime > 0 ? 0
                    : Math.max(0, h.length() - chatRenderLimit);
            if (startIdx > 0) {
                TextView earlier = tv("查看更早的消息", 13, GREY, false);
                earlier.setGravity(Gravity.CENTER);
                earlier.setPadding(0, dp(8), 0, dp(8));
                earlier.setOnClickListener(v -> {
                    chatRestoreFromBottom = Math.max(0,
                            msgBox.getHeight() - msgScroll.getScrollY());
                    chatRenderLimit += 120;
                    openChatLimited(c);
                });
                msgBox.addView(earlier);
            }
            for (int i = startIdx; i < h.length(); i++) {
                JSONObject o = h.optJSONObject(i);
                if (o != null) {
                    long t = o.optLong("time", 0);
                    if (t > 0 && (prevTime == 0 || t - prevTime > 5 * 60 * 1000
                            || dayDiff(t) != dayDiff(prevTime)))
                        addTimeLabel(t);
                    if (t > 0) prevTime = t;
                    if (locateChild < 0 && locateMsgTime > 0 && t == locateMsgTime
                            && o.optString("content").equals(locateMsgContent))
                        locateChild = msgBox.getChildCount();
                    if ("system".equals(o.optString("role"))) {
                        addSystemLabel(o.optString("content"));
                    } else if ("user".equals(o.optString("role"))) {
                        bubbleMsgIndex = i; bubbleMsgTime = t;
                        setBubbleQuote(quoteOf(o));
                        addBubble(true, stripLegacyQuote(o.optString("content")), false);
                        boolean read = false;
                        for (int j = i + 1; j < h.length(); j++) {
                            JSONObject n = h.optJSONObject(j);
                            if (n != null && "assistant".equals(n.optString("role"))) { read = true; break; }
                        }
                        addReadLabel(read, true);
                    } else {
                        Contact sender = isGroup(c)
                                ? contactById(o.optString("sender")) : null;
                        if (o.optBoolean("voice", false)) {
                            bubbleMsgIndex = i; bubbleMsgTime = t;
                            setBubbleQuote(quoteOf(o));
                            addVoiceBubble(o.optString("content"),
                                    o.optInt("voiceDur", 0), sender);
                        } else {
                            java.util.List<String> parts = splitReply(
                                    stripLegacyQuote(o.optString("content"))
                                    .replaceAll("\\[画图:[\\s\\S]*?\\]", ""));
                            for (int pi = 0; pi < parts.size(); pi++) {
                                bubbleMsgIndex = i; bubbleMsgTime = t;
                                setBubbleQuote(pi == 0 ? quoteOf(o) : null);
                                addBubble(false, parts.get(pi), false, sender);
                            }
                        }
                        // 对面的消息也标已读/未读：上次打开前没看过的是未读，看过变已读
                        addReadLabel(t == 0 || t <= prevRead, false);
                    }
                }
            }
        }

        LinearLayout inputBar = new LinearLayout(this);
        inputBar.setOrientation(LinearLayout.HORIZONTAL);
        inputBar.setGravity(Gravity.CENTER_VERTICAL);
        inputBar.setBackground(themed() ? topBackground() : new ColorDrawable(Color.rgb(247,247,247)));
        inputBar.setPadding(dp(10), dp(6), dp(10), dp(8));

        ImageView voice = new ImageView(this);
        voice.setImageResource(R.drawable.icon_voice);
        voice.setPadding(dp(4), dp(4), dp(4), dp(4));
        voice.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        voice.setOnClickListener(v -> toast("语音功能还没长出来，先打字陪我聊嘛"));
        if (glassTheme()) { voice.setBackground(glassState(19, 140)); voice.setColorFilter(GLASS_DEEP); }
        inputBar.addView(voice);

        input = new EditText(this);
        input.setHint("");
        input.setTextSize(15);
        input.setBackground(glassTheme() ? glassDrawable(22, 215) : round(Color.WHITE, 6));
        if (glassTheme()) input.setTextColor(TEXT);
        input.setPadding(dp(12), dp(8), dp(12), dp(8));
        input.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        inputBar.addView(input);
        input.setOnClickListener(v -> { if (emojiPanelOpen || plusPanelOpen) closeChatPanels(); });
        // 学微信/Telegram：每个聊天单独存草稿，退出再进来还在
        String draft = prefs.getString("draft_" + c.id, "");
        if (!draft.isEmpty()) { input.setText(draft); input.setSelection(draft.length()); }


        ImageView emoji = new ImageView(this);
        emoji.setImageResource(R.drawable.icon_emoji);
        emoji.setPadding(dp(4), dp(4), dp(4), dp(4));
        emoji.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        emoji.setOnClickListener(v -> toggleEmojiPanel(c));
        emojiButtonView = emoji;
        if (glassTheme()) { emoji.setBackground(glassState(19, 140)); emoji.setColorFilter(GLASS_DEEP); }
        inputBar.addView(emoji);

        ImageView plus = new ImageView(this);
        plus.setImageResource(R.drawable.icon_plus);
        plus.setPadding(dp(4), dp(4), dp(4), dp(4));
        plus.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        plus.setOnClickListener(v -> togglePlusPanel(c));
        plusButtonView = plus;
        if (glassTheme()) { plus.setBackground(glassState(19, 140)); plus.setColorFilter(GLASS_DEEP); }
        inputBar.addView(plus);

        Button send = new Button(this);
        send.setText("发送");
        send.setTextColor(Color.WHITE);
        send.setTextSize(15);
        if (glassTheme()) {
            GradientDrawable sg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{GLASS_ACCENT, GLASS_DEEP});
            sg.setCornerRadius(dp(19));
            sg.setStroke(Math.max(1, dp(1)), Color.argb(170, 255, 255, 255));
            send.setBackground(sg);
        } else send.setBackground(round(GREEN, 6));
        if (glassTheme()) send.setTextColor(Color.WHITE);
        send.setLayoutParams(new LinearLayout.LayoutParams(dp(60), dp(38)));
        send.setOnClickListener(v -> sendMessage());
        send.setVisibility(View.GONE);
        inputBar.addView(send);
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence cs, int a, int b, int c) {}
            public void onTextChanged(CharSequence cs, int a, int b, int c) {
                boolean has = cs.toString().trim().length() > 0;
                send.setVisibility(has ? View.VISIBLE : View.GONE);
                plus.setVisibility(has ? View.GONE : View.VISIBLE);
                // 群聊里刚打完 @：弹成员选择，选中自动补名字
                if (isGroup(current) && c > 0 && cs.length() > 0
                        && cs.charAt(cs.length() - 1) == '@')
                    showAtPicker();
            }
            public void afterTextChanged(Editable e) {}
        });
        root.addView(inputBar);

        setRoot(root);
        if (chatRestoreFromBottom >= 0) {
            final int fromBottom = chatRestoreFromBottom;
            chatRestoreFromBottom = -1;
            msgScroll.post(() -> msgScroll.scrollTo(0,
                    Math.max(0, msgBox.getHeight() - fromBottom)));
        } else if (locateMsgTime > 0 && locateChild >= 0 && locateChild < msgBox.getChildCount()) {
            final View target = msgBox.getChildAt(locateChild);
            locateMsgTime = 0; locateMsgContent = "";
            msgScroll.post(() -> {
                msgScroll.scrollTo(0, Math.max(0, target.getTop() - dp(80)));
                int[] flashes = {0};
                Runnable flash = new Runnable() {
                    public void run() {
                        target.setBackgroundColor(flashes[0] % 2 == 0
                                ? Color.rgb(255, 243, 180) : Color.TRANSPARENT);
                        if (++flashes[0] < 6) target.postDelayed(this, 260);
                        else target.setBackgroundColor(Color.TRANSPARENT);
                    }
                };
                flash.run();
            });
        } else {
            locateMsgTime = 0; locateMsgContent = "";
            scrollBottom();
        }
    }

    private void scrollBottom() {
        if (msgScroll == null) return;
        // 点开聊天直接回最底部：图片/气泡布局完成前 post 可能滚不到底，
        // 布局后再补滚两次，按内容高度算最大值直接落底（不用动画滑）。
        Runnable go = () -> {
            if (msgScroll != null && msgBox != null)
                msgScroll.scrollTo(0, Math.max(0,
                        msgBox.getHeight() - msgScroll.getHeight()));
        };
        msgScroll.post(go);
        msgScroll.postDelayed(go, 90); // 只补一次，不抢用户上滑
    }


    private TextView lastReadLabel;
    private void addTimeLabel(long t) {
        if (t <= 0) return;
        TextView label = tv(formatMsgTime(t), 11, GREY, false);
        label.setGravity(Gravity.CENTER);
        label.setPadding(0, dp(2), 0, dp(10));
        msgBox.addView(label);
    }
    private boolean isToday(long t) {
        java.util.Calendar a = java.util.Calendar.getInstance();
        java.util.Calendar b = java.util.Calendar.getInstance();
        b.setTimeInMillis(t);
        return a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR)
                && a.get(java.util.Calendar.DAY_OF_YEAR) == b.get(java.util.Calendar.DAY_OF_YEAR);
    }
    private void addSystemLabel(String text) {
        TextView label = tv(text, 11, GREY, false);
        label.setGravity(Gravity.CENTER);
        label.setPadding(dp(30), dp(2), dp(30), dp(12));
        msgBox.addView(label);
    }

    private void addReadLabel(boolean read, boolean mine) {
        if (isGroup(current)) return; // 群聊不标已读/未读，和微信一样
        TextView label = tv(read ? "已读" : "未读", 11, GREY, false);
        label.setGravity(mine ? Gravity.END : Gravity.START);
        if (mine) label.setPadding(0, 0, dp(52), dp(8));
        else label.setPadding(dp(52), 0, 0, dp(8));
        msgBox.addView(label);
        if (!read && mine) lastReadLabel = label;
    }
    private void markLastRead() {
        if (lastReadLabel != null) { lastReadLabel.setText("已读"); lastReadLabel = null; }
    }

    private TextView addBubble(boolean mine, String text, boolean typing, Contact sender) {
        bubbleSender = sender;
        TextView r = addBubble(mine, text, typing);
        bubbleSender = null;
        return r;
    }

    /** 群聊里给气泡上方加发送者昵称（显示群成员昵称开关控制）。 */
    private View wrapGroupNick(View content, Contact sender) {
        if (!isGroup(current) || sender == null
                || !prefs.getBoolean("group_show_nick", true)) return content;
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView nick = tv(displayName(sender), 12, GREY, false);
        nick.setPadding(dp(2), 0, 0, dp(3));
        col.addView(nick);
        col.addView(content);
        return col;
    }

    private TextView addBubble(boolean mine, String text, boolean typing) {
        final Contact sender = bubbleSender;
        final int msgIndex = bubbleMsgIndex;
        final long msgTime = bubbleMsgTime;
        final String qName = bubbleQuoteName, qText = bubbleQuoteText;
        final long qTime = bubbleQuoteTime;
        final int qIndex = bubbleQuoteIndex;
        bubbleMsgIndex = -1; bubbleMsgTime = 0;
        setBubbleQuote(null);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(mine ? Gravity.END : Gravity.START);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = dp(8);
        row.setLayoutParams(rp);
        if (msgTime > 0) row.setTag("msg:" + msgTime + ":" + msgIndex);

        if (text != null && text.startsWith("[表情包:") && text.endsWith("]")) {
            String name = text.substring(5, text.length() - 1).trim();
            ImageView img = new ImageView(this);
            if (!loadSticker(img, name)) {
                String uri = customStickerUri(name);
                if (uri != null) img.setImageURI(Uri.parse(uri));
            }
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            img.setLayoutParams(new LinearLayout.LayoutParams(dp(110), dp(110)));
            img.setOnClickListener(v -> previewSticker(null, name));
            img.setOnLongClickListener(v -> { showMessageMenu(text, mine, msgIndex, msgTime); return true; });
            if (mine) {
                row.addView(wrapWithQuote(img, true, qName, qText, qTime, qIndex));
                ImageView av = avatarView(R.drawable.avatar_yibao, 40);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
                ap.leftMargin = dp(8); av.setLayoutParams(ap); row.addView(av);
            } else {
                ImageView av = avatarView(sender != null ? sender : current, 40);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
                ap.rightMargin = dp(8); av.setLayoutParams(ap); row.addView(av);
                row.addView(wrapGroupNick(
                        wrapWithQuote(img, false, qName, qText, qTime, qIndex), sender));
            }
            msgBox.addView(row);
            scrollBottom();
            return tv("", 1, TEXT, false);
        }
        if (text != null && text.startsWith("[视频]")) {
            String vpath = text.substring(4);
            FrameLayout cell = new FrameLayout(this);
            cell.setLayoutParams(new LinearLayout.LayoutParams(dp(170), dp(220)));
            ImageView cover = new ImageView(this);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setBackgroundColor(Color.rgb(35, 35, 35));
            cover.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            Bitmap frame = videoCoverBitmap(vpath);
            if (frame != null) cover.setImageBitmap(frame);
            cell.addView(cover);
            TextView play = tv("▶", 22, Color.WHITE, true);
            play.setGravity(Gravity.CENTER);
            android.graphics.drawable.GradientDrawable pg =
                    new android.graphics.drawable.GradientDrawable();
            pg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            pg.setColor(Color.argb(150, 0, 0, 0));
            play.setBackground(pg);
            FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(52), dp(52),
                    Gravity.CENTER);
            play.setLayoutParams(plp);
            cell.addView(play);
            long durMs = videoDurationMs(vpath);
            TextView dur = tv(new java.io.File(vpath).exists()
                    ? formatDuration(durMs) : "视频不见了", 12, Color.WHITE, true);
            dur.setBackground(round(Color.argb(150, 0, 0, 0), 999));
            dur.setPadding(dp(8), dp(2), dp(8), dp(2));
            FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.RIGHT);
            dlp.rightMargin = dp(8); dlp.bottomMargin = dp(8);
            dur.setLayoutParams(dlp);
            cell.addView(dur);
            cell.setOnClickListener(v -> playChatVideo(vpath));
            cell.setOnLongClickListener(v -> { showMessageMenu(text, mine, msgIndex, msgTime); return true; });
            if (mine) {
                row.addView(wrapWithQuote(cell, true, qName, qText, qTime, qIndex));
                ImageView av = avatarView(R.drawable.avatar_yibao, 40);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
                ap.leftMargin = dp(8); av.setLayoutParams(ap); row.addView(av);
            } else {
                ImageView av = avatarView(sender != null ? sender : current, 40);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
                ap.rightMargin = dp(8); av.setLayoutParams(ap); row.addView(av);
                row.addView(wrapGroupNick(wrapWithQuote(cell, false, qName, qText, qTime, qIndex), sender));
            }
            msgBox.addView(row);
            scrollBottom();
            return tv("", 1, TEXT, false);
        }
        if (text != null && (text.startsWith("[图片表情]") || text.startsWith("[图片]"))) {
            ImageView img = new ImageView(this);
            String imgSrc = text.startsWith("[图片表情]")
                    ? text.substring("[图片表情]".length()) : text.substring(4);
            if (imgSrc.startsWith("/")) img.setImageURI(Uri.fromFile(new java.io.File(imgSrc)));
            else loadUriImage(img, imgSrc);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setLayoutParams(new LinearLayout.LayoutParams(dp(110), dp(110)));
            img.setOnClickListener(v -> showImageLightbox(0,
                    imgSrc.startsWith("/") ? Uri.fromFile(new java.io.File(imgSrc)).toString() : imgSrc));
            img.setOnLongClickListener(v -> { showMessageMenu(text, mine, msgIndex, msgTime); return true; });
            if (mine) {
                row.addView(wrapWithQuote(img, true, qName, qText, qTime, qIndex));
                ImageView av = avatarView(R.drawable.avatar_yibao, 40);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
                ap.leftMargin = dp(8);
                av.setLayoutParams(ap);
                row.addView(av);
            } else {
                ImageView av = avatarView(sender != null ? sender : current, 40);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
                ap.rightMargin = dp(8);
                av.setLayoutParams(ap);
                ap.rightMargin = dp(8); av.setLayoutParams(ap); row.addView(av);
                row.addView(wrapGroupNick(wrapWithQuote(img, false, qName, qText, qTime, qIndex), sender));
            }
            msgBox.addView(row);
            scrollBottom();
            return tv("", 1, TEXT, false);
        }
        if (text != null && text.contains("[视频分享:")) {
            int start = text.indexOf("[视频分享:");
            int end = text.indexOf("]", start);
            if (end > start) {
                String[] parts = text.substring(start + 6, end).split("\\|", -1);
                String why = text.substring(0, start).trim();
                LinearLayout col = new LinearLayout(this);
                col.setOrientation(LinearLayout.VERTICAL);
                if (!why.isEmpty()) {
                    TextView whyTv = tv(why, 16, TEXT, false);
                    whyTv.setBackground(round(mine ? BUBBLE_ME : Color.WHITE, 8));
                    whyTv.setPadding(dp(12), dp(8), dp(12), dp(8));
                    whyTv.setMaxWidth(dp(262));
                    whyTv.setOnLongClickListener(v -> {
                        showMessageMenu(text, mine, msgIndex, msgTime); return true;
                    });
                    col.addView(whyTv);
                }
                View card = videoShareCard(
                        parts.length > 0 ? parts[0] : "视频",
                        parts.length > 1 ? parts[1] : "",
                        parts.length > 2 ? parts[2] : "",
                        parts.length > 3 ? parts[3] : "", 230);
                card.setOnLongClickListener(v -> {
                    showMessageMenu(text, mine, msgIndex, msgTime); return true;
                });
                col.addView(card);
                if (mine) {
                    row.addView(wrapWithQuote(col, true, qName, qText, qTime, qIndex));
                    ImageView av = avatarView(R.drawable.avatar_yibao, 40);
                    LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
                    ap.leftMargin = dp(8); av.setLayoutParams(ap); row.addView(av);
                } else {
                    ImageView av = avatarView(sender != null ? sender : current, 40);
                    LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
                    ap.rightMargin = dp(8); av.setLayoutParams(ap); row.addView(av);
                    row.addView(wrapGroupNick(
                            wrapWithQuote(col, false, qName, qText, qTime, qIndex), sender));
                }
                msgBox.addView(row);
                scrollBottom();
                return tv("", 1, TEXT, false);
            }
        }
        TextView bubble = tv(text, 16, TEXT, false);
        linkifyBubble(bubble, text);
        if (!typing) bubble.setOnLongClickListener(v -> {
            showMessageMenu(text, mine, msgIndex, msgTime); return true;
        });
        if (glassTheme()) {
            GradientDrawable bgd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    mine ? new int[]{Color.argb(232, Color.red(GLASS_BUBBLE_TOP), Color.green(GLASS_BUBBLE_TOP), Color.blue(GLASS_BUBBLE_TOP)),
                                     Color.argb(232, Color.red(GLASS_BUBBLE_BOT), Color.green(GLASS_BUBBLE_BOT), Color.blue(GLASS_BUBBLE_BOT))}
                         : new int[]{Color.argb(222, 255, 255, 255),
                                     Color.argb(222, Color.red(GLASS_TINT), Color.green(GLASS_TINT), Color.blue(GLASS_TINT))});
            bgd.setCornerRadius(dp(14));
            bgd.setStroke(Math.max(1, dp(1)), Color.argb(160, 255, 255, 255));
            bubble.setBackground(bgd);
            bubble.setElevation(dp(1));
        } else bubble.setBackground(round(mine ? BUBBLE_ME : Color.WHITE, 8));
        bubble.setPadding(dp(12), dp(8), dp(12), dp(8));
        bubble.setLineSpacing(0, 1.15f);
        bubble.setMaxWidth(dp(262));
        if (typing) bubble.setTextColor(GREY);

        View bubbleView = bubble;
        if (!typing && current != null && text != null) {
            // 学 WhatsApp/Telegram：双击气泡贴爱心，再双击取消，关掉重开还在
            final String reactKey = "react_" + current.id + "_" + msgTime + "_" + text.hashCode();
            FrameLayout wrap = new FrameLayout(this);
            wrap.setClipChildren(false); wrap.setClipToPadding(false);
            wrap.addView(bubble);
            TextView heart = tv("❤️", 13, TEXT, false);
            heart.setGravity(Gravity.CENTER);
            heart.setBackground(round(Color.WHITE, 999));
            heart.setElevation(dp(2));
            FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(dp(24), dp(24),
                    Gravity.BOTTOM | (mine ? Gravity.START : Gravity.END));
            hp.bottomMargin = -dp(8);
            if (mine) hp.leftMargin = -dp(6); else hp.rightMargin = -dp(6);
            heart.setLayoutParams(hp);
            heart.setVisibility(prefs.getBoolean(reactKey, false) ? View.VISIBLE : View.GONE);
            wrap.addView(heart);
            final long[] lastTap = {0};
            bubble.setOnClickListener(v -> {
                long now = System.currentTimeMillis();
                if (now - lastTap[0] < 320) {
                    boolean on = !prefs.getBoolean(reactKey, false);
                    prefs.edit().putBoolean(reactKey, on).apply();
                    heart.setVisibility(on ? View.VISIBLE : View.GONE);
                    if (on) {
                        heart.setScaleX(0.4f); heart.setScaleY(0.4f);
                        heart.animate().scaleX(1f).scaleY(1f).setDuration(180).start();
                    }
                    lastTap[0] = 0;
                } else lastTap[0] = now;
            });
            bubbleView = wrap;
        }
        if (mine) {
            row.addView(wrapWithQuote(bubbleView, true, qName, qText, qTime, qIndex));
            ImageView av = avatarView(R.drawable.avatar_yibao, 40);
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
            ap.leftMargin = dp(8);
            av.setLayoutParams(ap);
            row.addView(av);
        } else {
            ImageView av = avatarView(sender != null ? sender : current, 40);
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
            ap.rightMargin = dp(8);
            av.setLayoutParams(ap);
            row.addView(av);
            row.addView(wrapGroupNick(wrapWithQuote(bubbleView, false, qName, qText, qTime, qIndex), sender));
        }
        msgBox.addView(row);
        scrollBottom();
        return bubble;
    }

    /** 气泡里的链接可点开（下划线+主题色），长按菜单不受影响。 */
    private void linkifyBubble(TextView bubble, String text) {
        if (text == null) return;
        java.util.List<String> urls = LinkShare.extractUrls(text);
        java.util.List<String> mentions = new ArrayList<>();
        if (isGroup(current)) {
            mentions.add("@怡宝"); mentions.add("@" + myGroupNick());
            mentions.add("@所有人");
            for (Contact m : groupMembers()) {
                mentions.add("@" + displayName(m));
                if (!m.name.equals(displayName(m))) mentions.add("@" + m.name);
                String remark = prefs.getString("remark_" + m.id, "").trim();
                if (!remark.isEmpty()) mentions.add("@" + remark);
            }
        }
        boolean hasMention = false;
        for (String men : mentions) if (text.contains(men)) { hasMention = true; break; }
        if (urls.isEmpty() && !hasMention) return;
        android.text.SpannableString span = new android.text.SpannableString(text);
        for (String men : mentions) {
            int from = 0;
            while (true) {
                int idx = text.indexOf(men, from);
                if (idx < 0) break;
                boolean me = men.equals("@怡宝") || men.equals("@所有人")
                        || men.equals("@" + myGroupNick());
                span.setSpan(new android.text.style.ForegroundColorSpan(
                        me ? Color.rgb(230, 90, 60)
                           : (glassTheme() ? GLASS_DEEP : Color.rgb(70, 90, 120))),
                        idx, idx + men.length(),
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                span.setSpan(new android.text.style.StyleSpan(
                        android.graphics.Typeface.BOLD),
                        idx, idx + men.length(),
                        android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                from = idx + men.length();
            }
        }
        for (String url : urls) {
            int start = text.indexOf(url);
            if (start < 0) continue;
            final String u = url;
            span.setSpan(new android.text.style.ClickableSpan() {
                @Override public void onClick(View v) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }
                    catch (Exception e) { toast("这个链接打不开"); }
                }
                @Override public void updateDrawState(android.text.TextPaint ds) {
                    ds.setColor(glassTheme() ? GLASS_DEEP : Color.rgb(70, 90, 120));
                    ds.setUnderlineText(true);
                }
            }, start, start + url.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        bubble.setText(span);
        if (!urls.isEmpty())
            bubble.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        bubble.setHighlightColor(Color.TRANSPARENT);
    }

    private android.speech.tts.TextToSpeech tts;

    private String saveImageBytes(byte[] bytes) throws Exception {
        java.io.File dir = new java.io.File(getFilesDir(), "images");
        if (!dir.exists()) dir.mkdirs();
        java.io.File f = new java.io.File(dir, "img_" + System.currentTimeMillis() + ".png");
        try (java.io.FileOutputStream os = new java.io.FileOutputStream(f)) {
            os.write(bytes);
        }
        return f.getAbsolutePath();
    }

    private void generateAndSendImage(Contact c, String prompt) {
        generateAndSendImage(c, prompt, null);
    }

    private void generateAndSendImage(Contact c, String prompt, Contact sender) {
        TextView typing = addBubble(false, "画画中……", true, sender);
        new Thread(() -> {
            try {
                String b64;
                if ("chatgpt".equals(providerFor(c))) {
                    if (!chatGpt().connected()) throw new Exception("ChatGPT 还没连接");
                    try {
                        b64 = chatGpt().generateImage(prompt);
                    } catch (Exception e) {
                        String key = apiPref(c, "api_key", "").trim();
                        if (key.isEmpty())
                            throw new Exception("Plus 额度不支持画图，要在 API 设置里填一个能画图的 Key");
                        b64 = ApiClient.generateImage(
                                apiPref(c, "base_url", "https://api.openai.com/v1"), key, prompt);
                    }
                } else {
                    b64 = ApiClient.generateImage(
                            apiPref(c, "base_url", "https://api.openai.com/v1"),
                            apiPref(c, "api_key", "").trim(), prompt);
                }
                byte[] bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT);
                String path = saveImageBytes(bytes);
                JSONArray h = history(c.id);
                JSONObject o = new JSONObject();
                o.put("role", "assistant"); o.put("content", "[图片]" + path);
                if (sender != null) {
                    o.put("sender", sender.id);
                    o.put("senderName", displayName(sender));
                }
                o.put("time", System.currentTimeMillis());
                h.put(o);
                saveHistory(c.id, h);
                runOnUiThread(() -> {
                    if (typing.getParent() != null)
                        msgBox.removeView((View) typing.getParent());
                    if ("chat".equals(screen) && current == c) {
                        markChatRead(c);
                        addBubble(false, "[图片]" + path, false, sender);
                        addReadLabel(true, false);
                    } else notifyMessage(c, "[图片]",
                            sender == null ? null : displayName(sender));
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (typing.getParent() != null)
                        msgBox.removeView((View) typing.getParent());
                    addBubble(false, "唔，没画出来（" + shortError(e) + "）", false, sender);
                });
            }
        }).start();
    }

    private void saveImageToGallery(String path) {
        try {
            android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeFile(path);
            if (bmp == null) { toast("图片读不出来"); return; }
            String url = android.provider.MediaStore.Images.Media.insertImage(
                    getContentResolver(), bmp, "念念图片", "");
            toast(url != null ? "保存到相册啦" : "保存失败");
        } catch (Exception e) {
            toast("保存失败：" + shortError(e));
        }
    }

    private void addToStickers(String path) {
        try {
            JSONArray arr = new JSONArray(prefs.getString("custom_emojis", "[]"));
            arr.put(Uri.fromFile(new java.io.File(path)).toString());
            prefs.edit().putString("custom_emojis", arr.toString()).apply();
            toast("添加好啦，在表情盘 ♡ 里");
        } catch (Exception e) {
            toast("添加失败");
        }
    }

    // ---------- 小猫语音消息（在线音色/系统 TTS，不克隆真人/角色声音） ----------
    private boolean ttsReady = false;
    private String playingVoiceKey = null;
    private final java.util.Map<String, View> voiceDots =
            new java.util.HashMap<>();

    /** 语音听完：记已听并消红点（重进聊天也不再冒）。 */
    private void markVoiceHeard(String voiceKey) {
        if (voiceKey == null || voiceKey.startsWith("preview")) return;
        prefs.edit().putBoolean("voice_heard_" + voiceKey, true).apply();
        runOnUiThread(() -> {
            View dot = voiceDots.get(voiceKey);
            if (dot != null) dot.setVisibility(View.GONE);
        });
    }
    private View playingVoiceIcon = null;
    private android.media.MediaPlayer voicePlayer = null;
    private String voicePlayerUtterance = null;
    // 系统 TTS 念失败时按 utteranceId 退在线合成
    private final java.util.Map<String, Runnable> voiceFallbacks =
            new java.util.HashMap<>();
    private final java.util.Map<String, long[]> voiceTtsWatch =
            new java.util.HashMap<>(); // utteranceId -> {开始时间, 预期毫秒}
    private final android.os.Handler voiceHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable voiceAnim = null;
    private Contact voiceSettingsCat = null; // null=默认音色
    private String voiceSettingsOrigin = "lab";

    private final java.util.List<Runnable> ttsReadyCallbacks = new java.util.ArrayList<>();
    private final java.util.List<Runnable> ttsFailCallbacks = new java.util.ArrayList<>();
    private Runnable ttsInitTimeout = null;
    private int ttsInitGeneration = 0;
    private static final long TTS_INIT_TIMEOUT_MS = 6000;

    private void ensureTts(Runnable onReady) { ensureTts(onReady, null); }

    /** 初始化系统 TTS：最多等 6 秒，超时/失败走 onFail，不无限加载。 */
    private void ensureTts(Runnable onReady, Runnable onFail) {
        if (tts != null && ttsReady) { onReady.run(); return; }
        ttsReadyCallbacks.add(onReady);
        ttsFailCallbacks.add(onFail);
        if (tts != null) return; // 已在初始化，等回调或超时
        final int gen = ++ttsInitGeneration;
        ttsInitTimeout = () -> {
            if (gen != ttsInitGeneration || ttsReady) return;
            failTtsInit(gen);
        };
        voiceHandler.postDelayed(ttsInitTimeout, TTS_INIT_TIMEOUT_MS);
        try {
            tts = new android.speech.tts.TextToSpeech(this, status -> {
                if (gen != ttsInitGeneration) return; // 已超时放弃的旧引擎
                if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                    if (ttsInitTimeout != null)
                        voiceHandler.removeCallbacks(ttsInitTimeout);
                    ttsInitTimeout = null;
                    ttsReady = true;
                    tts.setLanguage(Locale.CHINA);
                    tts.setOnUtteranceProgressListener(
                            new android.speech.tts.UtteranceProgressListener() {
                        @Override public void onStart(String id) {}
                        @Override public void onDone(String id) {
                            // 系统 TTS 假成功（瞬间念完没声音）：退在线合成
                            long[] w = voiceTtsWatch.remove(id);
                            Runnable fb = voiceFallbacks.remove(id);
                            boolean silent = w != null && fb != null
                                    && System.currentTimeMillis() - w[0] < w[1] * 0.35;
                            runOnUiThread(() -> {
                                if (silent) fb.run(); else { markVoiceHeard(id); stopVoiceAnim(id); }
                            });
                        }
                        @Override public void onError(String id) {
                            Runnable fb = voiceFallbacks.remove(id);
                            runOnUiThread(() -> {
                                if (fb != null) fb.run();
                                else stopVoiceAnim(id);
                            });
                        }
                    });
                    java.util.List<Runnable> cbs =
                            new java.util.ArrayList<>(ttsReadyCallbacks);
                    ttsReadyCallbacks.clear();
                    ttsFailCallbacks.clear();
                    runOnUiThread(() -> { for (Runnable r : cbs) r.run(); });
                } else {
                    failTtsInit(gen);
                }
            });
        } catch (Exception e) {
            failTtsInit(gen);
        }
    }

    private void failTtsInit(int gen) {
        if (gen != ttsInitGeneration) return;
        ttsInitGeneration++; // 让迟到的回调失效
        if (ttsInitTimeout != null) voiceHandler.removeCallbacks(ttsInitTimeout);
        ttsInitTimeout = null;
        if (tts != null) {
            try { tts.stop(); tts.shutdown(); } catch (Exception ignored) {}
            tts = null;
        }
        ttsReady = false;
        java.util.List<Runnable> fails = new java.util.ArrayList<>(ttsFailCallbacks);
        ttsReadyCallbacks.clear();
        ttsFailCallbacks.clear();
        runOnUiThread(() -> {
            boolean handled = false;
            for (Runnable r : fails) if (r != null) { r.run(); handled = true; }
            if (!handled) toast("手机系统语音没准备好，去系统设置里看看文字转语音");
        });
    }

    /** 打开系统文字转语音设置，下载中文语音数据。 */
    private void openTtsSettings() {
        String[] actions = {"android.settings.TTS_SETTINGS",
                android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA,
                Settings.ACTION_SETTINGS};
        for (String a : actions) {
            try {
                Intent i = new Intent(a);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return;
            } catch (Exception ignored) {}
        }
        toast("没找到系统语音设置，去手机设置里搜「文字转语音」");
    }

    /** 手机系统 TTS 的中文音色列表。 */
    private java.util.List<android.speech.tts.Voice> chineseVoices() {
        java.util.List<android.speech.tts.Voice> out = new java.util.ArrayList<>();
        if (tts == null || !ttsReady) return out;
        try {
            java.util.Set<android.speech.tts.Voice> all = tts.getVoices();
            if (all != null) for (android.speech.tts.Voice v : all) {
                String lang = v.getLocale() == null ? "" : v.getLocale().getLanguage();
                if ("zh".equals(lang) || "cmn".equals(lang) || "yue".equals(lang))
                    out.add(v);
            }
        } catch (Exception ignored) {}
        java.util.Collections.sort(out, (a, b) -> a.getName().compareTo(b.getName()));
        return out;
    }

    private static boolean looksMale(android.speech.tts.Voice v) {
        String n = v.getName().toLowerCase(Locale.US);
        if (n.contains("female") || n.contains("woman")) return false;
        if (n.contains("male") || n.contains("man") || n.contains("boy")) return true;
        try {
            if (v.getFeatures() != null)
                for (String f : v.getFeatures()) {
                    String fl = f.toLowerCase(Locale.US);
                    if (fl.contains("female")) return false;
                    if (fl.contains("male")) return true;
                }
        } catch (Exception ignored) {}
        return false;
    }

    private static boolean looksFemale(android.speech.tts.Voice v) {
        String n = v.getName().toLowerCase(Locale.US);
        if (n.contains("female") || n.contains("woman") || n.contains("girl")) return true;
        try {
            if (v.getFeatures() != null)
                for (String f : v.getFeatures())
                    if (f.toLowerCase(Locale.US).contains("female")) return true;
        } catch (Exception ignored) {}
        return false;
    }

    /** 这只猫用的音色名：单独选的 > 默认选的 > 自动挑（念念优先低沉男声方向）。 */
    private String voiceNameFor(String catId) {
        String own = prefs.getString("voice_name_" + catId, "");
        if (!own.isEmpty()) return own;
        String def = prefs.getString("voice_name_default", "");
        if (!def.isEmpty() && !"niannian".equals(catId)) return def;
        if ("niannian".equals(catId) && !def.isEmpty()
                && prefs.getBoolean("voice_default_for_niannian", false)) return def;
        return ""; // 空=播放时自动挑
    }

    private android.speech.tts.Voice pickVoice(String catId) {
        java.util.List<android.speech.tts.Voice> voices = chineseVoices();
        if (voices.isEmpty()) return null;
        String want = voiceNameFor(catId);
        if (want.startsWith("preset:") || want.startsWith("online:"))
            return null; // 预设走系统默认引擎，在线音色不走系统
        if (!want.isEmpty())
            for (android.speech.tts.Voice v : voices)
                if (want.equals(v.getName())) return v;
        if ("niannian".equals(catId)) {
            for (android.speech.tts.Voice v : voices)
                if (looksMale(v)) return v; // 低沉男声方向里最接近的
            // 没有标注性别的音色时，选非女声的第一个，配低音调
            for (android.speech.tts.Voice v : voices)
                if (!looksFemale(v)) return v;
        }
        return voices.get(0);
    }

    private float voicePitchFor(String catId) {
        float p = prefs.getFloat("voice_pitch_" + catId, -1f);
        if (p > 0) return p;
        float d = prefs.getFloat("voice_pitch_default", -1f);
        boolean useDefault = !"niannian".equals(catId)
                || prefs.getBoolean("voice_default_for_niannian", false);
        return d > 0 && useDefault ? d : CatVoice.pitch(catId);
    }

    private float voiceRateFor(String catId) {
        float r = prefs.getFloat("voice_rate_" + catId, -1f);
        if (r > 0) return r;
        float d = prefs.getFloat("voice_rate_default", -1f);
        boolean useDefault = !"niannian".equals(catId)
                || prefs.getBoolean("voice_default_for_niannian", false);
        return d > 0 && useDefault ? d : CatVoice.rate(catId);
    }

    private void speakWithCatVoice(String text, String catId, String utteranceId,
                                   Float pitchOverride, Float rateOverride,
                                   String voiceNameOverride) {
        final float pitch = pitchOverride != null ? pitchOverride : voicePitchFor(catId);
        final float rate = rateOverride != null ? rateOverride : voiceRateFor(catId);
        String want = voiceNameOverride != null && !voiceNameOverride.isEmpty()
                ? voiceNameOverride : voiceNameFor(catId);
        if ("niannian".equals(catId)
                && !prefs.getString("voice_qwen_key", "").trim().isEmpty()
                && (want.isEmpty() || want.startsWith("qwen:"))) {
            speakQwen(text, utteranceId);
            return;
        }
        // 选了在线音色：直接在线合成（云希少年感等），不依赖手机系统语音
        if (want.startsWith("online:")) {
            String vid = want.substring("online:".length());
            if (OnlineVoice.isOnlineVoice(vid)) {
                speakOnline(text, catId, utteranceId, vid, pitch, rate);
                return;
            }
        }
        // 没单独选系统音色时走在线合成：能校验音频，不发无声语音
        if (want.isEmpty() || want.startsWith("preset:")) {
            speakOnline(text, catId, utteranceId,
                    OnlineVoice.defaultFor(catId), pitch, rate);
            return;
        }
        final String wantFinal = want;
        ensureTts(() -> {
            try {
                java.util.List<android.speech.tts.Voice> voices = chineseVoices();
                // 手机没中文音色（试听没声的根因）：退在线音色，预设的音调语速照样生效
                if (voices.isEmpty()) {
                    speakOnline(text, catId, utteranceId,
                            OnlineVoice.defaultFor(catId), pitch, rate);
                    return;
                }
                android.speech.tts.Voice v = null;
                boolean preset = wantFinal.startsWith("preset:");
                if (!preset && !wantFinal.isEmpty()) {
                    for (android.speech.tts.Voice cand : voices)
                        if (wantFinal.equals(cand.getName())) { v = cand; break; }
                }
                if (v == null && !preset) v = pickVoice(catId);
                if (v != null) tts.setVoice(v);
                else {
                    int lang = tts.setLanguage(Locale.CHINA);
                    if (lang == android.speech.tts.TextToSpeech.LANG_MISSING_DATA
                            || lang == android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED) {
                        speakOnline(text, catId, utteranceId,
                                OnlineVoice.defaultFor(catId), pitch, rate);
                        return;
                    }
                }
                tts.setPitch(pitch);
                tts.setSpeechRate(rate);
                voiceFallbacks.put(utteranceId, () -> speakOnline(text, catId,
                        utteranceId, OnlineVoice.defaultFor(catId), pitch, rate));
                voiceTtsWatch.put(utteranceId, new long[]{System.currentTimeMillis(),
                        CatVoice.durationSec(text, catId) * 1000L});
                java.util.List<String> segs = CatVoice.splitForSpeech(text);
                int r = android.speech.tts.TextToSpeech.SUCCESS;
                for (int i = 0; i < segs.size(); i++) {
                    int mode = i == 0
                            ? android.speech.tts.TextToSpeech.QUEUE_FLUSH
                            : android.speech.tts.TextToSpeech.QUEUE_ADD;
                    String uid = i == segs.size() - 1 ? utteranceId
                            : utteranceId + "_seg" + i;
                    r = tts.speak(segs.get(i), mode, null, uid);
                    if (r == android.speech.tts.TextToSpeech.ERROR) break;
                    if (i + 1 < segs.size())
                        tts.playSilentUtterance(
                                CatVoice.pauseMsAfter(segs.get(i), i), mode, null);
                }
                if (segs.isEmpty()) r = android.speech.tts.TextToSpeech.ERROR;
                if (r == android.speech.tts.TextToSpeech.ERROR) {
                    voiceFallbacks.remove(utteranceId);
                    speakOnline(text, catId, utteranceId,
                            OnlineVoice.defaultFor(catId), pitch, rate);
                }
            } catch (Exception e) {
                speakOnline(text, catId, utteranceId,
                        OnlineVoice.defaultFor(catId), pitch, rate);
            }
        }, () -> speakOnline(text, catId, utteranceId,
                OnlineVoice.defaultFor(catId), pitch, rate));
    }

    private void speakQwen(String text, String utteranceId) {
        speakOnline(text, "niannian", utteranceId,
                OnlineVoice.defaultFor("niannian"),
                voicePitchFor("niannian"), voiceRateFor("niannian"));
    }

    /** 合成并校验音频、写缓存；多通道重试。成功返回缓存文件，失败返回 null。 */
    private java.io.File fetchVoiceAudio(String text, String catId,
                                         float pitch, float rate) {
        String line = CatVoice.voiceLine(text);
        if (line.isEmpty()) return null;
        String want = voiceNameFor(catId);
        // 念念 Qwen B 版优先，失败退在线音色
        if ("niannian".equals(catId)
                && !prefs.getString("voice_qwen_key", "").trim().isEmpty()
                && (want.isEmpty() || want.startsWith("qwen:"))) {
            try {
                java.io.File cache = voiceCacheFile(line, "qwen-b-emo", 0, 0);
                if (validCacheFile(cache, line)) return cache;
                cache.delete();
                String key = prefs.getString("voice_qwen_key", "").trim();
                for (int attempt = 0; attempt < 2; attempt++) {
                    try {
                        byte[] audio = OnlineVoice.synthesizeQwen(line, key);
                        if (writeCacheAtomic(cache, audio, line)) return cache;
                    } catch (Exception ignored) {}
                }
            } catch (Exception ignored) {}
        }
        String voiceId = want.startsWith("online:")
                && OnlineVoice.isOnlineVoice(want.substring(7))
                ? want.substring(7) : OnlineVoice.defaultFor(catId);
        int pitchHz = Math.max(-50, Math.min(50, Math.round((pitch - 1f) * 100)));
        int ratePct = Math.max(-50, Math.min(50, Math.round((rate - 1f) * 100)));
        try {
            java.io.File cache = voiceCacheFile(line, voiceId, pitchHz, ratePct);
            if (validCacheFile(cache, line)) return cache;
            cache.delete(); // 坏缓存失效重合成
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    byte[] audio = OnlineVoice.synthesize(line, voiceId, pitchHz, ratePct);
                    if (writeCacheAtomic(cache, audio, line)) return cache;
                } catch (Exception ignored) {}
            }
            try {
                byte[] audio = OnlineVoice.synthesizeBaidu(line, rate);
                if (writeCacheAtomic(cache, audio, line)) return cache;
            } catch (Exception ignored) {}
        } catch (Exception ignored) {}
        return null;
    }

    /** 发语音前预合成校验：明确选了系统音色的不预合成（播放时有看门狗兜底）。 */
    private boolean prefetchVoiceOk(String text, String catId) {
        String want = voiceNameFor(catId);
        boolean explicitSystem = !want.isEmpty() && !want.startsWith("online:")
                && !want.startsWith("preset:") && !want.startsWith("qwen:");
        if (explicitSystem) return true;
        return fetchVoiceAudio(text, catId,
                voicePitchFor(catId), voiceRateFor(catId)) != null;
    }

    private boolean validCacheFile(java.io.File cache, String text) {
        try {
            if (cache == null || !cache.exists() || cache.length() < 4000)
                return false;
            byte[] b = java.nio.file.Files.readAllBytes(cache.toPath());
            return OnlineVoice.validAudio(b, text);
        } catch (Exception e) { return false; }
    }

    private boolean writeCacheAtomic(java.io.File cache, byte[] audio, String text) {
        if (!OnlineVoice.validAudio(audio, text)) return false;
        try {
            java.io.File tmp = new java.io.File(cache.getParent(),
                    cache.getName() + ".tmp");
            try (java.io.FileOutputStream os = new java.io.FileOutputStream(tmp)) {
                os.write(audio);
            }
            if (!validCacheFile(tmp, text)) { tmp.delete(); return false; }
            cache.delete();
            if (!tmp.renameTo(cache)) {
                try (java.io.FileOutputStream os =
                             new java.io.FileOutputStream(cache)) { os.write(audio); }
                tmp.delete();
            }
            return validCacheFile(cache, text);
        } catch (Exception e) { return false; }
    }

    /** 在线合成播放：合成校验通过才播，失败明确报原因并展开文字。 */
    private void speakOnline(String text, String catId, String utteranceId,
                             String voiceId, float pitch, float rate) {
        speakOnline(text, catId, utteranceId, voiceId, pitch, rate, false);
    }
    private void speakOnline(String text, String catId, String utteranceId,
                             String voiceId, float pitch, float rate, boolean retried) {
        stopVoicePlayer();
        if (utteranceId != null && utteranceId.startsWith("preview"))
            toast("正在合成语音，稍等一下");
        new Thread(() -> {
            java.io.File cache = fetchVoiceAudio(text, catId, pitch, rate);
            runOnUiThread(() -> {
                if (cache != null) playVoiceFile(cache, utteranceId, text, catId, pitch, rate, retried);
                else {
                    toast("这条语音没合成出来，先看文字吧");
                    stopVoiceAnim(utteranceId);
                }
            });
        }).start();
    }

    private java.io.File voiceCacheFile(String text, String voiceId,
                                        int pitchHz, int ratePct) throws Exception {
        java.io.File dir = new java.io.File(getCacheDir(), "voice_cache");
        if (!dir.exists()) dir.mkdirs();
        String key = OnlineVoice.cacheKey(text, voiceId, pitchHz, ratePct);
        byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest(key.getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (byte b : digest) sb.append(String.format(Locale.US, "%02x", b));
        return new java.io.File(dir, sb.toString() + ".mp3");
    }

    private void playVoiceFile(java.io.File file, String utteranceId,
                               String text, String catId, float pitch, float rate,
                               boolean retried) {
        stopVoicePlayer();
        try {
            voicePlayer = new android.media.MediaPlayer();
            voicePlayerUtterance = utteranceId;
            voicePlayer.setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            voicePlayer.setDataSource(file.getAbsolutePath());
            voicePlayer.setOnCompletionListener(mp -> {
                stopVoicePlayer();
                markVoiceHeard(utteranceId);
                stopVoiceAnim(utteranceId);
            });
            voicePlayer.setOnErrorListener((mp, what, extra) -> {
                stopVoicePlayer();
                file.delete(); // 坏缓存删掉重合成一次
                if (!retried) speakOnline(text, catId, utteranceId,
                        OnlineVoice.defaultFor(catId), pitch, rate, true);
                else { toast("这条语音播不出来，先看文字吧"); stopVoiceAnim(utteranceId); }
                return true;
            });
            voicePlayer.prepare();
            int durMs = voicePlayer.getDuration();
            if (durMs > 0 && durMs < 700) { // 无声/残缺音频不播
                stopVoicePlayer();
                file.delete();
                if (!retried) speakOnline(text, catId, utteranceId,
                        OnlineVoice.defaultFor(catId), pitch, rate, true);
                else { toast("这条语音没声音，先看文字吧"); stopVoiceAnim(utteranceId); }
                return;
            }
            voicePlayer.start();
        } catch (Exception e) {
            stopVoicePlayer();
            file.delete();
            if (!retried) speakOnline(text, catId, utteranceId,
                    OnlineVoice.defaultFor(catId), pitch, rate, true);
            else { toast("语音播放失败，先看文字吧"); stopVoiceAnim(utteranceId); }
        }
    }

    private void stopVoicePlayer() {
        if (voicePlayer != null) {
            try { voicePlayer.stop(); } catch (Exception ignored) {}
            try { voicePlayer.release(); } catch (Exception ignored) {}
            voicePlayer = null;
            voicePlayerUtterance = null;
        }
    }

    private void stopVoiceAnim(String utteranceId) {
        if (utteranceId != null && !utteranceId.equals(playingVoiceKey)) return;
        playingVoiceKey = null;
        if (voiceAnim != null) voiceHandler.removeCallbacks(voiceAnim);
        voiceAnim = null;
        if (playingVoiceIcon != null) {
            playingVoiceIcon.setAlpha(1f);
            playingVoiceIcon.setScaleX(1f);
            playingVoiceIcon.setScaleY(1f);
            playingVoiceIcon = null;
        }
    }

    /** 微信式语音气泡：时长、点击播放/停止、播放动画、未听红点、长按转文字。 */
    private void addVoiceBubble(String text, int durSec, Contact sender) {
        final int msgIndex = bubbleMsgIndex;
        final long msgTime = bubbleMsgTime;
        final String qName = bubbleQuoteName, qText = bubbleQuoteText;
        final long qTime = bubbleQuoteTime;
        final int qIndex = bubbleQuoteIndex;
        bubbleMsgIndex = -1; bubbleMsgTime = 0;
        setBubbleQuote(null);
        final String catId = sender != null ? sender.id
                : (current != null ? current.id : "niannian");
        final int dur = durSec > 0 ? durSec : CatVoice.durationSec(text, catId);
        final String chatId = current != null ? current.id : catId;
        final String voiceKey = chatId + "_" + msgIndex + "_"
                + Integer.toHexString(text == null ? 0 : text.hashCode());
        final String legacyVoiceKey = catId + "_" + msgTime + "_" + msgIndex;

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.START);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = dp(12);
        row.setLayoutParams(rp);
        if (msgTime > 0) row.setTag("msg:" + msgTime + ":" + msgIndex);

        ImageView av = avatarView(sender != null ? sender : current, 40);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
        ap.rightMargin = dp(8);
        av.setLayoutParams(ap);
        row.addView(av);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bubble = new LinearLayout(this);
        bubble.setOrientation(LinearLayout.HORIZONTAL);
        bubble.setGravity(Gravity.CENTER_VERTICAL);
        int width = dp(96) + Math.min(dp(110), dur * dp(9));
        bubble.setLayoutParams(new LinearLayout.LayoutParams(
                width, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (glassTheme()) {
            GradientDrawable bgd = new GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{Color.argb(222, 255, 255, 255),
                            Color.argb(222, Color.red(GLASS_TINT),
                                    Color.green(GLASS_TINT), Color.blue(GLASS_TINT))});
            bgd.setCornerRadius(dp(18));
            bgd.setStroke(Math.max(1, dp(1)), Color.argb(160, 255, 255, 255));
            bubble.setBackground(bgd);
            bubble.setElevation(dp(1));
        } else bubble.setBackground(round(Color.WHITE, 8));
        bubble.setPadding(dp(14), dp(10), dp(14), dp(10));

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.icon_voice);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(22), dp(22)));
        if (glassTheme()) icon.setColorFilter(GLASS_DEEP);
        bubble.addView(icon);

        // 声波小条，播放时跳动
        LinearLayout wave = new LinearLayout(this);
        wave.setOrientation(LinearLayout.HORIZONTAL);
        wave.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        wp.leftMargin = dp(8);
        wave.setLayoutParams(wp);
        final View[] bars = new View[5];
        int[] heights = {8, 14, 18, 12, 7};
        for (int i = 0; i < bars.length; i++) {
            View bar = new View(this);
            bar.setBackground(round(glassTheme() ? GLASS_DEEP : GREY, 999));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(3), dp(heights[i]));
            bp.rightMargin = dp(4);
            bar.setLayoutParams(bp);
            bars[i] = bar;
            wave.addView(bar);
        }
        bubble.addView(wave);

        TextView durTv = tv(dur + "″", 15, TEXT, false);
        bubble.addView(durTv);

        // 转文字完整显示：深色文字 + 不透明圆角底，主题深色图案盖不住；
        // 宽度按字数自适应（短句框短），上限屏幕 70%，超长才换行，原文不截断
        final TextView transcript = tv(CatPersona.transcriptDisplay(text, dur), 14, TEXT, false);
        transcript.setPadding(dp(10), dp(8), dp(10), dp(8));
        transcript.setBackground(round(Color.argb(242, 255, 255, 255), 10));
        transcript.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.70f));
        LinearLayout.LayoutParams trp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trp.topMargin = dp(5);
        transcript.setLayoutParams(trp);
        transcript.setSingleLine(false);
        transcript.setEllipsize(null);
        transcript.setMaxLines(Integer.MAX_VALUE);
        boolean textShown = prefs.getBoolean("voice_text_" + voiceKey, false);
        transcript.setVisibility(textShown ? View.VISIBLE : View.GONE);
        // 气泡下方常驻「转文字」小按钮，不用长按猜入口
        final TextView toggleText = tv(textShown ? "收起文字" : "转文字", 12,
                Color.rgb(90, 90, 90), false);
        toggleText.setPadding(dp(10), dp(5), dp(10), dp(5));
        toggleText.setBackground(round(Color.argb(200, 240, 240, 240), 999));
        toggleText.setVisibility(View.VISIBLE);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = dp(5);
        toggleText.setLayoutParams(tlp);
        final Runnable toggleTranscript = () -> {
            boolean show = transcript.getVisibility() != View.VISIBLE;
            transcript.setVisibility(show ? View.VISIBLE : View.GONE);
            toggleText.setText(show ? "收起文字" : "转文字");
            prefs.edit().putBoolean("voice_text_" + voiceKey, show).apply();
        };
        toggleText.setOnClickListener(v -> toggleTranscript.run());

        final View dot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(Color.rgb(250, 81, 81));
        dot.setBackground(dotBg);
        LinearLayout.LayoutParams dotp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dotp.leftMargin = dp(6);
        dotp.topMargin = dp(6);
        dot.setLayoutParams(dotp);
        boolean heard = prefs.getBoolean("voice_heard_" + voiceKey, false)
                || prefs.getBoolean("voice_heard_" + legacyVoiceKey, false);
        voiceDots.put(voiceKey, dot);
        dot.setVisibility(heard ? View.GONE : View.VISIBLE);

        bubble.setOnClickListener(v -> {
            if (voiceKey.equals(playingVoiceKey)) {
                if (tts != null) tts.stop();
                stopVoicePlayer();
                stopVoiceAnim(voiceKey);
                return;
            }
            stopVoiceAnim(playingVoiceKey);
            playingVoiceKey = voiceKey;
            playingVoiceIcon = icon;
            final int[] tick = {0};
            voiceAnim = new Runnable() {
                @Override public void run() {
                    if (!voiceKey.equals(playingVoiceKey)) return;
                    tick[0]++;
                    for (int i = 0; i < bars.length; i++) {
                        float s = 0.55f + 0.45f * (float) Math.abs(
                                Math.sin((tick[0] + i * 1.7) * 0.9));
                        bars[i].setScaleY(s);
                    }
                    icon.setAlpha(tick[0] % 2 == 0 ? 1f : 0.45f);
                    voiceHandler.postDelayed(this, 180);
                }
            };
            voiceHandler.post(voiceAnim);
            speakWithCatVoice(CatPersona.cleanGrammar(text), catId, voiceKey, null, null, null);
        });
        bubble.setOnLongClickListener(v -> {
            String[] actions = {transcript.getVisibility() == View.VISIBLE
                    ? "收起文字" : "转文字", "引用", "复制文字", "删除"};
            new AlertDialog.Builder(this)
                    .setTitle("语音消息")
                    .setItems(actions, (d, which) -> {
                        if (which == 0) {
                            toggleTranscript.run();
                        } else if (which == 1) {
                            showQuoteBar(text,
                                    sender == null ? displayName(current)
                                            : displayName(sender),
                                    sender == null ? current.id : sender.id,
                                    msgTime, msgIndex);
                        } else if (which == 2) {
                            android.content.ClipboardManager cm =
                                    (android.content.ClipboardManager)
                                            getSystemService(CLIPBOARD_SERVICE);
                            cm.setPrimaryClip(android.content.ClipData
                                    .newPlainText("voice", text));
                            toast("复制好啦");
                        } else deleteMessageAt(msgIndex, msgTime, text);
                    })
                    .show();
            return true;
        });

        col.addView(bubble);
        if (qText != null && !qText.isEmpty())
            col.addView(wrapWithQuote(new View(this), false, qName, qText, qTime, qIndex));
        col.addView(toggleText);
        col.addView(transcript);
        row.addView(wrapGroupNick(col, sender));
        row.addView(dot);
        msgBox.addView(row);
        scrollBottom();
    }

    private String voicePreviewLine(String catId) {
        if ("niannian".equals(catId)) return "怡宝，今天怎么样？吃饭了吗，我刚忙完。";
        if ("xiaoxiao".equals(catId)) return "哈哈哈怡宝你快看这个，笑死我了。";
        if ("tuanzi".equals(catId)) return "怡宝，团子想吃零食了。";
        if ("yunyun".equals(catId)) return "怡宝，我晚上不睡的，深夜陪你聊天。";
        if ("bodian".equals(catId)) return "怡宝，我在呢，慢慢说。";
        return "怡宝，我在呢，今天也陪你聊天。";
    }

    /** 音色选择页：cat 为 null 是默认音色，否则是这只猫单独的音色。
     *  在线音色置顶立即可选可试听（不依赖手机系统语音），系统音色异步补在下面。 */
    private void showVoiceSettings(Contact cat, String origin) {
        screen = "voicesettings";
        voiceSettingsCat = cat;
        voiceSettingsOrigin = origin;
        final String catId = cat != null ? cat.id : "default";
        final String title = cat != null
                ? displayName(cat) + "的音色" : "默认音色";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar(title, true, null, ""));
        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(4), dp(14), dp(24));
        scroll.addView(box);
        root.addView(scroll);
        setRoot(root);

        TextView intro = tv(cat != null && "niannian".equals(cat.id)
                ? "念念只留 Qwen B 版。填好百炼 API Key 就用 B 版念，Key 只存在手机里。"
                : "在线音色不用手机系统语音，点「试听」就能听，点一行选定。"
                        + (cat != null ? "不单独选就跟随默认音色。" : ""),
                13, GREY, false);
        intro.setLineSpacing(dp(2), 1f);
        box.addView(intro);

        final String selected = prefs.getString("voice_name_" + catId, "");
        final float[] pitch = {voicePitchFor(cat != null ? cat.id : "niannian")};
        final float[] rate = {voiceRateFor(cat != null ? cat.id : "niannian")};
        if (cat != null) {
            float ownP = prefs.getFloat("voice_pitch_" + cat.id, -1f);
            if (ownP > 0) pitch[0] = ownP;
            float ownR = prefs.getFloat("voice_rate_" + cat.id, -1f);
            if (ownR > 0) rate[0] = ownR;
        } else {
            float dpv = prefs.getFloat("voice_pitch_default", -1f);
            pitch[0] = dpv > 0 ? dpv : 1.0f;
            float drv = prefs.getFloat("voice_rate_default", -1f);
            rate[0] = drv > 0 ? drv : 1.0f;
        }
        final java.util.List<Object[]> selectableRows = new java.util.ArrayList<>();
        final LinearLayout[] sliderViews = new LinearLayout[2];
        final String speakCat = cat != null ? cat.id : "niannian";

        if (cat != null) {
            LinearLayout followRow = voiceRow("跟随默认音色", selected.isEmpty(),
                    v -> {
                        prefs.edit().remove("voice_name_" + catId).apply();
                        markVoiceRowSelected(selectableRows, "");
                        toast("好，" + displayName(cat) + "跟随默认音色");
                    },
                    v -> speakWithCatVoice(voicePreviewLine(cat.id), cat.id,
                            "preview_follow", pitch[0], rate[0], null));
            selectableRows.add(new Object[]{"", "跟随默认音色", followRow});
            box.addView(followRow);
        }

        // 在线音色：手机系统语音没中文数据时靠它出声
        TextView onlineTitle = tv("在线音色（推荐，不用系统语音）", 15, TEXT, true);
        onlineTitle.setPadding(0, dp(18), 0, 0);
        box.addView(onlineTitle);
        if (cat != null && "niannian".equals(cat.id)) {
            EditText qwenKey = tdInput("百炼 API Key（sk-开头）",
                    prefs.getString("voice_qwen_key", ""), false);
            box.addView(qwenKey);
            Button saveKey = bigButton("保存 Key 并试听 B 版", GREEN, Color.WHITE);
            saveKey.setOnClickListener(v -> {
                prefs.edit().putString("voice_qwen_key",
                        qwenKey.getText().toString().trim())
                        .putString("voice_name_niannian", "qwen:b").apply();
                speakWithCatVoice(voicePreviewLine("niannian"), "niannian",
                        "preview_qwen_b", pitch[0], rate[0], "qwen:b");
            });
            box.addView(saveKey);
        }
        for (String[] voice : OnlineVoice.VOICES) {
            if (cat != null && "niannian".equals(cat.id)) break;
            final String vid = voice[0];
            final String label = voice[1]
                    + (vid.equals(OnlineVoice.defaultFor(speakCat)) && cat != null
                            ? " · 默认" : "");
            final String key = "online:" + vid;
            LinearLayout row = voiceRow(label, key.equals(selected),
                    click -> {
                        SharedPreferences.Editor ed = prefs.edit()
                                .putString("voice_name_" + catId, key);
                        if (cat == null)
                            ed.putBoolean("voice_default_for_niannian", true);
                        ed.apply();
                        markVoiceRowSelected(selectableRows, key);
                        toast("选好啦，" + voice[1]);
                    },
                    click -> speakWithCatVoice(voicePreviewLine(speakCat), speakCat,
                            "preview_" + key, pitch[0], rate[0], key));
            selectableRows.add(new Object[]{key, label, row});
            box.addView(row);
        }

        // 系统音色/内置预设：异步找，找到再补进来，不挡在线音色
        LinearLayout sysBox = new LinearLayout(this);
        sysBox.setOrientation(LinearLayout.VERTICAL);
        TextView sysLoading = tv("正在找手机里的系统音色……", 13, GREY, false);
        sysLoading.setPadding(0, dp(18), 0, 0);
        sysBox.addView(sysLoading);
        box.addView(sysBox);
        ensureTts(
                () -> fillSystemVoices(sysBox, cat, origin, catId, speakCat,
                        selectableRows, sliderViews, pitch, rate, true),
                () -> fillSystemVoices(sysBox, cat, origin, catId, speakCat,
                        selectableRows, sliderViews, pitch, rate, false));

        // 音调 / 语速滑杆
        LinearLayout tune = labCard("音调和语速",
                "拉完点试听听听。音调越低声音越沉，语速越慢越温柔。");
        sliderViews[0] = voiceSlider("音调", pitch[0], 0.5f, 1.6f, val -> {
            pitch[0] = val;
            prefs.edit().putFloat("voice_pitch_" + catId, val).apply();
        });
        tune.addView(sliderViews[0]);
        sliderViews[1] = voiceSlider("语速", rate[0], 0.6f, 1.4f, val -> {
            rate[0] = val;
            prefs.edit().putFloat("voice_rate_" + catId, val).apply();
        });
        tune.addView(sliderViews[1]);
        Button preview = bigButton("试听一句", GREEN, Color.WHITE);
        preview.setOnClickListener(v -> speakWithCatVoice(
                voicePreviewLine(speakCat), speakCat,
                "preview_tune", pitch[0], rate[0],
                prefs.getString("voice_name_" + catId, "")));
        tune.addView(preview);
        box.addView(tune);

        Button sysBtn = bigButton("去系统设置下载中文语音", Color.WHITE, TEXT);
        sysBtn.setOnClickListener(v -> openTtsSettings());
        box.addView(sysBtn);
        Button retryBtn = bigButton("重新找系统音色", Color.WHITE, TEXT);
        retryBtn.setOnClickListener(v -> {
            if (tts != null) {
                try { tts.stop(); tts.shutdown(); } catch (Exception ignored) {}
                tts = null;
            }
            ttsReady = false;
            showVoiceSettings(cat, origin);
        });
        box.addView(retryBtn);
    }

    /** 系统音色区：枚举到中文音色就列出来，枚举不到给内置预设（播放时自动退在线）。 */
    private void fillSystemVoices(LinearLayout sysBox, Contact cat, String origin,
                                  String catId, String speakCat,
                                  java.util.List<Object[]> selectableRows,
                                  LinearLayout[] sliderViews,
                                  float[] pitch, float[] rate, boolean ttsOk) {
        if (!"voicesettings".equals(screen)) return;
        sysBox.removeAllViews();
        java.util.List<android.speech.tts.Voice> voices = ttsOk
                ? chineseVoices() : new java.util.ArrayList<>();
        final String selected = prefs.getString("voice_name_" + catId, "");
        TextView title = tv(voices.isEmpty()
                ? "手机系统音色（没找到中文的）" : "手机系统音色", 15, TEXT, true);
        title.setPadding(0, dp(18), 0, 0);
        sysBox.addView(title);
        if (voices.isEmpty()) {
            TextView none = tv(ttsOk
                    ? "这台手机的系统语音没报出中文音色，选上面的在线音色就能出声；"
                            + "下面的预设选了也会自动用在线音色念。"
                    : "手机系统语音没准备好（等了 6 秒没回应），选上面的在线音色就能出声。",
                    13, GREY, false);
            none.setPadding(0, dp(8), 0, 0);
            none.setLineSpacing(dp(2), 1f);
            sysBox.addView(none);
            for (String[] preset : CatVoice.PRESETS) {
                final String presetLabel = preset[1];
                final float presetPitch = Float.parseFloat(preset[2]);
                final float presetRate = Float.parseFloat(preset[3]);
                final String presetKey = "preset:" + preset[0];
                LinearLayout row = voiceRow(presetLabel, presetKey.equals(selected),
                        click -> {
                            SharedPreferences.Editor ed = prefs.edit()
                                    .putString("voice_name_" + catId, presetKey)
                                    .putFloat("voice_pitch_" + catId, presetPitch)
                                    .putFloat("voice_rate_" + catId, presetRate);
                            if (cat == null)
                                ed.putBoolean("voice_default_for_niannian", true);
                            ed.apply();
                            pitch[0] = presetPitch;
                            rate[0] = presetRate;
                            markVoiceRowSelected(selectableRows, presetKey);
                            syncVoiceSliders(sliderViews, pitch[0], rate[0]);
                            toast("选好啦，" + presetLabel);
                        },
                        click -> speakWithCatVoice(voicePreviewLine(speakCat), speakCat,
                                "preview_" + presetKey, presetPitch, presetRate,
                                presetKey));
                selectableRows.add(new Object[]{presetKey, presetLabel, row});
                sysBox.addView(row);
            }
            return;
        }
        for (android.speech.tts.Voice v : voices) {
            final String name = v.getName();
            String label = name
                    + (looksMale(v) ? " · 男声" : looksFemale(v) ? " · 女声" : "");
            LinearLayout row = voiceRow(label, name.equals(selected),
                    click -> {
                        SharedPreferences.Editor ed = prefs.edit()
                                .putString("voice_name_" + catId, name);
                        if (cat == null)
                            ed.putBoolean("voice_default_for_niannian", true);
                        ed.apply();
                        markVoiceRowSelected(selectableRows, name);
                        toast("选好啦，就是这个音色");
                    },
                    click -> speakWithCatVoice(voicePreviewLine(speakCat), speakCat,
                            "preview_" + name, pitch[0], rate[0], name));
            selectableRows.add(new Object[]{name, label, row});
            sysBox.addView(row);
        }
    }

    private void markVoiceRowSelected(java.util.List<Object[]> rows, String key) {
        for (Object[] r : rows) {
            LinearLayout row = (LinearLayout) r[2];
            TextView name = (TextView) row.getChildAt(0);
            boolean sel = key.equals(r[0]);
            name.setText((sel ? "● " : "○ ") + r[1]);
            name.setTypeface(null, sel ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    private void syncVoiceSliders(LinearLayout[] sliders, float pitch, float rate) {
        if (sliders[0] != null)
            ((android.widget.SeekBar) sliders[0].getChildAt(1))
                    .setProgress(Math.round((pitch - 0.5f) / 1.1f * 100));
        if (sliders[1] != null)
            ((android.widget.SeekBar) sliders[1].getChildAt(1))
                    .setProgress(Math.round((rate - 0.6f) / 0.8f * 100));
    }

    private LinearLayout voiceRow(String label, boolean selected,
                                  View.OnClickListener onSelect,
                                  View.OnClickListener onPreview) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(glassTheme() ? glassDrawable(16, 185) : round(Color.WHITE, 12));
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        row.setLayoutParams(lp);
        TextView name = tv((selected ? "● " : "○ ") + label, 14, TEXT, selected);
        name.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(name);
        TextView listen = tv("试听", 14, glassTheme() ? GLASS_DEEP : GREEN, true);
        listen.setPadding(dp(12), dp(6), dp(4), dp(6));
        listen.setOnClickListener(onPreview);
        row.addView(listen);
        row.setOnClickListener(onSelect);
        return row;
    }

    private interface VoiceSliderCb { void onValue(float v); }

    private LinearLayout voiceSlider(String label, float value, float min, float max,
                                     VoiceSliderCb cb) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, dp(10), 0, 0);
        TextView t = tv(label + "  " + String.format(Locale.US, "%.2f", value),
                14, TEXT, false);
        col.addView(t);
        android.widget.SeekBar bar = new android.widget.SeekBar(this);
        bar.setMax(100);
        bar.setProgress(Math.round((value - min) / (max - min) * 100));
        bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar sb, int progress,
                                                    boolean fromUser) {
                float v = min + (max - min) * progress / 100f;
                t.setText(label + "  " + String.format(Locale.US, "%.2f", v));
                if (fromUser) cb.onValue(v);
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar sb) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar sb) {}
        });
        col.addView(bar);
        return col;
    }

    private void showMessageMenu(String text, boolean mine, int msgIndex, long msgTime) {
        java.util.List<String> actionList = new java.util.ArrayList<>(java.util.Arrays.asList(
                "复制", "转发", "收藏", "删除", "多选", "引用", "提醒", "朗读", "翻译", "搜一搜"));
        if (text.startsWith("[图片]") || text.startsWith("[图片表情]"))
            actionList.addAll(java.util.Arrays.asList("保存图片", "添加到表情"));
        if (text.startsWith("[表情包:"))
            actionList.add("添加到表情");
        if (text.startsWith("[视频]"))
            actionList.add("保存视频");
        if (mine && recallable(text, msgIndex, msgTime)) actionList.add(0, "撤回");
        String[] actions = actionList.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("消息")
                .setItems(actions, (d, which) -> {
                    switch (actions[which]) {
                        case "撤回": recallMessage(text, msgIndex, msgTime); break;
                        case "复制": {
                            android.content.ClipboardManager cm =
                                    (android.content.ClipboardManager)
                                            getSystemService(CLIPBOARD_SERVICE);
                            cm.setPrimaryClip(android.content.ClipData
                                    .newPlainText("msg", text));
                            toast("复制好啦");
                            break;
                        }
                        case "转发": forwardMessages(new String[]{text}); break;
                        case "收藏": {
                            try {
                                JSONArray fav = new JSONArray(
                                        prefs.getString("favorites", "[]"));
                                fav.put(new JSONObject()
                                        .put("from", displayName(current))
                                        .put("text", text)
                                        .put("time", System.currentTimeMillis()));
                                prefs.edit().putString("favorites", fav.toString()).apply();
                                toast("收藏好啦，在「我 → 我的收藏」看");
                            } catch (Exception ignored) {}
                            break;
                        }
                        case "删除": deleteMessageAt(msgIndex, msgTime, text); break;
                        case "多选": multiSelect(); break;
                        case "引用": {
                            String qName = mine ? myGroupNick() : displayName(current);
                            String qId = mine ? "yibao" : current.id;
                            JSONArray hh = history(current.id);
                            int li = locateMessage(hh, msgIndex, msgTime, text);
                            if (li >= 0) {
                                JSONObject lo = hh.optJSONObject(li);
                                if (lo != null && "assistant".equals(lo.optString("role"))) {
                                    qId = lo.optString("sender", current.id);
                                    qName = lo.optString("senderName", "");
                                    if (qName.isEmpty()) {
                                        Contact sc = contactById(qId);
                                        qName = sc == null ? displayName(current)
                                                : displayName(sc);
                                    }
                                }
                            }
                            showQuoteBar(text, qName, qId, msgTime, msgIndex);
                            break;
                        }
                        case "提醒": remindMessage(text); break;
                        case "朗读":
                            if (tts == null) tts = new android.speech.tts.TextToSpeech(this,
                                    status -> {
                                        if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                                            tts.setLanguage(java.util.Locale.CHINESE);
                                            tts.speak(text,
                                                    android.speech.tts.TextToSpeech.QUEUE_FLUSH,
                                                    null, "msg");
                                        }
                                    });
                            else tts.speak(text,
                                    android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "msg");
                            break;
                        case "翻译": translateMessage(text); break;
                        case "保存视频": {
                            saveVideoToGallery(text.substring(4));
                            break;
                        }
                        case "保存图片": {
                            String path = text.startsWith("[图片]")
                                    ? text.substring(4) : text.substring(6);
                            if (path.startsWith("content://") || path.startsWith("file://")) {
                                try {
                                    java.io.InputStream in = getContentResolver()
                                            .openInputStream(Uri.parse(path));
                                    java.io.ByteArrayOutputStream bos =
                                            new java.io.ByteArrayOutputStream();
                                    byte[] buf = new byte[8192]; int n;
                                    while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                                    in.close();
                                    path = saveImageBytes(bos.toByteArray());
                                } catch (Exception ignored) {}
                            }
                            saveImageToGallery(path);
                            break;
                        }
                        case "添加到表情": {
                            try {
                                String path;
                                if (text.startsWith("[表情包:")) {
                                    String name = text.substring(5, text.length() - 1).trim();
                                    java.io.InputStream in = null;
                                    for (String ext : new String[]{".webp", ".gif", ".jpg"}) {
                                        try {
                                            in = getAssets().open("stickers/" + name + ext);
                                            break;
                                        } catch (Exception ignored) {}
                                    }
                                    if (in == null) throw new Exception("表情不存在");
                                    java.io.ByteArrayOutputStream bos =
                                            new java.io.ByteArrayOutputStream();
                                    byte[] buf = new byte[8192]; int n;
                                    while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                                    in.close();
                                    path = saveImageBytes(bos.toByteArray());
                                } else {
                                    path = text.startsWith("[图片]")
                                            ? text.substring(4) : text.substring(6);
                                    if (path.startsWith("content://")) {
                                        java.io.InputStream in = getContentResolver()
                                                .openInputStream(Uri.parse(path));
                                        java.io.ByteArrayOutputStream bos =
                                                new java.io.ByteArrayOutputStream();
                                        byte[] buf = new byte[8192]; int n;
                                        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
                                        in.close();
                                        path = saveImageBytes(bos.toByteArray());
                                    }
                                }
                                addToStickers(path);
                            } catch (Exception e) {
                                toast("添加失败：" + shortError(e));
                            }
                            break;
                        }
                        case "搜一搜":
                            try {
                                startActivity(new Intent(Intent.ACTION_WEB_SEARCH)
                                        .putExtra(android.app.SearchManager.QUERY, text));
                            } catch (Exception e) {
                                try {
                                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                                            "https://www.baidu.com/s?wd="
                                                    + java.net.URLEncoder.encode(text, "UTF-8"))));
                                } catch (Exception ignored) {}
                            }
                            break;
                    }
                }).show();
    }

    /** 按下标+时间定位消息身份；下标对不上时按时间+内容找，找不到返回 -1。 */
    private int locateMessage(JSONArray h, int msgIndex, long msgTime, String text) {
        if (msgIndex >= 0 && msgIndex < h.length()) {
            JSONObject o = h.optJSONObject(msgIndex);
            if (o != null && (msgTime == 0 || o.optLong("time", 0) == msgTime))
                return msgIndex;
        }
        if (msgTime > 0) {
            for (int i = h.length() - 1; i >= 0; i--) {
                JSONObject o = h.optJSONObject(i);
                if (o != null && o.optLong("time", 0) == msgTime
                        && text.equals(o.optString("content"))) return i;
            }
        }
        return -1;
    }

    /** 微信撤回：自己发的、2 分钟内。 */
    private boolean recallable(String text, int msgIndex, long msgTime) {
        JSONArray h = history(current.id);
        int i = locateMessage(h, msgIndex, msgTime, text);
        if (i < 0) {
            for (int j = h.length() - 1; j >= 0; j--) {
                JSONObject o = h.optJSONObject(j);
                if (o != null && "user".equals(o.optString("role"))
                        && text.equals(o.optString("content"))) { i = j; break; }
            }
        }
        if (i < 0) return false;
        JSONObject o = h.optJSONObject(i);
        return o != null && "user".equals(o.optString("role"))
                && System.currentTimeMillis() - o.optLong("time", 0) <= 2 * 60 * 1000L;
    }
    private void recallMessage(String text, int msgIndex, long msgTime) {
        JSONArray h = history(current.id);
        int located = locateMessage(h, msgIndex, msgTime, text);
        for (int i = h.length() - 1; i >= 0; i--) {
            if (located >= 0 && i != located) continue;
            JSONObject o = h.optJSONObject(i);
            if (o != null && "user".equals(o.optString("role"))
                    && text.equals(o.optString("content"))) {
                if (System.currentTimeMillis() - o.optLong("time", 0) > 2 * 60 * 1000L) {
                    toast("超过 2 分钟啦，撤不回了"); return;
                }
                try {
                    o.put("role", "system");
                    o.put("content", "你撤回了一条消息");
                } catch (Exception ignored) {}
                saveHistory(current.id, h);
                openChat(current);
                if (!text.startsWith("[")) {
                    // 微信：撤回后可重新编辑（2 分钟内），把原文放回输入框
                    input.setText(text);
                    input.setSelection(text.length());
                    toast("已撤回，原文放回输入框啦");
                } else toast("已撤回");
                return;
            }
        }
    }
    private void forwardMessages(String[] texts) {
        java.util.List<Contact> targets = visibleContacts();
        String[] names = new String[targets.size()];
        for (int i = 0; i < targets.size(); i++) names[i] = displayName(targets.get(i));
        new AlertDialog.Builder(this)
                .setTitle("转发给")
                .setItems(names, (d, which) -> {
                    Contact t = targets.get(which);
                    JSONArray h = history(t.id);
                    try {
                        for (String text : texts) {
                            JSONObject o = new JSONObject();
                            o.put("role", "user"); o.put("content", text);
                            o.put("time", System.currentTimeMillis());
                            h.put(o);
                        }
                    } catch (Exception ignored) {}
                    saveHistory(t.id, h);
                    toast("转发给" + displayName(t) + "啦");
                }).show();
    }

    /** 删单条：按下标+时间身份删，相同内容不会误删别条。 */
    private void deleteMessageAt(int msgIndex, long msgTime, String text) {
        JSONArray h = history(current.id);
        int i = locateMessage(h, msgIndex, msgTime, text);
        if (i < 0) { // 身份丢了（群聊等）：退而删最后一条同内容
            for (int j = h.length() - 1; j >= 0; j--) {
                JSONObject o = h.optJSONObject(j);
                if (o != null && text.equals(o.optString("content"))) { i = j; break; }
            }
        }
        if (i >= 0) deleteMessageIndices(new int[]{i});
    }

    private void deleteMessageIndices(int[] indices) {
        JSONArray h = history(current.id);
        java.util.Set<Integer> drop = new java.util.HashSet<>();
        for (int i : indices) drop.add(i);
        JSONArray out = new JSONArray();
        for (int i = 0; i < h.length(); i++) {
            if (drop.contains(i)) continue;
            JSONObject o = h.optJSONObject(i);
            if (o != null) out.put(o);
        }
        saveHistory(current.id, out);
        toast("删掉啦");
        openChat(current);
    }

    private void multiSelect() {
        JSONArray h = history(current.id);
        java.util.List<String> msgs = new java.util.ArrayList<>();
        for (int i = 0; i < h.length(); i++) {
            JSONObject o = h.optJSONObject(i);
            if (o != null) msgs.add(o.optString("content"));
        }
        if (msgs.isEmpty()) { toast("还没有消息"); return; }
        String[] items = msgs.toArray(new String[0]);
        boolean[] checked = new boolean[items.length];
        new AlertDialog.Builder(this)
                .setTitle("选择消息")
                .setMultiChoiceItems(items, checked, (d, which, isChecked) ->
                        checked[which] = isChecked)
                .setPositiveButton("转发", (d, w) -> {
                    java.util.List<String> sel = new java.util.ArrayList<>();
                    for (int i = 0; i < items.length; i++) if (checked[i]) sel.add(items[i]);
                    if (!sel.isEmpty()) forwardMessages(sel.toArray(new String[0]));
                })
                .setNegativeButton("删除", (d, w) -> {
                    java.util.List<Integer> sel = new java.util.ArrayList<>();
                    for (int i = 0; i < items.length; i++) if (checked[i]) sel.add(i);
                    if (!sel.isEmpty()) {
                        int[] idx = new int[sel.size()];
                        for (int i = 0; i < sel.size(); i++) idx[i] = sel.get(i);
                        deleteMessageIndices(idx);
                    }
                })
                .setNeutralButton("取消", null)
                .show();
    }

    private void remindMessage(String text) {
        String[] options = {"10 分钟后", "1 小时后", "明天这个时候"};
        long[] delays = {10 * 60_000L, 60 * 60_000L, 24 * 60 * 60_000L};
        new AlertDialog.Builder(this)
                .setTitle("提醒我")
                .setItems(options, (d, which) -> {
                    try {
                        Intent intent = new Intent(this, ReminderReceiver.class);
                        intent.putExtra("text", text);
                        android.app.PendingIntent pi = android.app.PendingIntent.getBroadcast(
                                this, (int) (System.currentTimeMillis() % 100000), intent,
                                android.app.PendingIntent.FLAG_UPDATE_CURRENT
                                        | android.app.PendingIntent.FLAG_IMMUTABLE);
                        android.app.AlarmManager am =
                                (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
                        am.set(android.app.AlarmManager.RTC_WAKEUP,
                                System.currentTimeMillis() + delays[which], pi);
                        toast("好，" + options[which] + "提醒你");
                    } catch (Exception e) {
                        toast("提醒没设上");
                    }
                }).show();
    }

    private void translateMessage(String text) {
        if (!hasApi(current)) { toast("先接上 ChatGPT 或 API Key 才能翻译"); return; }
        toast("翻译中……");
        Contact c = current;
        new Thread(() -> {
            try {
                JSONArray h = new JSONArray();
                h.put(new JSONObject().put("role", "user").put("content", text));
                String out = chatAny(c,
                        "把用户的话翻译成另一种语言：中文译英文，英文译中文。只输出译文。",
                        h);
                runOnUiThread(() -> new AlertDialog.Builder(this)
                        .setTitle("翻译").setMessage(out)
                        .setPositiveButton("好", null).show());
            } catch (Exception e) {
                runOnUiThread(() -> toast("翻译失败：" + shortError(e)));
            }
        }).start();
    }

    private void showFavorites() {
        screen = "favorites";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar("我的收藏", true, null, ""));
        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(10), dp(16), dp(24));
        try {
            JSONArray fav = new JSONArray(prefs.getString("favorites", "[]"));
            if (fav.length() == 0) box.addView(tv("还没有收藏，长按消息可以收藏", 14, GREY, false));
            for (int i = fav.length() - 1; i >= 0; i--) {
                JSONObject o = fav.optJSONObject(i);
                if (o == null) continue;
                TextView item = tv(o.optString("from") + "：" + o.optString("text"),
                        15, TEXT, false);
                item.setBackground(glassTheme() ? glassDrawable(16, 185) : round(Color.WHITE, 10));
                item.setPadding(dp(12), dp(10), dp(12), dp(10));
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
                ip.bottomMargin = dp(10);
                item.setLayoutParams(ip);
                final int idx = i;
                item.setOnLongClickListener(v -> {
                    new AlertDialog.Builder(this).setTitle("删除这条收藏？")
                            .setPositiveButton("删除", (d, w) -> {
                                try {
                                    JSONArray f2 = new JSONArray(
                                            prefs.getString("favorites", "[]"));
                                    f2.remove(idx);
                                    prefs.edit().putString("favorites", f2.toString()).apply();
                                } catch (Exception ignored) {}
                                showFavorites();
                            }).setNegativeButton("取消", null).show();
                    return true;
                });
                box.addView(item);
            }
        } catch (Exception ignored) {}
        scroll.addView(box);
        root.addView(scroll);
        setRoot(root);
    }

    // ---------- 猫咪小分队群聊接话：随机 1-3 只错开回，@到的必回 ----------
    private void showAtPicker() {
        java.util.List<Contact> members = groupMembers();
        if (members.isEmpty() || input == null) return;
        String[] names = new String[members.size() + 1];
        for (int i = 0; i < members.size(); i++) names[i] = displayName(members.get(i));
        names[members.size()] = "所有人";
        new AlertDialog.Builder(this).setTitle("选择要提醒的人")
                .setItems(names, (d, which) -> {
                    if (input == null) return;
                    input.append(names[which] + " ");
                    input.setSelection(input.getText().length());
                    input.requestFocus();
                })
                .setNegativeButton("取消", null).show();
    }

    /** 群里 @到谁：显示名/原名/备注都认。 */
    private java.util.List<Contact> mentionedMembers(String text,
            java.util.List<Contact> members) {
        java.util.List<Contact> out = new ArrayList<>();
        if (text == null) return out;
        for (Contact m : members) {
            String remark = prefs.getString("remark_" + m.id, "").trim();
            if (text.contains("@" + displayName(m)) || text.contains("@" + m.name)
                    || (!remark.isEmpty() && text.contains("@" + remark)))
                out.add(m);
        }
        return out;
    }

    private boolean mentionsMe(String text) {
        return text != null && (text.contains("@怡宝")
                || text.contains("@" + myGroupNick()) || text.contains("@所有人"));
    }

    /** 历史里最后一条消息的引用信息（给下一只小猫引用回复用）。 */
    private QuoteRef lastQuoteRef(Contact group, String role, String senderId) {
        JSONArray h = history(group.id);
        for (int i = h.length() - 1; i >= 0; i--) {
            JSONObject o = h.optJSONObject(i);
            if (o == null || !role.equals(o.optString("role"))) continue;
            if (senderId != null && !senderId.equals(o.optString("sender"))) continue;
            String name = "user".equals(role) ? myGroupNick()
                    : o.optString("senderName", "");
            String id = "user".equals(role) ? "yibao" : o.optString("sender", "");
            return new QuoteRef(id, name, stripLegacyQuote(o.optString("content", "")),
                    o.optLong("time", 0), i);
        }
        return null;
    }

    private void groupReply(Contact group, String userText) {
        groupReply(group, userText, null);
    }

    private void groupReply(Contact group, String userText, QuoteRef userQuote) {
        java.util.List<Contact> members = groupMembers();
        if (members.isEmpty()) {
            addSystemLabel("群里没有小猫啦，点右上角把小猫加进来");
            return;
        }
        Random rnd = new Random();
        // @谁谁必须回复；引用了谁的话谁也必须回复；@所有人全员回复
        java.util.List<Contact> mentioned = mentionedMembers(userText, members);
        if (userQuote != null && userQuote.valid())
            for (Contact m : members)
                if (m.id.equals(userQuote.senderId) && !mentioned.contains(m))
                    mentioned.add(m);
        boolean atAll = userText.contains("@所有人");
        int target;
        if (atAll) target = members.size();
        else if (!mentioned.isEmpty()) target = mentioned.size();
        else {
            int roll = rnd.nextInt(10);
            target = roll < 4 ? 1 : (roll < 8 ? 2 : 3);
            // 开放话题（问去哪玩之类）：至少3只各表态互相讨论，不只顺着怡宝聊
            if (userText.contains("?") || userText.contains("？")
                    || userText.contains("哪里") || userText.contains("去哪")
                    || userText.contains("什么") || userText.contains("吗")
                    || userText.contains("呢"))
                target = Math.max(target, 3);
        }
        target = Math.min(Math.max(target, mentioned.size()), members.size());
        java.util.List<Contact> others = new ArrayList<>(members);
        others.removeAll(mentioned);
        java.util.Collections.shuffle(others, rnd);
        final java.util.List<Contact> queue = new ArrayList<>(mentioned);
        for (Contact m : others) {
            if (queue.size() >= target) break;
            queue.add(m);
        }
        new Thread(() -> {
          synchronized (replyLock(group.id)) {
            String linkNote = LinkShare.linkNote(userText);
            String topic = CatPersona.groupTopic(userText);
            StringBuilder transcript = new StringBuilder("怡宝：").append(userText);
            String prevName = "怡宝", prevText = userText;
            QuoteRef prevQuote = lastQuoteRef(group, "user", null);
            if (prevQuote == null)
                prevQuote = new QuoteRef("yibao", myGroupNick(), userText, 0, -1);
            java.util.Set<String> responded = new java.util.HashSet<>();
            // 防重复上下文：本轮已说台词（带说话者），生成时作为禁重清单传给下一只猫
            java.util.List<String> roundSaid = new ArrayList<>();
            java.util.List<String> roundSaidNamed = new ArrayList<>();
            int turn = 0;
            // 队列式接话：猫在回复里 @了谁，谁就排进队列必须回复（每只每轮至多一次，防循环）
            while (!queue.isEmpty() && turn < members.size() + 2) {
                Contact member = queue.remove(0);
                if (!responded.add(member.id)) continue;
                final int myTurn = turn++;
                try { Thread.sleep(myTurn == 0 ? 500 + rnd.nextInt(700)
                        : 900 + rnd.nextInt(1400)); }
                catch (InterruptedException ignored) {}
                final TextView[] typing = new TextView[1];
                runOnUiThread(() -> {
                    if ("chat".equals(screen) && current == group && msgBox != null)
                        typing[0] = addBubble(false, "正在输入…", true, member);
                });
                String reply = groupTurnReply(member, group, linkNote, topic,
                        transcript.toString(), prevName, prevText, userText,
                        myTurn == 0, rnd, roundSaidNamed, null);
                reply = shortenGroupReply(reply);
                // 防重复守卫：和本轮任何一只猫太像/复读怡宝/纯附和，都不许发出去。
                // 先带明确禁令重试生成（最多2次，防烧额度），仍撞话换本地人设句/新角度兜底。
                for (int tries = 0; tries < 3 && groupReplyRejected(reply, roundSaid, userText);
                        tries++) {
                    String ban = "\n【重试禁令】你上一版「" + reply.replaceAll("\\s+", " ")
                            + "」和本轮别人说的话太像或复读了怡宝，被系统拦下了。"
                            + "这次换一个完全不同的立场或角度，按你的人设说一句新的，"
                            + "不许只换几个字。";
                    reply = shortenGroupReply(groupTurnReply(member, group, linkNote, topic,
                            transcript.toString(), prevName, prevText, userText,
                            false, rnd, roundSaidNamed, ban));
                }
                if (groupReplyRejected(reply, roundSaid, userText))
                    reply = distinctGroupFallback(member, prevName, prevText, topic,
                            roundSaid, userText, rnd);
                roundSaid.add(reply);
                roundSaidNamed.add(displayName(member) + "：" + reply);
                // 引用回复：气泡下附引用块，标明在回谁的哪句
                deliverPaced(group, reply, typing[0], member,
                        myTurn == 0 && CatVoice.wantsVoice(userText), prevQuote);
                if (mentionsMe(reply)) {
                    final String who = displayName(member);
                    runOnUiThread(() -> {
                        if ("chat".equals(screen) && current == group)
                            toast(who + " @了你");
                    });
                }
                transcript.append("\n").append(displayName(member)).append("：").append(reply);
                prevName = displayName(member); prevText = reply;
                QuoteRef mine = lastQuoteRef(group, "assistant", member.id);
                if (mine != null) prevQuote = mine;
                // 猫 @了别的猫：被@的必须回复，排到队首
                for (Contact m : mentionedMembers(reply, members))
                    if (!responded.contains(m.id) && !queue.contains(m))
                        queue.add(0, m);
                try { Thread.sleep(500 + rnd.nextInt(700)); }
                catch (InterruptedException ignored) {}
            }
            // 没人@时偶尔再有一只接话聊起来（@轮次已经够热闹就不加）
            if (mentioned.isEmpty() && !atAll && rnd.nextInt(10) < 5) {
                java.util.List<Contact> pool = new ArrayList<>(members);
                pool.removeIf(m -> responded.contains(m.id));
                if (!pool.isEmpty()) {
                    Contact member = pool.get(rnd.nextInt(pool.size()));
                    try { Thread.sleep(900 + rnd.nextInt(1200)); }
                    catch (InterruptedException ignored) {}
                    final TextView[] typing = new TextView[1];
                    runOnUiThread(() -> {
                        if ("chat".equals(screen) && current == group && msgBox != null)
                            typing[0] = addBubble(false, "正在输入…", true, member);
                    });
                    String reply = shortenGroupReply(groupTurnReply(member, group,
                            linkNote, topic, transcript.toString(), prevName,
                            prevText, userText, false, rnd, roundSaidNamed, null));
                    for (int tries = 0; tries < 2 && groupReplyRejected(reply, roundSaid, userText); tries++)
                        reply = shortenGroupReply(groupTurnReply(member, group,
                                linkNote, topic, transcript.toString(), prevName,
                                prevText, userText, false, rnd, roundSaidNamed,
                                "\n【重试禁令】上一版和本轮别人太像被拦下了，换立场角度重新说。"));
                    if (groupReplyRejected(reply, roundSaid, userText))
                        reply = distinctGroupFallback(member, prevName, prevText, topic,
                                roundSaid, userText, rnd);
                    if (!groupReplyRejected(reply, roundSaid, userText))
                        deliverPaced(group, reply, typing[0], member, false, prevQuote);
                }
            }
          }
        }).start();
    }

    /** 群聊防重复守卫：空/纯附和/与本轮已说太像/复读怡宝，一律不许发。 */
    private boolean groupReplyRejected(String reply, java.util.List<String> roundSaid,
                                       String userText) {
        if (reply == null || CatPersona.normalizeCompare(reply).isEmpty()) return true;
        if (CatPersona.isPureEcho(reply)) return true;
        if (CatPersona.echoesUser(reply, userText)) return true;
        if (CatPersona.templateRepeat(reply, roundSaid, false)) return true;
        if (CatPersona.presumptionSuspect(reply, userText)) return true;
        if (!CatPersona.isNicknameCall(userText)
                && CatPersona.relevanceSuspect(reply, userText, null)) return true;
        return CatPersona.tooSimilar(reply, roundSaid);
    }

    /**
     * 重试后仍撞话的兜底：先抽本地人设句（最多12次），再从换角度池里挑
     * 第一句通过守卫的；宁可换立场提问，也不把重复台词发出去。
     */
    private String distinctGroupFallback(Contact member, String prevName, String prevText,
                                         String topic, java.util.List<String> roundSaid,
                                         String userText, Random rnd) {
        for (int i = 0; i < 12; i++) {
            String t = shortenGroupReply(CatPersona.groupChatLine(
                    member.id, member.name, member.persona, ownExtra(member),
                    false, prevName, prevText, topic, rnd));
            if (!groupReplyRejected(t, roundSaid, userText)) return t;
        }
        String who = prevName == null || prevName.isEmpty() ? "怡宝" : prevName;
        String[] angles = {
                "我换个角度想，" + who + "，这事急不来，先定个小目标怎么样",
                "我和你们想的不太一样，我更在意先把眼前这步走稳",
                who + "，我先问个具体的，你们最想先解决哪一件",
                "这题我有保留意见，等我听完再站队，先说说理由嘛",
                "我投先试小一点的方案，翻车了也好改，你们呢",
                who + "，光聊不行呀，定个时间真去做才算数",
                "我认真听着呢，刚才那句我没听全，谁补一下重点",
                "换我表态：开心最重要，别的都可以慢慢商量",
                who + "，我站你这边，但我想加个小条件，先吃饱再说",
                "这事我越想越觉得有意思，怡宝你是怎么想到的呀",
                "我先不抢结论，抛个问题：要是反过来会怎么样",
                who + "，你这句我记小本本上了，回头要兑现的哦"};
        int start = Math.abs((member.id + topic).hashCode()) % angles.length;
        for (int i = 0; i < angles.length; i++) {
            String t = angles[(start + i) % angles.length];
            if (!groupReplyRejected(t, roundSaid, userText)) return t;
        }
        // 角度池全被占（极端情况）：带自己名字的提问句，保证与已说不同
        return displayName(member) + "冒个泡听你们说完，我再认真表态好不好";
    }

    /** 群聊每句更短：最多2个气泡，每泡截到一句短话。 */
    private String shortenGroupReply(String reply) {
        if (reply == null) return "";
        java.util.List<String> parts = splitReply(reply);
        if (parts.isEmpty()) return reply.trim();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(2, parts.size()); i++) {
            String part = parts.get(i).trim();
            if (!part.startsWith("[表情包:") && part.length() > 40)
                part = part.substring(0, 39) + "…";
            if (sb.length() > 0) sb.append("\n");
            sb.append(part);
        }
        return sb.toString();
    }

    /** 群聊一轮里的一句：带话题链生成，跑题校验不过重抽一次，再不过走话题链本地池。 */
    private String groupTurnReply(Contact member, Contact group, String linkNote,
                                  String topic, String transcript, String prevName,
                                  String prevText, String userText, boolean firstTurn,
                                  Random rnd, java.util.List<String> roundSaidNamed,
                                  String banNote) {
        String reply = "";
        try {
            reply = hasApi(member)
                    ? callGroupApi(member, history(group.id), linkNote, topic,
                            transcript, prevName, prevText, userText, roundSaidNamed, banNote)
                    : firstTurn ? localGroupReply(member, userText, linkNote)
                    : CatPersona.groupChatLine(member.id, member.name, member.persona,
                            ownExtra(member), false, prevName, prevText, topic, rnd);
        } catch (Exception ignored) {}
        reply = cleanGroupReply(member, reply);
        if (reply.isEmpty() || CatPersona.groupOffTopic(reply, topic, prevName)) {
            String redrawn = "";
            // 防重复重试轮不再叠加跑题重抽，控制每只猫的 API 调用次数防烧额度
            if (hasApi(member) && banNote == null) try {
                redrawn = cleanGroupReply(member, callGroupApi(member, history(group.id),
                        linkNote, topic,
                        transcript + "\n（你上一版跑题了，重写：引用块会标明你在回" + prevName
                                + "接住上一句具体内容，只聊"
                                + CatPersona.groupTopicLabel(topic)
                                + "，不许提无关的人设日常）",
                        prevName, prevText, userText, roundSaidNamed, banNote));
            } catch (Exception ignored) {}
            reply = !redrawn.isEmpty() && !CatPersona.groupOffTopic(redrawn, topic, prevName)
                    ? redrawn
                    : CatPersona.groupChatLine(member.id, member.name, member.persona,
                            ownExtra(member), false, prevName, prevText, topic, rnd);
        }
        return reply;
    }

    /** 去掉模型可能带的名字前缀/内部标记，串人设判废返回空走本地池。 */
    private String cleanGroupReply(Contact member, String reply) {
        String r = cleanFor(member, reply);
        return r == null ? "" : r;
    }

    private String callGroupApi(Contact member, JSONArray history) throws Exception {
        return callGroupApi(member, history, "");
    }

    private String callGroupApi(Contact member, JSONArray history, String linkNote)
            throws Exception {
        return callGroupApi(member, history, linkNote, null, null, null, null,
                null, null, null);
    }

    private String callGroupApi(Contact member, JSONArray history, String linkNote,
                                String topic, String transcript, String prevName,
                                String prevText, String userText,
                                java.util.List<String> roundSaidNamed, String banNote)
            throws Exception {
        StringBuilder names = new StringBuilder();
        for (Contact m : groupMembers()) {
            if (names.length() > 0) names.append("、");
            names.append(displayName(m)).append("（")
                    .append(CatPersona.rosterLine(m.id, m.name, m.persona,
                            ownExtra(m))).append("）");
        }
        String persona = personaFor(member);
        persona += "\n你现在在微信群聊「" + groupName() + "」里。群成员有：怡宝（群昵称"
                + myGroupNick() + "）、" + names + "。念念不在这个群里。"
                + "\n你是" + displayName(member) + "，只能以你自己的身份说话，不要替其他小猫说话，"
                + "不要把其他小猫认成怡宝，怡宝只有一位。回复不要带自己的名字前缀。"
                + "\n群聊氛围：每句更短，一次只发 1 个气泡、8到25个字（最多2个短气泡，每句一行分隔，绝不用 || 或 ||| 符号），"
                + "按你自己的人设画像调整语气口癖，和其他小猫说法不一样，不许和别人说一样的话。"
                + "App 会在气泡下附引用块标明你在回谁，所以不用点名、不用说接一下谁的话/展开说说这类元话术，直接回内容。"
                + "\n讨论规则：怡宝只是抛话题，你要有自己的想法和偏好，给出你的选择和理由；"
                + "可以和别的小猫意见不一样、互相讨论甚至轻轻反驳，不要只顺着怡宝的话附和、不要只反问怡宝。"
                + "轮到你时先回应上一只小猫的观点，再亮出你自己的想法。"
                + "\n@规则：怡宝 @你或引用你的话，你必须正面回应；你想让某只小猫接话就 @她，她会回复；"
                + "直接问怡宝时可以 @怡宝，她会收到提示，但别每句都@。";
        if (topic != null)
            persona += CatPersona.groupTopicPrompt(topic, transcript, prevName, prevText);
        // 每只猫按自己人设抽塔罗定语气内容，牌名绝不出现
        if (prefs.getBoolean("lab_dsh_tarot", true))
            persona += "\n" + tarotDraw(history)
                    + "把牌意化进你的人设语气里说这句，绝不提塔罗、牌名、抽牌。";
        persona += stickerInstruction(member);
        persona += LinkShare.personaNote(linkNote);
        persona += TimeSense.contextPrompt(System.currentTimeMillis(),
                previousMessageTime(history));
        persona += CatPersona.antiRepeatPrompt(recentAssistantOf(history));
        // 防重复上下文：本轮其他小猫已说台词逐条列为禁重，重试时附被拦台词
        persona += CatPersona.forbiddenPrompt(roundSaidNamed, userText);
        if (banNote != null && !banNote.isEmpty()) persona += banNote;
        persona += shortTermPrompt(member, history);
        // 历史里标清每句话是谁说的：自己的放 assistant，其他人放 user 并带名字标记
        JSONArray transformed = new JSONArray();
        int start = Math.max(0, history.length() - 60);
        for (int i = start; i < history.length(); i++) {
            JSONObject o = history.optJSONObject(i);
            if (o == null) continue;
            String role = o.optString("role");
            String content = o.optString("content");
            if ("system".equals(role)) continue;
            if (!"user".equals(role) && CatPersona.devLeakSuspect(content)) continue;
            JSONObject copy = new JSONObject();
            if ("user".equals(role)) {
                if (content.startsWith("[图片") || content.startsWith("[视频]")) {
                    JSONArray one = new JSONArray();
                    one.put(o);
                    JSONArray vision = visionHistory(one);
                    if (vision.length() > 0) { transformed.put(vision.opt(0)); continue; }
                }
                copy.put("role", "user");
                QuoteRef uq = quoteOf(o);
                copy.put("content", "【" + myGroupNick() + "说】"
                        + stripLegacyQuote(content)
                        + (uq != null && uq.valid()
                            ? "（引用了" + uq.senderName + "的话：「"
                                + quoteSummary(uq.text) + "」）" : ""));
            } else if (member.id.equals(o.optString("sender"))) {
                copy.put("role", "assistant");
                copy.put("content", content);
            } else {
                String who = o.optString("senderName");
                if (who.isEmpty()) who = "群里的小猫";
                String shown = content.startsWith("[图片") ? "（发了一张图片）"
                        : content.startsWith("[视频]") ? "（发了一段视频）"
                        : content.startsWith("[表情包:") ? "（发了一个表情包）" : content;
                QuoteRef cq = quoteOf(o);
                if (cq != null && cq.valid())
                    shown += "（引用了" + cq.senderName + "的话：「"
                            + quoteSummary(cq.text) + "」）";
                copy.put("role", "user");
                copy.put("content", "【" + who + "说】" + shown);
            }
            transformed.put(copy);
        }
        String reply = chatAny(member, persona, transformed);
        maybeAutoMemory(member, history);
        String cleaned = cleanFor(member, reply);
        return cleaned == null ? "" : cleaned; // 判废走本地群聊池（调用方兜底）
    }

    private String localGroupReply(Contact member, String userText) {
        return localGroupReply(member, userText, "");
    }

    private String localGroupReply(Contact member, String userText, String linkNote) {
        String base = localGroupReplyBase(member, userText, linkNote);
        return CatPersona.flavor(member.id, member.name, member.persona,
                ownExtra(member), base, new Random());
    }

    private String localGroupReplyBase(Contact member, String userText, String linkNote) {
        String t = userText == null ? "" : userText;
        Random rnd = new Random();
        if (CatVoice.wantsVoice(t)) return "怡宝，听见了吗，我在这里呢。";
        if (t.contains("@" + displayName(member)) || t.contains("@" + member.name))
            return pick(rnd, new String[]{"在呢在呢，喊我干嘛呀", "到！怡宝你说",
                    "听见啦听见啦，我认真听着呢"});
        if (t.contains("开黑") || t.contains("无畏契约") || t.contains("游戏"))
            return pick(rnd, new String[]{"开！我已经上线等你了", "今晚必须赢一把",
                    "带我带我，我负责卖萌加油"});
        if (t.contains("吃") || t.contains("饿") || t.contains("饭"))
            return pick(rnd, new String[]{"说到吃的我就不困了", "怡宝吃了没，别饿着",
                    "我也想吃，隔着屏幕馋一下"});
        if (t.contains("累") || t.contains("作业") || t.contains("困"))
            return pick(rnd, new String[]{"辛苦啦，先歇五分钟", "摸摸怡宝，慢慢来",
                    "作业一点一点收尾，我们陪你"});
        if (t.contains("晚安") || t.contains("睡"))
            return pick(rnd, new String[]{"晚安呀怡宝", "被子盖好，明天见",
                    "我也趴下啦，晚安"});
        if (linkNote != null && !linkNote.isEmpty()) {
            if ("FAIL".equals(linkNote))
                return "链接我打不开，怡宝截图发群里嘛";
            String title = "";
            for (String line : linkNote.split("\n"))
                if (line.startsWith("标题：")) title = line.substring(3);
            return title.isEmpty() ? "打开看啦，有点意思"
                    : "《" + title + "》我看啦，怡宝品味不错";
        }
        if (t.equals("表情包"))
            return pick(rnd, new String[]{"哈哈哈这个表情", "存了存了",
                    "好可爱，我也要发一个"});
        if (t.equals("照片"))
            return pick(rnd, new String[]{"哇，拍得好看", "这张我喜欢",
                    "怡宝拍照越来越会了"});
        if (t.equals("视频"))
            return pick(rnd, new String[]{"封面就很有意思，快讲讲里面",
                    "我看封面了，里面发生了什么呀"});
        // 无关键词命中：按这只猫的性格池接话，自定义猫/boli 不套其他猫口头禅
        return CatPersona.localChat(member.id, member.name, member.persona,
                ownExtra(member), true, rnd);
    }

    private String pick(Random rnd, String[] pool) {
        return pool[rnd.nextInt(pool.length)];
    }

    private void sendMessage() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        QuoteRef sentQuote = quoteText.isEmpty() ? null
                : new QuoteRef(quoteSenderId, quoteSenderName, quoteText,
                        quoteMsgTime, quoteMsgIndex);
        clearQuote();
        input.setText("");
        Contact c = current;
        JSONArray h = history(c.id);
        final long sentTime = System.currentTimeMillis();
        try {
            JSONObject o = new JSONObject();
            o.put("role", "user"); o.put("content", text);
            o.put("time", sentTime);
            putQuote(o, sentQuote);
            h.put(o);
        } catch (Exception ignored) {}
        saveHistory(c.id, h);
        final int sentIndex = h.length() - 1;
        bubbleMsgIndex = sentIndex; bubbleMsgTime = sentTime;
        setBubbleQuote(sentQuote);
        addBubble(true, text, false);
        addReadLabel(false, true);
        final String sentText = text;
        if (isGroup(c)) { groupReply(c, sentText, sentQuote); return; }
        if (relayEnabled(c)) { sendViaRelay(c, text); return; }
        TextView typing = addBubble(false, "正在输入…", true);

        new Thread(() -> {
            synchronized (replyLock(c.id)) {
                JSONArray ctx = contextUpTo(c.id, sentIndex, sentTime);
                String reply;
                try {
                    // 她发了链接就先抓公开标题/简介，抓不到老实说，不假装看过
                    String linkNote = LinkShare.linkNote(sentText);
                    if (hasApi()) {
                        reply = callApi(c, ctx, linkNote);
                    } else {
                        recordReplyDiag(c, "本地兜底", noApiReason(c));
                        reply = localReply(c, sentText, ctx, linkNote);
                    }
                } catch (Exception e) {
                    recordReplyDiag(c, "本地/报错兜底", classifyApiError(e));
                    // 念念提问时 API 挂了也按牌给明确答案，不拿报错打太极
                    reply = isNiannian(c)
                            && CatPersona.isTarotQuestion(sentText,
                                    recentUserContext(ctx))
                            ? tarotLocalAnswerSaving(sentText,
                                    recentUserContext(ctx))
                            : "唔，API 那边没接通（" + shortError(e) + "）。去「我 → API 设置」检查一下地址、Key 和模型，或者先关掉 Key 用本地小猫陪你聊。";
                }
                deliverPaced(c, reply, typing, null, CatVoice.wantsVoice(sentText));
            }
        }).start();
    }

    /** 每条间隔：短句约1秒，按字数微调，封顶约2秒。 */
    static long paceMs(String part) {
        int len = part == null ? 0 : part.length();
        return Math.min(2000, 850 + len * 28L);
    }

    /**
     * 逐条有节奏地发回复（怡宝：不要一次刷新出来三条）：
     * 每条先落盘再显示，条与条之间留间隔并显示「正在输入…」。
     * 在回复线程里调用（持有 replyLock，保证连发不乱序）；群聊 sender 非空。
     */
    private void deliverPaced(Contact c, String reply, TextView typing, Contact sender) {
        deliverPaced(c, reply, typing, sender, false);
    }

    private void deliverPaced(Contact c, String reply, TextView typing, Contact sender,
                              boolean forceVoice) {
        deliverPaced(c, reply, typing, sender, forceVoice, null);
    }

    private void deliverPaced(Contact c, String reply, TextView typing, Contact sender,
                              boolean forceVoice, QuoteRef quote) {
        java.util.List<String> parts = splitReply(
                reply == null ? "" : reply.replaceAll("\\[画图:[\\s\\S]*?\\]", ""));
        java.util.regex.Matcher dm = java.util.regex.Pattern
                .compile("\\[画图:([\\s\\S]*?)\\]").matcher(reply == null ? "" : reply);
        final String drawPrompt = dm.find() ? dm.group(1).trim() : null;
        if (forceVoice) {
            // 她明确要语音：摘掉声称发不了的句子，必须发一条语音条
            parts.removeIf(CatVoice::voiceRefusal);
            if (parts.isEmpty())
                parts.add("niannian".equals(sender != null ? sender.id : c.id)
                        ? "怡宝，听见了吗。我在这里，陪你聊一下。"
                        : "怡宝，听见了吗，我在这里呢。");
        }
        if (parts.isEmpty()) parts.add("嗯嗯，我在听呢。");
        // 偶尔把其中一条发成语音（一条回复至多一条语音，不刷屏）；
        // 她明确要语音时必发，不看开关和频率
        String voiceCatId = sender != null ? sender.id : c.id;
        int voiceIdx = -1;
        java.util.List<Integer> voiceCandidates = new java.util.ArrayList<>();
        for (int i = 0; i < parts.size(); i++)
            if (CatVoice.suitable(parts.get(i))) voiceCandidates.add(i);
        if (forceVoice && voiceCandidates.isEmpty()) voiceCandidates.add(0);
        if (forceVoice) voiceIdx = voiceCandidates.get(0);
        else if (!voiceCandidates.isEmpty() && CatVoice.enabled(prefs)
                && new Random().nextInt(100) < CatVoice.frequency(prefs))
            voiceIdx = voiceCandidates.get(new Random().nextInt(voiceCandidates.size()));
        // 台词先补全成完整句预合成；转文字保留完整原文，不被台词截断替换
        if (voiceIdx >= 0) {
            String line = CatVoice.voiceLine(parts.get(voiceIdx));
            if (line.isEmpty() || !prefetchVoiceOk(line, voiceCatId)) voiceIdx = -1;
        }
        final int voiceIndex = voiceIdx;
        final TextView[] typingRef = {typing};
        for (int i = 0; i < parts.size(); i++) {
            String part = parts.get(i);
            if (i > 0) {
                try { Thread.sleep(paceMs(part)); } catch (InterruptedException ignored) {}
            }
            // 逐条落盘：发一条存一条，中途切走也不丢已发的
            final boolean isVoice = i == voiceIndex;
            final QuoteRef partQuote = i == 0 ? quote : null;
            if (sender != null) appendGroupAssistant(c, sender, part, isVoice, partQuote);
            else appendAssistant(c, part, isVoice);
            final boolean last = i == parts.size() - 1;
            runOnUiThread(() -> {
                if (typingRef[0] != null && msgBox != null
                        && typingRef[0].getParent() != null)
                    msgBox.removeView((View) typingRef[0].getParent());
                typingRef[0] = null;
                if ("chat".equals(screen) && current == c && msgBox != null) {
                    if (isVoice) {
                        markLastRead();
                        markChatRead(c);
                        bubbleMsgIndex = history(c.id).length() - 1;
                        bubbleMsgTime = System.currentTimeMillis();
                        setBubbleQuote(partQuote);
                        addVoiceBubble(part, CatVoice.durationSec(part, voiceCatId), sender);
                        if (last) addReadLabel(true, false);
                    } else {
                        setBubbleQuote(partQuote);
                        renderReply(c, part, sender);
                    }
                    if (!last) typingRef[0] = addBubble(false, "正在输入…", true, sender);
                } else if (last) {
                    notifyMessage(c, isVoice ? "[语音]" : part,
                            sender == null ? null : displayName(sender));
                }
            });
            // 等 UI 把这一条和输入提示画出来，再算下一条的间隔
            try { Thread.sleep(60); } catch (InterruptedException ignored) {}
        }
        if (drawPrompt != null && !drawPrompt.isEmpty())
            runOnUiThread(() -> generateAndSendImage(c, drawPrompt, sender));
        // 对话完：小猫自己抽一张塔罗定下次主动找她的时间（牌面不剧透）
        if (sender == null) ProactiveReceiver.planAfterConversation(this, c.id);
    }

    private void appendGroupAssistant(Contact group, Contact member, String part) {
        appendGroupAssistant(group, member, part, false);
    }

    private void appendGroupAssistant(Contact group, Contact member, String part,
                                      boolean voice) {
        appendGroupAssistant(group, member, part, voice, null);
    }

    private void appendGroupAssistant(Contact group, Contact member, String part,
                                      boolean voice, QuoteRef quote) {
        JSONArray h = history(group.id);
        try {
            JSONObject o = new JSONObject();
            o.put("role", "assistant"); o.put("content", part);
            o.put("sender", member.id);
            o.put("senderName", displayName(member));
            o.put("time", System.currentTimeMillis());
            putQuote(o, quote);
            if (voice) {
                o.put("voice", true);
                o.put("voiceDur", CatVoice.durationSec(part, member.id));
            }
            h.put(o);
        } catch (Exception ignored) {}
        saveHistory(group.id, h);
    }

    private void renderReply(Contact c, String reply) { renderReply(c, reply, null); }

    private void renderReply(Contact c, String reply, Contact sender) {
        reply = TimeSense.stripMeta(reply);
        markLastRead();
        if (!"chat".equals(screen) || current != c || msgBox == null) {
            notifyMessage(c, reply, sender == null ? null : displayName(sender));
            return;
        }
        markChatRead(c); // 正看着聊天，新消息即已读，回去不留红点
        java.util.regex.Matcher dm = java.util.regex.Pattern
                .compile("\\[画图:([\\s\\S]*?)\\]").matcher(reply);
        String drawPrompt = dm.find() ? dm.group(1).trim() : null;
        JSONArray rh = history(c.id);
        int rIndex = -1; long rTime = 0;
        for (int i = rh.length() - 1; i >= 0; i--) {
            JSONObject o = rh.optJSONObject(i);
            if (o != null && "assistant".equals(o.optString("role"))) {
                rIndex = i; rTime = o.optLong("time", 0); break;
            }
        }
        java.util.List<String> parts =
                splitReply(reply.replaceAll("\\[画图:[\\s\\S]*?\\]", ""));
        renderPartsPaced(parts, 0, rIndex, rTime, sender);
        if (drawPrompt != null && !drawPrompt.isEmpty())
            generateAndSendImage(c, drawPrompt, sender);
    }

    /** 显示层逐条节奏（中继回复等整段到达时用）：一条一条冒，中间带正在输入。 */
    private void renderPartsPaced(java.util.List<String> parts, int idx,
                                  int rIndex, long rTime, Contact sender) {
        if (msgBox == null || idx >= parts.size()) {
            if (idx >= parts.size() && msgBox != null) addReadLabel(true, false);
            return;
        }
        bubbleMsgIndex = rIndex; bubbleMsgTime = rTime;
        addBubble(false, parts.get(idx), false, sender);
        if (idx == parts.size() - 1) { addReadLabel(true, false); return; }
        final TextView typing = addBubble(false, "正在输入…", true, sender);
        msgBox.postDelayed(() -> {
            if (typing.getParent() != null)
                msgBox.removeView((View) typing.getParent());
            renderPartsPaced(parts, idx + 1, rIndex, rTime, sender);
        }, paceMs(parts.get(idx + 1)));
    }

    // 回复分气泡：||| 或换行分隔，每段一个气泡（和 DSH 一样）
    private java.util.List<String> splitReply(String reply) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (reply == null) return out;
        // 显示层也清洗我字病句，旧消息重进聊天同样修好
        reply = CatPersona.cleanGrammar(CatPersona.cleanPlaceholders(
                CatPersona.normalizeMarkers(TimeSense.stripMeta(reply))));
        reply = reply.replaceAll("\\|{2,}", "\n").replaceAll("\\s\\|\\s", "\n");
        java.util.Set<String> seenParts = new java.util.HashSet<>();
        for (String part : reply.split("\\n+")) {
            String t = part.trim().replaceAll("^\\|+|\\|+$", "").trim();
            if (t.isEmpty()) continue;
            if (CatPersona.devLeakSuspect(t)) continue; // 旧开发串话重进聊天不再显示
            String key = t.replaceAll("[\\s，。！？、…~～]", "");
            if (!key.isEmpty() && !seenParts.add(key)) continue;
            java.util.regex.Matcher sm = java.util.regex.Pattern
                    .compile("^\\[表情包:([^\\]]+)\\]$").matcher(t);
            if (sm.matches() && !stickerExists(sm.group(1).trim())) continue;
            out.add(t);
        }
        if (out.size() > 6) {
            java.util.List<String> capped = new java.util.ArrayList<>(out.subList(0, 5));
            StringBuilder rest = new StringBuilder();
            for (int i = 5; i < out.size(); i++) {
                if (rest.length() > 0) rest.append("\n");
                rest.append(out.get(i));
            }
            capped.add(rest.toString());
            return capped;
        }
        return out;
    }

    private String shortError(Exception e) {
        String m = e.getMessage();
        if (m == null) m = e.getClass().getSimpleName();
        // 原始 JSON 不给怡宝看：只留 message 人话部分
        if (m.contains("{")) {
            java.util.regex.Matcher mm = java.util.regex.Pattern
                    .compile("\"message\"\\s*:\\s*\"([^\"]+)\"").matcher(m);
            if (mm.find()) m = mm.group(1);
            else m = m.replaceAll("[{}\\[\\]]", " ").replaceAll("\\s+", " ").trim();
        }
        return m.length() > 90 ? m.substring(0, 90) + "…" : m;
    }

    /** 最新一条用户消息之前，该联系人的上一条消息时间；没有则 0。 */
    private long previousMessageTime(JSONArray history) {
        if (history == null) return 0;
        for (int i = history.length() - 2; i >= 0; i--) {
            JSONObject o = history.optJSONObject(i);
            long t = o == null ? 0 : o.optLong("time", 0);
            if (t > 0) return t;
        }
        return 0;
    }

    private String localReply(Contact c, String text, JSONArray history) {
        return localReply(c, text, history, "");
    }

    private String localReply(Contact c, String text, JSONArray history, String linkNote) {
        // 她只叫称呼（宝宝？）：自然应声，不走通用接话池答非所问
        if (CatPersona.isNicknameCall(text))
            return CatPersona.localChatAvoiding(c.id, c.name, c.persona,
                    ownExtra(c), false, recentAssistantOf(history), text,
                    new Random());
        String base = localReplyBase(c, text, history, linkNote);
        String reply = CatPersona.flavor(c.id, c.name, c.persona, ownExtra(c), base,
                new Random());
        // 本地回复也过防重复守卫：和自己最近说过太像/复读怡宝就换防重复池
        java.util.List<String> recent = recentAssistantOf(history);
        if ((!isNiannian(c) && (CatPersona.tooSimilar(reply, recent)
                        || CatPersona.isRepeatOfRecent(reply, recent)))
                || CatPersona.echoesUser(reply, text)
                || CatPersona.presumptionSuspect(reply, text)
                || CatPersona.relevanceSuspect(reply, text, recentUserContext(history))
                || CatPersona.topicJumpSuspect(reply, text, recentUserContext(history)))
            reply = CatPersona.localChatAvoiding(c.id, c.name, c.persona, ownExtra(c),
                    false, recent, text, new Random());
        // 念念本地回复：日常按以前方式不逐句抽牌；提问/表态才严格抽牌
        // （只抽 1 张定答案+语气，同问答案记住不翻供）
        if (isNiannian(c) && CatPersona.isTarotQuestion(text, recentUserContext(history))) {
            String[] d = CatPersona.tarotSentenceDraws(new Random(), text,
                    recentUserContext(history), 1,
                    savedTarotAnswer(text, recentUserContext(history)));
            saveTarotAnswer(text, recentUserContext(history), d[2]);
            reply = CatPersona.tarotLocalAnswerFor(d, text, new Random());
        }
        return reply;
    }

    private String localReplyBase(Contact c, String text, JSONArray history, String linkNote) {
        try { Thread.sleep(700 + new Random().nextInt(700)); } catch (InterruptedException ignored) {}
        long now = System.currentTimeMillis();
        long previous = previousMessageTime(history);
        int dayGap = previous > 0 ? TimeSense.calendarDayDiff(previous, now) : 0;
        long minuteGap = previous > 0 ? Math.max(0, (now - previous) / 60000L) : 0;
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(now);
        int hour = cal.get(java.util.Calendar.HOUR_OF_DAY);
        int minuteOfDay = hour * 60 + cal.get(java.util.Calendar.MINUTE);
        int dow = cal.get(java.util.Calendar.DAY_OF_WEEK);
        boolean eveningClass = (dow == java.util.Calendar.THURSDAY
                || dow == java.util.Calendar.FRIDAY)
                && minuteOfDay >= 19 * 60 && minuteOfDay < 22 * 60 + 10;
        String t = text.toLowerCase(Locale.ROOT);
        if (CatVoice.wantsVoice(text))
            return "niannian".equals(c.id)
                    ? "怡宝，听见了吗。我在这里，陪你聊一下。"
                    : "怡宝，听见了吗，我在这里呢。";
        String festival = Holidays.festivalToday(now);

        // 跨天先翻篇：昨天的话题只能问后续，不能还当今天。
        String opening = "";
        if (dayGap == 1) {
            if (hour < 11) opening = "新的一天啦，昨晚睡得怎么样？\n";
            else if (hour < 14) opening = "昨天已经过去啦，今天午饭吃了没？\n";
            else if (hour < 18) opening = "隔了一天啦，今天过得怎么样？\n";
            else opening = "昨天那页翻过去啦，今天晚饭吃了没？\n";
        } else if (dayGap > 1) {
            opening = "隔了" + dayGap + "天啦，我还惦记你呢。今天过得怎么样？\n";
        } else if (minuteGap >= 4 * 60) {
            opening = hour < 11 ? "隔了几个小时啦，早饭吃了吗？\n"
                    : hour < 14 ? "隔了几个小时啦，午饭吃了吗？\n"
                    : hour < 18 ? "隔了几个小时啦，下午还忙吗？\n"
                    : "隔了几个小时啦，晚饭吃了吗？\n";
        }

        // 节日当天：隔了半天/跨天再聊先送问候；她主动提节日也立刻接住。
        if (festival != null && (t.contains(festival.replace("怡宝的", ""))
                || t.contains("生日") && Holidays.BIRTHDAY.equals(festival)))
            return opening + ("niannian".equals(c.id)
                    ? Holidays.greeting(festival, new Random())
                    : CatPersona.holidayLine(
                            CatPersona.trait(c.id, c.name, c.persona, ownExtra(c)),
                            festival, new Random()));
        if (festival != null && (dayGap >= 1 || minuteGap >= 4 * 60))
            opening += ("niannian".equals(c.id)
                    ? Holidays.catLine(festival, new Random())
                    : CatPersona.holidayLine(
                            CatPersona.trait(c.id, c.name, c.persona, ownExtra(c)),
                            festival, new Random())) + "\n";

        if (linkNote != null && !linkNote.isEmpty()) {
            if ("FAIL".equals(linkNote))
                return opening + "你发的链接我这边打不开，看不到里面是什么。"
                        + "\n截图给我看看嘛，或者讲讲里面讲了什么，我想听。";
            String title = "";
            for (String line : linkNote.split("\n"))
                if (line.startsWith("标题：")) title = line.substring(3);
            return opening + (title.isEmpty()
                    ? "链接我打开看啦，有点意思。"
                    : "我打开看啦，《" + title + "》，有点意思。")
                    + "\n你怎么刷到这个的呀，里面哪段最戳你，讲给我听听。";
        }
        if (t.equals("照片"))
            return opening + "哇，拍得真好看！我盯着看了好一会儿呢。";
        if (t.equals("视频"))
            return opening + "视频收到啦，我看封面就觉得有意思，快跟我讲讲里面发生了什么。";
        if (t.equals("表情包")) {
            String stkName = "";
            java.util.regex.Matcher sm2 = java.util.regex.Pattern
                    .compile("\\[表情包:([^\\]]+)\\]")
                    .matcher(lastUserText(history));
            if (sm2.find()) stkName = sm2.group(1);
            return opening + CatPersona.stickerReply(stkName,
                    recentAssistantOf(history), hour, new Random());
        }
        if (t.contains("无畏契约") || t.contains("valorant"))
            return opening + "无畏契约！你最近玩哪个英雄呀？我觉得你打残局的时候肯定特别冷静。";
        if (t.contains("罗小黑") || t.contains("小黑"))
            return opening + "小黑！圆圆的耳朵，黑咻一分出来就满地跑。无限要是路痴到你学校，你会带他去吃桂苑还是美食苑呀？";
        if (t.contains("一人之下") || t.contains("宝儿姐"))
            return opening + "宝儿姐一出场我就安心了。你最近看到哪一集啦，不许剧透我哦。";
        if (t.contains("f1") || t.contains("法拉利") || t.contains("赛车"))
            return opening + "红色马戏团又要开始表演了吗哈哈哈。你支持哪支车队呀，我还没听你说过呢。";
        if (t.contains("ai") || t.contains("人工智能"))
            return opening + "AI 更新快得像追番一样。你不用每个都追，顺手的工具用好就够啦。";
        if (t.contains("累") || t.contains("困") || t.contains("作业") || t.contains("ddl")) {
            if (hour >= 23 || hour < 5)
                return opening + "都这么晚了还累着呀。先放下歇一会儿，困了就睡，明天再说也来得及。";
            if (hour < 9)
                return opening + "早上就累啦？昨晚没睡好吗。先吃点早饭，别空着肚子撑。";
            if (hour < 14)
                return opening + "辛苦啦怡宝。先喝口水，歇五分钟，天不会塌的。\n歇好了我们再一点一点来，我陪你。";
            if (eveningClass)
                return opening + "上课还惦记作业呀，先听课，下课我陪你一点一点收尾。";
            if (hour >= 18)
                return opening + "晚上还忙着呀。先吃晚饭，歇一会儿再继续，我陪你。";
            return opening + "辛苦啦怡宝。先喝口水，歇五分钟，天不会塌的。\n歇好了我们再一点一点来，我陪你。";
        }
        if (t.contains("睡") || t.contains("晚安")) {
            if (hour >= 5 && hour < 11)
                return opening + "现在是早上啦，是昨晚没睡好想补觉吗？能眯一会儿就眯一会儿。";
            if (hour >= 11 && hour < 18)
                return opening + "想午睡一会儿呀？定个闹钟，别睡过头啦。";
            return opening + "晚安呀怡宝。被子盖好，明天见。";
        }
        if (t.contains("吃") || t.contains("饿") || t.contains("饭")) {
            if (hour < 11) return opening + "早饭要吃呀，桂苑还是美食苑，今天选哪个？";
            if (hour < 15) return opening + "午饭吃了没？别饿着肚子赶作业。";
            if (hour < 20) return opening + "快到晚饭时间啦，今天想吃点什么？";
            return opening + "晚饭吃饱没？晚上还要背单词，别饿着。";
        }
        if (t.contains("你好") || t.contains("在吗") || t.contains("hi")) {
            if (!opening.isEmpty()) return opening + "我在的，找我什么事呀？";
            if (hour >= 23 || hour < 5) return "在的在的。都这么晚啦，你怎么还没睡呀？";
            if (hour < 9) return "早上好呀怡宝，睡得怎么样，吃早饭没？";
            if (hour < 11) return "在的在的。上午是在上课还是自习呀？";
            if (hour < 14) return "在的在的。午饭吃了吗？";
            if (hour < 18) return "在的在的。下午忙不忙呀？";
            if (eveningClass) return "在的在的。你先上绘本课，下课再慢慢聊。";
            return "在的在的。晚饭吃了吗，今天过得怎么样？";
        }

        // 本地话术也按约八成带时间感：四个时段句配一个通用句。
        String[] timed;
        if (hour >= 23 || hour < 5) timed = new String[]{
                "嗯嗯，我在听。都这么晚啦，你困不困？",
                "哈哈哈然后呢？讲完早点休息呀。",
                "这个我记下了。深夜还醒着，是在赶作业吗？",
                "你一来找我，我眼睛都亮了。今晚还忙吗？"};
        else if (hour < 9) timed = new String[]{
                "嗯嗯，我在听呢。早上睡醒没有，吃早饭了吗？",
                "哈哈哈然后呢？今天第一件事是什么呀？",
                "这个我记在小本本上了。昨晚睡得怎么样？",
                "你一来找我聊天，我眼睛都亮了。早上还困吗？"};
        else if (hour < 11) timed = new String[]{
                "嗯嗯，我在听呢。上午是在上课还是自习呀？",
                "哈哈哈然后呢？课间再慢慢讲也行。",
                "这个我记在小本本上了。上午累不累呀？",
                "你一来找我聊天，我眼睛都亮了。早饭吃了吗？"};
        else if (hour < 14) timed = new String[]{
                "嗯嗯，我在听呢。午饭吃了吗？",
                "哈哈哈然后呢？中午歇一会儿再忙呀。",
                "这个我记在小本本上了。上午过得怎么样？",
                "你一来找我聊天，我眼睛都亮了。吃饱没有？"};
        else if (hour < 18) timed = new String[]{
                "嗯嗯，我在听呢。下午还忙吗？",
                "哈哈哈然后呢？眼睛歇一会儿再看屏幕嘛。",
                "这个我记在小本本上了。下午的课怎么样？",
                "你一来找我聊天，我眼睛都亮了。喝水没有？"};
        else if (eveningClass) timed = new String[]{
                "嗯嗯，我在听。你先上绘本课，下课再慢慢说。",
                "哈哈哈然后呢？课间看到再回我就行。",
                "这个我记下了。晚上上课累不累呀？",
                "你一来找我，我眼睛都亮了。晚饭吃了吗？"};
        else timed = new String[]{
                "嗯嗯，我在听呢。晚饭吃了吗？",
                "哈哈哈然后呢？今天过得怎么样呀？",
                "这个我记在小本本上了。今晚背单词了没？",
                "你一来找我聊天，我眼睛都亮了。作业还剩多少呀？"};
        // 一半带时段关心，一半按这只猫的性格池接话
        if (new Random().nextBoolean())
            return opening + CatPersona.localChat(c.id, c.name, c.persona,
                    ownExtra(c), false, new Random());
        return opening + timed[new Random().nextInt(timed.length)];
    }

    // ---- 每家服务商独立档案：openai / gemini / deepseek，互不打扰 ----
    private static final String[][] API_VENDORS = {
            {"openai", "OPENAI", "https://api.openai.com/v1", "gpt-4o-mini"},
            {"gemini", "GEMINI",
                    "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.5-flash"},
            {"deepseek", "DEEPSEEK", "https://api.deepseek.com/v1", "deepseek-chat"}};
    private static final java.util.Map<String, String[]> API_VENDOR_MODELS =
            new java.util.HashMap<>();
    static {
        API_VENDOR_MODELS.put("openai", new String[]{"gpt-4o-mini", "gpt-4o",
                "gpt-4.1-mini", "gpt-4.1", "o4-mini"});
        API_VENDOR_MODELS.put("gemini", new String[]{"gemini-2.5-flash",
                "gemini-2.5-flash-lite", "gemini-2.5-pro", "gemini-2.0-flash"});
        API_VENDOR_MODELS.put("deepseek", new String[]{"deepseek-chat", "deepseek-reasoner"});
    }

    private static String vendorOfBase(String base) {
        String b = base == null ? "" : base.toLowerCase();
        if (b.contains("api.deepseek.com")) return "deepseek";
        if (b.contains("generativelanguage.googleapis.com")) return "gemini";
        return "openai";
    }

    private static String[] vendorRow(String vendor) {
        for (String[] v : API_VENDORS) if (v[0].equals(vendor)) return v;
        return API_VENDORS[0];
    }

    // 旧版单档案迁移：按地址判断归属，迁入对应服务商档案，Key 不丢
    private void migrateApiVendors() {
        if (prefs.getBoolean("api_vendor_migrated_v1", false)) return;
        SharedPreferences.Editor ed = prefs.edit();
        java.util.Set<String> suffixes = new java.util.HashSet<>();
        suffixes.add("");
        for (String k : prefs.getAll().keySet()) {
            for (String f : new String[]{"base_url", "api_key", "model"}) {
                if (k.equals(f)) suffixes.add("");
                else if (k.startsWith(f + "_")) {
                    String suf = k.substring(f.length());
                    if (!suf.endsWith("_openai") && !suf.endsWith("_gemini")
                            && !suf.endsWith("_deepseek")) suffixes.add(suf);
                }
            }
        }
        for (String suf : suffixes) {
            String base = prefs.getString("base_url" + suf, "");
            String key = prefs.getString("api_key" + suf, "");
            String model = prefs.getString("model" + suf, "");
            if (base.trim().isEmpty() && key.trim().isEmpty() && model.trim().isEmpty())
                continue;
            String vendor = vendorOfBase(base);
            if (!prefs.contains("base_url" + suf + "_" + vendor))
                ed.putString("base_url" + suf + "_" + vendor, base);
            if (!prefs.contains("api_key" + suf + "_" + vendor))
                ed.putString("api_key" + suf + "_" + vendor, key);
            if (!prefs.contains("model" + suf + "_" + vendor))
                ed.putString("model" + suf + "_" + vendor, model);
            if (!prefs.contains("api_vendor" + suf))
                ed.putString("api_vendor" + suf, vendor);
        }
        ed.putBoolean("api_vendor_migrated_v1", true);
        ed.apply();
    }

    // 某个联系人（或全部默认）当前选中的服务商；联系人没单独选就跟随全部默认
    private String apiVendorFor(Contact c) {
        if (c != null) {
            String own = prefs.getString("api_vendor_" + c.id, "");
            if (!own.isEmpty()) return own;
        }
        String v = prefs.getString("api_vendor", "");
        return v.isEmpty() ? "openai" : v;
    }

    private String apiPref(Contact c, String field, String def) {
        if ("base_url".equals(field) || "api_key".equals(field) || "model".equals(field)) {
            String vendor = apiVendorFor(c);
            if (c != null && prefs.contains(field + "_" + c.id + "_" + vendor))
                return prefs.getString(field + "_" + c.id + "_" + vendor, def);
            if (prefs.contains(field + "_" + vendor))
                return prefs.getString(field + "_" + vendor, def);
            if ("base_url".equals(field)) return vendorRow(vendor)[2];
            if ("model".equals(field)) return vendorRow(vendor)[3];
            return def;
        }
        if (c != null && prefs.contains(field + "_" + c.id))
            return prefs.getString(field + "_" + c.id, def);
        return prefs.getString(field, def);
    }

    private boolean hasApi() { return hasApi(current); }

    private ChatGptAuth chatGpt() { return new ChatGptAuth(this, prefs); }

    private void saveApiFields(String suffix, String vendor, EditText base, EditText key,
                               EditText model, EditText extra, EditText memory) {
        SharedPreferences.Editor ed = prefs.edit();
        String[][] pairs = {{"base_url", ApiClient.normalizeBase(base.getText().toString())},
                {"api_key", key.getText().toString().trim()},
                {"model", ApiClient.normalizeModel(model.getText().toString())}};
        for (String[] pair : pairs) {
            String k = pair[0] + suffix + "_" + vendor;
            if (pair[1].isEmpty() && !suffix.isEmpty()) ed.remove(k);
            else ed.putString(k, pair[1]);
        }
        ed.putString("api_vendor" + suffix, vendor);
        String[][] others = {{"extra_prompt", extra.getText().toString().trim()},
                {"memory_note", memory.getText().toString().trim()}};
        for (String[] pair : others) {
            if (pair[1].isEmpty() && !suffix.isEmpty()) ed.remove(pair[0] + suffix);
            else ed.putString(pair[0] + suffix, pair[1]);
        }
        ed.apply();
    }

    // 每个联系人自由选择走哪条：chatgpt（Plus套餐）/ apikey / local；没单独选的跟随全部默认
    private String providerFor(Contact c) {
        if (c == null) return prefs.getString("provider",
                chatGpt().connected() ? "chatgpt" : "apikey");
        String own = prefs.getString("provider_" + c.id, "");
        if (!own.isEmpty()) return own;
        return prefs.getString("provider", chatGpt().connected() ? "chatgpt" : "apikey");
    }



    /** 当前实际使用模型：按实际通道取，不读无关通道的残留模型名。 */
    private String currentModelLabel(Contact c) {
        String provider = providerFor(c);
        if ("local".equals(provider)) return "本地小猫";
        if ("chatgpt".equals(provider)) {
            if (!chatGpt().connected()) return "ChatGPT 未连接";
            String m = c == null ? "" : prefs.getString("siwc_model_" + c.id, "");
            if (m == null || m.trim().isEmpty()) m = chatGpt().model();
            return m == null || m.trim().isEmpty() ? "ChatGPT Plus" : m.trim();
        }
        if (apiPref(c, "api_key", "").trim().isEmpty()) return "还没接入，点这里填";
        String m = apiPref(c, "model", "");
        return m == null || m.trim().isEmpty() ? "API Key" : m.trim();
    }

    // ---------- 一键断开 wochar 中转站 ----------
    private static boolean isWocharBase(String base) {
        return base != null && base.toLowerCase(java.util.Locale.US).contains("wochar.cn");
    }

    private static boolean isWocharOnlyModel(String model) {
        if (model == null) return false;
        String m = model.trim().toLowerCase(java.util.Locale.US);
        return m.equals("deepseek-v4.1-flash-1214") || m.equals("glm-5.3-flash")
                || m.equals("hy4-experimental") || m.equals("gpt-6.2-sol");
    }

    /**
     * 断干净 wochar：清所有联系人及全局的 wochar 地址/Key/模型、模型映射缓存、
     * 用量记录里的该渠道；相关小猫切回 ChatGPT Plus（已登录）或本地。
     * 不动聊天记录、人设、长期记忆，也不清其他官方渠道的配置。
     * 返回给怡宝看的一句结果。
     */
    private String disconnectWochar() {
        java.util.Map<String, ?> all = prefs.getAll();
        // 先判定受影响范围（清之前看有效配置）
        boolean globalAffected = "apikey".equals(providerFor(null))
                && isWocharBase(apiPref(null, "base_url", ""));
        java.util.List<Contact> affected = new java.util.ArrayList<>();
        for (Contact c : contacts) {
            if ("apikey".equals(providerFor(c))
                    && isWocharBase(apiPref(c, "base_url", ""))) affected.add(c);
        }
        // 找出所有 wochar 档案槽位：base_url<后缀> 指向 wochar，或模型是 wochar 独有模型
        java.util.Set<String> suffixes = new java.util.HashSet<>();
        for (java.util.Map.Entry<String, ?> e : all.entrySet()) {
            String k = e.getKey();
            Object v = e.getValue();
            if (!(v instanceof String)) continue;
            String val = (String) v;
            if (k.startsWith("base_url") && isWocharBase(val))
                suffixes.add(k.substring("base_url".length()));
            else if (k.startsWith("model") && isWocharOnlyModel(val))
                suffixes.add(k.substring("model".length()));
        }
        SharedPreferences.Editor ed = prefs.edit();
        for (String suf : suffixes) {
            ed.remove("base_url" + suf);
            ed.remove("api_key" + suf);
            ed.remove("model" + suf);
            // 选中服务商正是被清的槽位时，改选还有 Key 的一家，没有就回 openai 默认
            for (String[] vendor : API_VENDORS) {
                if (!suf.endsWith("_" + vendor[0])) continue;
                String scope = suf.substring(0, suf.length() - vendor[0].length() - 1);
                if (!vendor[0].equals(prefs.getString("api_vendor" + scope, ""))) continue;
                String next = "openai";
                for (String[] v2 : API_VENDORS) {
                    String ks = scope + "_" + v2[0];
                    if (suffixes.contains(ks)) continue;
                    Object kv = all.get("api_key" + ks);
                    if (kv instanceof String && !((String) kv).trim().isEmpty()) {
                        next = v2[0]; break;
                    }
                }
                ed.putString("api_vendor" + scope, next);
            }
        }
        String fallback = chatGpt().connected() ? "chatgpt" : "local";
        if (globalAffected) ed.putString("provider", fallback);
        for (Contact c : affected) ed.putString("provider_" + c.id, fallback);
        ed.remove("proactive_api_cooldown_until");
        ed.commit();
        ApiClient.clearFallbackCache("wochar.cn");
        UsageTracker.init(this);
        UsageTracker.clearChannel("relay:api.wochar.cn");
        for (String id : UsageTracker.recordedIds())
            if (id.toLowerCase(java.util.Locale.US).contains("wochar"))
                UsageTracker.clearChannel(id);
        String where = "chatgpt".equals(fallback) ? "ChatGPT Plus" : "本地小猫";
        if (suffixes.isEmpty() && affected.isEmpty() && !globalAffected)
            return "本来就没有接 wochar 中转站，不用断啦。";
        return "断干净啦：wochar 的地址、Key、模型和用量记录都清掉了，"
                + (affected.isEmpty() ? "" : affected.size() + " 只小猫已切回 " + where + "，")
                + "聊天记录、人设和记忆都没动。";
    }

    /** 是否还有 wochar 残留配置（地址/独有模型/用量渠道）。没有就不显示断开按钮。 */
    private boolean hasWocharResidue() {
        for (java.util.Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
            String k = e.getKey();
            if (!(e.getValue() instanceof String)) continue;
            String val = (String) e.getValue();
            if (k.startsWith("base_url") && isWocharBase(val)) return true;
            if (k.startsWith("model") && isWocharOnlyModel(val)) return true;
        }
        UsageTracker.init(this);
        for (String id : UsageTracker.recordedIds())
            if (id.toLowerCase(java.util.Locale.US).contains("wochar")) return true;
        return false;
    }

    private void confirmDisconnectWochar(Runnable after) {
        new android.app.AlertDialog.Builder(this)
                .setTitle("断开中转站（wochar）？")
                .setMessage("会清掉所有小猫和全局设置里 api.wochar.cn 的地址、Key、模型，"
                        + "还有用量记录里的这个渠道；相关小猫切回 ChatGPT Plus（没登录就本地小猫）。"
                        + "聊天记录、人设、长期记忆不会删，其他官方渠道也不动。")
                .setPositiveButton("断干净", (d, w) -> {
                    String r = disconnectWochar();
                    toast(r);
                    new android.app.AlertDialog.Builder(this)
                            .setTitle("已断开")
                            .setMessage(r + "\n\n提醒：那把 Key 之前发在聊天里了，"
                                    + "记得去 wochar 后台把它删掉/换掉，这样才算彻底作废。")
                            .setPositiveButton("知道啦", null).show();
                    if (after != null) after.run();
                })
                .setNegativeButton("先不", null)
                .show();
    }

    private boolean hasApi(Contact c) {
        String provider = providerFor(c);
        if ("chatgpt".equals(provider)) return chatGpt().connected();
        if ("local".equals(provider)) return false;
        if (c == null) return !apiPref(null, "api_key", "").trim().isEmpty();
        return !apiPref(c, "api_key", "").trim().isEmpty();
    }

    private String chatAny(Contact c, String persona, JSONArray history) throws Exception {
        if ("chatgpt".equals(providerFor(c))) {
            if (!chatGpt().connected())
                throw new Exception("ChatGPT 还没连接，去「我 → API 设置」登录");
            return chatGpt().chat(c == null ? chatGpt().model()
                    : prefs.getString("siwc_model_" + c.id, chatGpt().model()), persona, history);
        }
        return ApiClient.chat(
                apiPref(c, "base_url", "https://api.openai.com/v1"),
                apiPref(c, "api_key", "").trim(),
                apiPref(c, "model", "gpt-4o-mini"),
                persona, history);
    }

    // ---------- Muse 中继模式（仅念念；填了后端地址+设备令牌才启用） ----------
    private boolean relayEnabled(Contact c) {
        if (true) return false; // 中继部署搁置中，不启用
        return c != null && "niannian".equals(c.id)
                && !prefs.getString("relay_url", "").trim().isEmpty()
                && !prefs.getString("relay_token", "").trim().isEmpty();
    }

    private void sendViaRelay(Contact c, String text) {
        String base = prefs.getString("relay_url", "");
        String token = prefs.getString("relay_token", "");
        TextView typing = addBubble(false, "已送到 Muse 那边啦，她看到就会回（可能要等几分钟）…", true);
        new Thread(() -> {
            try {
                RelayClient.send(base, token, text);
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (msgBox != null && typing.getParent() != null)
                        msgBox.removeView((View) typing.getParent());
                    addBubble(false, "唔，中继没送出去（" + shortError(e)
                            + "）。检查一下「我 → API 设置」里的中继地址和令牌，或者先清掉令牌用本地小猫聊。", false);
                });
            }
        }).start();
    }

    private volatile int relayPollGen = 0;

    /** 在念念聊天页时每 20 秒拉一次新回复；离开页面自动停。 */
    private void startRelayPolling(Contact c) {
        final int gen = ++relayPollGen;
        if (!relayEnabled(c)) return;
        new Thread(() -> {
            while (gen == relayPollGen && "chat".equals(screen) && current == c) {
                try {
                    long cursor = prefs.getLong("relay_cursor", 0);
                    JSONObject r = RelayClient.fetchReplies(
                            prefs.getString("relay_url", ""),
                            prefs.getString("relay_token", ""), cursor);
                    JSONArray replies = r.optJSONArray("replies");
                    if (replies != null && replies.length() > 0) {
                        prefs.edit().putLong("relay_cursor", r.optLong("cursor", cursor)).apply();
                        runOnUiThread(() -> {
                            JSONArray h = history(c.id);
                            for (int i = 0; i < replies.length(); i++) {
                                JSONObject m = replies.optJSONObject(i);
                                if (m == null) continue;
                                String text = m.optString("text", "");
                                try {
                                    JSONObject o = new JSONObject();
                                    o.put("role", "assistant"); o.put("content", text);
                                    o.put("time", System.currentTimeMillis());
                                    h.put(o);
                                } catch (Exception ignored) {}
                                if ("chat".equals(screen) && current == c && msgBox != null) {
                                    // 清掉"已送到…"提示气泡（最后一个临时气泡）
                                    for (int j = msgBox.getChildCount() - 1; j >= 0; j--) {
                                        View row = msgBox.getChildAt(j);
                                        if (row instanceof LinearLayout
                                                && ((LinearLayout) row).getChildCount() > 0) {
                                            View b = ((LinearLayout) row).getChildAt(
                                                    ((LinearLayout) row).getChildCount() - 1);
                                            if (b instanceof TextView && ((TextView) b).getText()
                                                    .toString().startsWith("已送到 Muse")) {
                                                msgBox.removeView(row);
                                                break;
                                            }
                                        }
                                    }
                                    renderReply(c, text);
                                }
                            }
                            saveHistory(c.id, h);
                        });
                    }
                } catch (Exception ignored) { /* 网络抖动就下一轮再拉 */ }
                try { Thread.sleep(20000); } catch (InterruptedException e) { return; }
            }
        }).start();
    }

    private EditText field(String label, String value, String hint, boolean password, boolean multi) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setHint(hint);
        e.setTextSize(15);
        e.setBackground(glassTheme() ? glassDrawable(16, 200) : round(Color.WHITE, 12));
        e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setSingleLine(!multi);
        if (multi) { e.setMinLines(3); e.setGravity(Gravity.TOP); }
        if (password) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        e.setTag(label);
        return e;
    }

    private void addCollapsibleField(LinearLayout box, String label, EditText e) {
        TextView l = tv(label + "  ▸", 14, GREY, true);
        l.setPadding(0, dp(14), 0, dp(6));
        e.setVisibility(View.GONE);
        l.setOnClickListener(v -> {
            boolean show = e.getVisibility() != View.VISIBLE;
            e.setVisibility(show ? View.VISIBLE : View.GONE);
            l.setText(label + (show ? "  ▾" : "  ▸"));
        });
        box.addView(l);
        box.addView(e);
    }

    private void addField(LinearLayout box, String label, EditText e) {
        TextView l = tv(label, 14, GREY, true);
        l.setPadding(0, dp(14), 0, dp(6));
        box.addView(l);
        box.addView(e);
    }

    private Button bigButton(String text, int bg, int fg) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(fg);
        b.setTextSize(16);
        if (glassTheme()) {
            if (bg == Color.WHITE) b.setBackground(glassState(24, 200));
            else {
                GradientDrawable bgd = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[]{Color.rgb(110,147,176), Color.rgb(70,106,134)});
                bgd.setCornerRadius(dp(24));
                bgd.setStroke(Math.max(1, dp(1)), Color.argb(170, 255, 255, 255));
                b.setBackground(bgd);
            }
            b.setElevation(dp(2));
        } else b.setBackground(round(bg, 8));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        bp.topMargin = dp(14);
        b.setLayoutParams(bp);
        return b;
    }

    // ---------- 小钱包（测试版）：每月限额/虚拟余额/惊喜记录，确认付款不真扣 ----------
    private boolean walletConfirming = false;
    private long walletLimitCents() {
        return prefs.getLong("wallet_limit_cents", 10000L); // 默认每月 ¥100
    }

    private JSONArray walletRecords() {
        try { return new JSONArray(prefs.getString("wallet_records", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    private String walletMonthKey(long ts) {
        java.util.Calendar c = java.util.Calendar.getInstance(
                java.util.TimeZone.getTimeZone("Asia/Tokyo"));
        c.setTimeInMillis(ts);
        return c.get(java.util.Calendar.YEAR) + "-"
                + (c.get(java.util.Calendar.MONTH) + 1);
    }

    private long walletSpentThisMonthCents() {
        String mk = walletMonthKey(System.currentTimeMillis());
        JSONArray arr = walletRecords();
        long sum = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && mk.equals(walletMonthKey(o.optLong("ts", 0))))
                sum += o.optLong("cents", 0);
        }
        return sum;
    }

    private String fmtYuan(long cents) {
        long a = Math.abs(cents);
        return (cents < 0 ? "-¥" : "¥") + (a / 100) + "."
                + String.format(java.util.Locale.US, "%02d", a % 100);
    }

    /** 解析金额输入为分；非法返回 -1。 */
    private long parseYuanToCents(String s) {
        if (s == null) return -1;
        s = s.trim().replace("¥", "").replace("￥", "");
        if (s.isEmpty()) return -1;
        try {
            java.math.BigDecimal d = new java.math.BigDecimal(s);
            if (d.signum() <= 0 || d.compareTo(new java.math.BigDecimal("100000")) > 0)
                return -1;
            long cents = d.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP)
                    .longValueExact();
            return cents > 0 ? cents : -1; // 不足一分（如 0.001）不算合法金额
        } catch (Exception e) { return -1; }
    }

    private LinearLayout walletCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        if (glassTheme()) { card.setBackground(glassInset(18, 205, 0, 4)); card.setElevation(dp(2)); }
        else card.setBackground(round(cardColor(), 14));
        card.setPadding(dp(glassTheme() ? 26 : 16), dp(14),
                dp(glassTheme() ? 26 : 16), dp(14));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.topMargin = dp(10);
        card.setLayoutParams(cp);
        return card;
    }

    private void showWallet() {
        screen = "wallet";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar("小钱包", true, null, ""));
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(10), dp(14), dp(24));
        scroll.addView(box);
        root.addView(scroll);

        long limit = walletLimitCents();
        long spent = walletSpentThisMonthCents();
        long balance = limit - spent;

        // 余额主卡
        LinearLayout main = walletCard();
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = tv("念念的惊喜小钱包", 16, TEXT, true);
        title.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        head.addView(title);
        head.addView(tv("测试版", 13, GREY, true));
        main.addView(head);
        TextView bal = tv(fmtYuan(balance), 34, TEXT, true);
        bal.setPadding(0, dp(8), 0, 0);
        main.addView(bal);
        TextView sub = tv("本月还能用 · 每月限额 " + fmtYuan(limit)
                + " · 已用 " + fmtYuan(spent), 13, GREY, false);
        sub.setPadding(0, dp(4), 0, 0);
        main.addView(sub);
        // 已用进度条
        LinearLayout track = new LinearLayout(this);
        track.setBackground(round(LINE, 4));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        tp.topMargin = dp(12);
        track.setLayoutParams(tp);
        View fill = new View(this);
        fill.setBackground(round(GLASS_ACCENT, 4));
        float ratio = limit > 0 ? Math.min(1f, Math.max(0f, (float) spent / limit)) : 0f;
        fill.setLayoutParams(new LinearLayout.LayoutParams(0, dp(8), ratio));
        View rest = new View(this);
        rest.setLayoutParams(new LinearLayout.LayoutParams(0, dp(8), 1f - ratio));
        track.addView(fill);
        track.addView(rest);
        main.addView(track);
        box.addView(main);

        // 改限额
        Button limitBtn = bigButton("改每月限额", Color.WHITE, TEXT);
        limitBtn.setOnClickListener(v -> {
            EditText et = new EditText(this);
            et.setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            et.setText(String.format(java.util.Locale.US, "%.2f", limit / 100.0));
            et.setSelection(et.getText().length());
            et.setHint("比如 100");
            new AlertDialog.Builder(this)
                    .setTitle("每月限额（元）")
                    .setMessage("念念每个月最多能花这么多给你制造惊喜，超了就等下个月。")
                    .setView(et)
                    .setNegativeButton("取消", null)
                    .setPositiveButton("保存", (d, w) -> {
                        long cents = parseYuanToCents(et.getText().toString());
                        if (cents < 0) { toast("金额不对，再填一次"); return; }
                        prefs.edit().putLong("wallet_limit_cents", cents).apply();
                        toast("限额改好啦，每月 " + fmtYuan(cents));
                        showWallet();
                    }).show();
        });
        box.addView(limitBtn);

        // 测试惊喜：先填金额，再弹付款确认（只看金额），确认只扣虚拟余额
        Button testBtn = bigButton("来一次测试惊喜", TEXT, Color.WHITE);
        testBtn.setOnClickListener(v -> {
            long balNow = walletLimitCents() - walletSpentThisMonthCents();
            if (balNow <= 0) { toast("这个月限额用完啦，下个月再惊喜"); return; }
            EditText et = new EditText(this);
            et.setInputType(InputType.TYPE_CLASS_NUMBER
                    | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            et.setText("18.80");
            et.setSelection(et.getText().length());
            et.setHint("测试金额，比如 18.80");
            new AlertDialog.Builder(this)
                    .setTitle("测试小惊喜")
                    .setMessage("随便填个金额看看流程。真用的时候你只会看到金额，看不到买的是什么。")
                    .setView(et)
                    .setNegativeButton("取消", null)
                    .setPositiveButton("下一步", (d, w) -> {
                        long cents = parseYuanToCents(et.getText().toString());
                        if (cents < 0) { toast("金额不对，再填一次"); return; }
                        confirmWalletTest(cents);
                    }).show();
        });
        box.addView(testBtn);

        TextView how = tv("怎么付：不用绑银行卡。真用的时候念念选好惊喜、备好订单，"
                + "你只看到金额，点确认付款，钱从你自己的支付里扣；小钱包只记限额和账。"
                + "现在是测试版，确认付款只扣上面的虚拟余额，不会真扣一分钱。",
                13, GREY, false);
        how.setLineSpacing(0, 1.35f);
        how.setPadding(dp(2), dp(14), dp(2), 0);
        box.addView(how);

        // 惊喜记录
        TextView recTitle = tv("惊喜记录", 16, TEXT, true);
        recTitle.setPadding(dp(2), dp(20), 0, 0);
        box.addView(recTitle);
        JSONArray arr = walletRecords();
        if (arr.length() == 0) {
            TextView empty = tv("还没有惊喜记录，点上面来一次测试的看看。",
                    13, GREY, false);
            empty.setPadding(dp(2), dp(8), 0, 0);
            box.addView(empty);
        } else {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat(
                    "M月d日 HH:mm", java.util.Locale.CHINA);
            sdf.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Tokyo"));
            for (int i = arr.length() - 1; i >= 0; i--) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                LinearLayout card = walletCard();
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout left = new LinearLayout(this);
                left.setOrientation(LinearLayout.VERTICAL);
                left.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                left.addView(tv(o.optString("title", "小惊喜"), 15, TEXT, true));
                TextView meta = tv(sdf.format(new java.util.Date(o.optLong("ts", 0)))
                        + " · 测试 · 未真扣", 12, GREY, false);
                meta.setPadding(0, dp(3), 0, 0);
                left.addView(meta);
                row.addView(left);
                row.addView(tv("-" + fmtYuan(o.optLong("cents", 0)), 16, TEXT, true));
                card.addView(row);
                box.addView(card);
            }
            Button clearBtn = bigButton("清掉测试记录", Color.WHITE, TEXT);
            clearBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("清掉测试记录？")
                    .setMessage("虚拟余额会恢复成满额，方便重新测试。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("清掉", (d, w) -> {
                        prefs.edit().remove("wallet_records").apply();
                        toast("清好啦，余额满了");
                        showWallet();
                    }).show());
            box.addView(clearBtn);
        }
        setRoot(root);
    }

    /** 付款确认（测试）：只显示金额，确认只扣虚拟余额、记一条惊喜记录，不真扣。 */
    private void confirmWalletTest(long cents) {
        long balNow = walletLimitCents() - walletSpentThisMonthCents();
        if (cents > balNow) {
            toast("超过本月还能用的 " + fmtYuan(Math.max(0, balNow)) + " 啦");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("付款确认（测试）")
                .setMessage("念念给你准备了一个小惊喜\n\n" + fmtYuan(cents)
                        + "\n\n测试模式：不会真扣款，也不用绑银行卡。")
                .setNegativeButton("先不付", null)
                .setPositiveButton("确认付款（测试）", (d, w) -> {
                    if (walletConfirming) return; // 防快速双点重复记账
                    walletConfirming = true;
                    // 确认时再查一次余额，防重复点/限额刚被改小
                    long bal2 = walletLimitCents() - walletSpentThisMonthCents();
                    if (cents > bal2) {
                        walletConfirming = false;
                        toast("超过本月还能用的 " + fmtYuan(Math.max(0, bal2)) + " 啦");
                        return;
                    }
                    try {
                        JSONArray arr = walletRecords();
                        JSONObject o = new JSONObject();
                        String id = "wallet-test-" + System.currentTimeMillis();
                        o.put("id", id);
                        o.put("ts", System.currentTimeMillis());
                        o.put("cents", cents);
                        o.put("title", "测试小惊喜");
                        o.put("test", true);
                        arr.put(o);
                        while (arr.length() > 200) arr.remove(0);
                        prefs.edit().putString("wallet_records", arr.toString()).apply();
                        eventLog("wallet_test", id, fmtYuan(cents));
                    } catch (Exception ignored) {}
                    walletConfirming = false;
                    toast("测试完成：没有真扣款，虚拟余额已更新");
                    showWallet();
                }).show();
    }

    // ---------- 用量页：每个渠道已用/剩余/冷却 ----------
    private void showUsage() {
        screen = "usage";
        UsageTracker.init(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar("用量", true, v -> showUsage(), "↻"));
        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(10), dp(14), dp(24));
        scroll.addView(box);
        root.addView(scroll);

        TextView intro = tv("能查余额的渠道直接查（DeepSeek、中转站）；官方不给查的"
                + "（ChatGPT Plus、OpenAI、Gemini、百炼）显示本地统计和限流剩余，不编数字。"
                + "本地统计从这版开始记。", 13, GREY, false);
        intro.setLineSpacing(0, 1.35f);
        box.addView(intro);

        // 渠道清单：id -> {base, key, model, 已配置}；任一小猫单独配置也算已配置
        java.util.LinkedHashMap<String, String[]> channels = new java.util.LinkedHashMap<>();
        java.util.Map<String, java.util.LinkedHashSet<String>> channelUsers =
                new java.util.HashMap<>();
        boolean cgConnected = chatGpt().connected();
        channels.put("chatgpt", new String[]{"", "",
                cgConnected ? currentModelLabel(null) : "", cgConnected ? "1" : ""});
        for (Contact c : contacts)
            if ("chatgpt".equals(providerFor(c)) && cgConnected)
                channelUsers.computeIfAbsent("chatgpt",
                        k -> new java.util.LinkedHashSet<>()).add(displayName(c));
        for (String[] v : API_VENDORS) {
            String base = prefs.getString("base_url_" + v[0], v[2]);
            String key = prefs.getString("api_key_" + v[0], "");
            String model = prefs.getString("model_" + v[0], v[3]);
            String id = UsageTracker.channelForBase(base);
            String[] cur = channels.get(id);
            if (cur == null || (!key.trim().isEmpty() && cur[1].trim().isEmpty()))
                channels.put(id, new String[]{base, key, model,
                        key.trim().isEmpty() ? "" : "1"});
            // 每只小猫单独填的也算已配置（不能被全局空配置挡住）。
            // 注意：填了 Key 不等于在用——「在用」只按下面实际选中的通道算，
            // 不然念念两个服务商栏都填过 Key 就会同时挂在两个渠道下。
            for (Contact c : contacts) {
                String cb = prefs.getString("base_url_" + c.id + "_" + v[0], "");
                String ck = prefs.getString("api_key_" + c.id + "_" + v[0], "");
                if (ck.trim().isEmpty()) continue;
                String useBase = cb.isEmpty() ? base : cb;
                String cid = UsageTracker.channelForBase(useBase);
                String[] exist = channels.get(cid);
                if (exist == null || exist[1].trim().isEmpty())
                    channels.put(cid, new String[]{useBase, ck,
                            prefs.getString("model_" + c.id + "_" + v[0], model), "1"});
                else exist[3] = "1";
            }
        }
        // 实际在用该渠道的猫（按当前选中的通道判定，跟随默认的也算）
        for (Contact c : contacts) {
            if (!"apikey".equals(providerFor(c))) continue;
            String ck = apiPref(c, "api_key", "");
            if (ck.trim().isEmpty()) continue;
            String cid = UsageTracker.channelForBase(apiPref(c, "base_url", ""));
            String[] exist = channels.get(cid);
            if (exist == null)
                channels.put(cid, new String[]{apiPref(c, "base_url", ""), ck,
                        apiPref(c, "model", ""), "1"});
            else exist[3] = "1";
            channelUsers.computeIfAbsent(cid,
                    k -> new java.util.LinkedHashSet<>()).add(displayName(c));
        }
        String qwenKey = prefs.getString("voice_qwen_key", "");
        channels.put("bailian", new String[]{"", qwenKey, OnlineVoice.QWEN_MODEL,
                qwenKey.trim().isEmpty() ? "" : "1"});
        if (!qwenKey.trim().isEmpty())
            channelUsers.computeIfAbsent("bailian",
                    k -> new java.util.LinkedHashSet<>()).add("念念语音");
        for (String id : UsageTracker.recordedIds())
            if (!channels.containsKey(id))
                channels.put(id, new String[]{"", "", "", "1"});

        long now = System.currentTimeMillis();
        for (java.util.Map.Entry<String, String[]> e : channels.entrySet()) {
            final String id = e.getKey();
            final String base = e.getValue()[0], key = e.getValue()[1];
            String model = e.getValue()[2];
            boolean configured = !e.getValue()[3].isEmpty();
            org.json.JSONObject s = UsageTracker.snapshot(id);
            if (model == null || model.trim().isEmpty())
                model = s.optString("model", "");

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            if (glassTheme()) { card.setBackground(glassInset(18, 205, 0, 4)); card.setElevation(dp(2)); }
            else card.setBackground(round(cardColor(), 14));
            card.setPadding(dp(glassTheme() ? 26 : 16), dp(14),
                    dp(glassTheme() ? 26 : 16), dp(14));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.topMargin = dp(10);
            card.setLayoutParams(cp);

            LinearLayout head = new LinearLayout(this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            TextView title = tv(UsageTracker.labelFor(id), 16, TEXT, true);
            title.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            head.addView(title);
            long cooldownUntil = s.optLong("cooldownUntil", 0);
            String status; int statusColor;
            if (!configured) { status = "未配置"; statusColor = GREY; }
            else if (s.optBoolean("exhausted", false)) {
                status = "额度用完"; statusColor = Color.rgb(200, 60, 60);
            } else if (cooldownUntil > now) {
                long left = (cooldownUntil - now) / 1000;
                status = "冷却中 " + (left / 60) + "分" + (left % 60) + "秒";
                statusColor = Color.rgb(200, 130, 40);
            } else if (s.optLong("calls") == 0) { status = "还没用过"; statusColor = GREY; }
            else { status = "正常"; statusColor = GREEN; }
            // 主动消息的 API 冷却也算进状态（念念没用量时就是它在冷却）
            if ("正常".equals(status) || "还没用过".equals(status)) {
                long pc = prefs.getLong("proactive_api_cooldown_until", 0);
                if (pc > now && !"bailian".equals(id)) {
                    long left = (pc - now) / 1000;
                    status = "主动消息冷却 " + (left / 60) + "分";
                    statusColor = Color.rgb(200, 130, 40);
                }
            }
            head.addView(tv(status, 13, statusColor, true));
            card.addView(head);

            if (model != null && !model.trim().isEmpty()) {
                TextView m = tv("模型 " + model.trim(), 13, GREY, false);
                m.setPadding(0, dp(3), 0, 0);
                card.addView(m);
            }
            java.util.LinkedHashSet<String> users = channelUsers.get(id);
            if (users != null && !users.isEmpty()) {
                TextView u = tv("在用：" + String.join("、", users), 13, GREY, false);
                u.setPadding(0, dp(3), 0, 0);
                card.addView(u);
            }

            final TextView balance = tv("", 15, TEXT, true);
            balance.setPadding(0, dp(8), 0, 0);
            boolean queryable = configured && ("deepseek".equals(id)
                    || id.startsWith("relay:") || "openai".equals(id));
            if (!configured) balance.setText("还没填这个渠道");
            else if ("chatgpt".equals(id))
                balance.setText("剩余：官方不给查，看下面本地用量和状态");
            else if ("gemini".equals(id))
                balance.setText("剩余：官方不给查，看下面本地用量");
            else if ("bailian".equals(id))
                balance.setText("剩余：去百炼控制台看免费额度，这里记合成字数");
            else if (queryable) balance.setText("剩余：查询中…");
            else balance.setText("剩余：这个渠道查不到，看本地用量");
            card.addView(balance);
            if (queryable) {
                new Thread(() -> {
                    String r = "openai".equals(id)
                            ? UsageTracker.queryRateLimit(base, key)
                            : UsageTracker.queryBalance(id, base, key);
                    runOnUiThread(() -> {
                        if (!"usage".equals(screen)) return;
                        balance.setText(r == null
                                ? "剩余：接口查不到，看下面本地用量"
                                : "剩余：" + r);
                    });
                }).start();
            }

            long dayTok = s.optLong("dayPrompt") + s.optLong("dayCompletion");
            long allTok = s.optLong("prompt") + s.optLong("completion");
            StringBuilder stats = new StringBuilder();
            stats.append("今日 ").append(s.optLong("dayCalls")).append(" 次");
            if (dayTok > 0) stats.append(" · ").append(fmtNum(dayTok)).append(" token");
            if (s.optLong("dayChars") > 0)
                stats.append(" · ").append(fmtNum(s.optLong("dayChars"))).append(" 字");
            stats.append("\n累计 ").append(s.optLong("calls")).append(" 次");
            if (allTok > 0) stats.append(" · ").append(fmtNum(allTok)).append(" token")
                    .append("（输入 ").append(fmtNum(s.optLong("prompt")))
                    .append(" / 输出 ").append(fmtNum(s.optLong("completion"))).append("）");
            if (s.optLong("chars") > 0)
                stats.append(" · ").append(fmtNum(s.optLong("chars"))).append(" 字");
            if (s.optLong("fail") > 0)
                stats.append(" · 失败 ").append(s.optLong("fail")).append(" 次");
            TextView st = tv(stats.toString(), 13, GREY, false);
            st.setPadding(0, dp(6), 0, 0);
            st.setLineSpacing(0, 1.4f);
            card.addView(st);
            // 最近一次失败原因（以前只存不显示，她看不到为什么失败落本地）
            String lastErr = s.optString("lastError", "");
            long lastErrAt = s.optLong("lastErrorAt", 0);
            if (!lastErr.isEmpty() && lastErrAt > 0) {
                TextView et = tv("最近失败 "
                        + new java.text.SimpleDateFormat("MM-dd HH:mm",
                                java.util.Locale.US).format(new java.util.Date(lastErrAt))
                        + "：" + lastErr, 12, Color.rgb(200, 100, 60), false);
                et.setPadding(0, dp(4), 0, 0);
                et.setLineSpacing(0, 1.35f);
                card.addView(et);
            }

            org.json.JSONObject rl = s.optJSONObject("rl");
            if (rl != null && rl.length() > 0) {
                String rr = rl.optString("x-ratelimit-remaining-requests", "");
                String rt = rl.optString("x-ratelimit-remaining-tokens", "");
                if (!rr.isEmpty() || !rt.isEmpty()) {
                    TextView rlt = tv("上次回复时限流还剩"
                            + (rr.isEmpty() ? "" : " 请求 " + rr)
                            + (rt.isEmpty() ? "" : " · token " + rt), 13, GREY, false);
                    rlt.setPadding(0, dp(4), 0, 0);
                    card.addView(rlt);
                }
            }
            long lastAt = s.optLong("lastAt", 0);
            if (lastAt > 0) {
                TextView lt = tv("最近使用 " + new java.text.SimpleDateFormat(
                        "MM-dd HH:mm", java.util.Locale.US).format(new java.util.Date(lastAt)),
                        12, GREY, false);
                lt.setPadding(0, dp(4), 0, 0);
                card.addView(lt);
            }
            String lastError = s.optString("lastError", "");
            if (!lastError.isEmpty() && s.optLong("lastErrorAt", 0) >= s.optLong("lastOkAt", 0)) {
                TextView et = tv("最近错误：" + lastError, 12,
                        Color.rgb(200, 60, 60), false);
                et.setPadding(0, dp(4), 0, 0);
                card.addView(et);
            }
            box.addView(card);
        }

        TextView clear = tv("清空本地统计", 14, GREY, false);
        clear.setGravity(Gravity.CENTER);
        clear.setPadding(0, dp(22), 0, dp(6));
        clear.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                .setTitle("清空本地统计？")
                .setMessage("只清这页的本地计数，不影响各渠道真正的余额和额度。")
                .setPositiveButton("清空", (d, w) -> { UsageTracker.clearAll(); showUsage(); })
                .setNegativeButton("取消", null).show());
        box.addView(clear);
        setRoot(root);
    }

    private static String fmtNum(long v) {
        if (v >= 10000) return String.format(java.util.Locale.US, "%.1f万", v / 10000.0);
        return String.valueOf(v);
    }

    private void showSettings() { showSettingsFor(null); }

    private void showSettingsFor(Contact target) {
        settingsContact = target;
        screen = "settings";
        String suffix = target == null ? "" : "_" + target.id;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar(target == null ? "API 设置" : displayName(target) + " · API 设置",
                true, null, ""));

        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(10), dp(16), dp(24));

        final String effProvider0 = providerFor(target);
        final boolean showChatGpt = "chatgpt".equals(effProvider0);
        final boolean showApiKey = "apikey".equals(effProvider0);
        TextView intro = tv((target == null
                ? "这是全部小猫共用的默认 API。每个联系人也可以单独接一个，点下面切换，或者在聊天信息里点 API 设置。没单独设置的联系人就用这个默认的。\n\n"
                : "这是给「" + displayName(target) + "」单独接的 API，只影响和它的聊天。没填的项会用全部默认的。\n\n")
                + (showChatGpt
                        ? "现在走 ChatGPT Plus 通道，用套餐额度聊天，不用填 API Key。"
                        : showApiKey
                        ? "现在走 API Key 通道，支持 OpenAI 兼容接口（OpenAI / Gemini / DeepSeek 等）。Key 只保存在这台手机里，不要发给任何人。注意：ChatGPT Plus、Gemini Pro 这类订阅不等于 API 额度，API 要在对应平台单独开通。"
                        : "现在走本地小猫，不用联网、不用填任何 Key。"), 14, GREY, false);
        intro.setLineSpacing(dp(3), 1f);
        box.addView(intro);
        TextView diag = tv(replyDiagText(target), 13, GREY, false);
        diag.setLineSpacing(dp(3), 1f);
        diag.setPadding(dp(10), dp(10), dp(10), dp(10));
        box.addView(diag);
        // Sign in with ChatGPT（官方 OAuth，用 Plus/Pro 套餐额度）
        // 选了 ChatGPT 通道才显示登录区；API Key / 本地通道整块隐藏，不摆无关项
        LinearLayout chatGptSection = new LinearLayout(this);
        chatGptSection.setOrientation(LinearLayout.VERTICAL);
        chatGptSection.setVisibility(showChatGpt ? View.VISIBLE : View.GONE);
        box.addView(chatGptSection);
        TextView siwcTitle = tv("用 ChatGPT 登录", 17, TEXT, true);
        siwcTitle.setPadding(0, dp(18), 0, 0);
        chatGptSection.addView(siwcTitle);
        final java.util.List<String[]> chatGptModels = new java.util.ArrayList<>();
        ChatGptAuth auth = chatGpt();
        TextView siwcStatus = tv(auth.connected()
                ? "已连接：" + auth.email() + "\nChatGPT 套餐额度已启用"
                        + "\n模型：" + currentModelLabel(target)
                : "用你的 ChatGPT Plus/Pro 账号登录，就能用套餐额度聊天，不用填 API Key。授权在系统浏览器里完成，令牌只存在这台手机里。",
                14, GREY, false);
        siwcStatus.setLineSpacing(dp(3), 1f);
        siwcStatus.setPadding(0, dp(6), 0, 0);
        chatGptSection.addView(siwcStatus);
        if (!auth.connected()) {
            Button siwcBtn = bigButton("Continue with ChatGPT", Color.BLACK, Color.WHITE);
            siwcBtn.setOnClickListener(v -> {
                siwcStatus.setText("正在打开浏览器登录……授权完回到这里就好。");
                auth.signIn((ok, msg) -> runOnUiThread(() -> {
                    if (ok) {
                        prefs.edit().putString("provider", "chatgpt").apply();
                        toast("ChatGPT 连接好啦");
                        showSettingsFor(target);
                    } else {
                        siwcStatus.setText("没连上：" + msg);
                    }
                }));
            });
            chatGptSection.addView(siwcBtn);
        } else {
            Button pickModel = bigButton("选择模型", Color.WHITE, TEXT);
            pickModel.setOnClickListener(v -> {
                if (!chatGptModels.isEmpty()) {
                    String[] names = new String[chatGptModels.size()];
                    for (int i = 0; i < chatGptModels.size(); i++)
                        names[i] = chatGptModels.get(i)[1] + "（" + chatGptModels.get(i)[0] + "）";
                    new AlertDialog.Builder(this).setTitle("选择模型")
                            .setItems(names, (d, which) -> {
                                prefs.edit().putString(target == null ? "siwc_model"
                                        : "siwc_model_" + target.id, chatGptModels.get(which)[0]).apply();
                                showSettingsFor(target);
                            }).show();
                    return;
                }
                siwcStatus.setText("正在拉模型列表……");
                new Thread(() -> {
                    try {
                        java.util.List<String[]> models = auth.listModels();
                        String[] names = new String[models.size()];
                        for (int i = 0; i < models.size(); i++)
                            names[i] = models.get(i)[1] + "（" + models.get(i)[0] + "）";
                        runOnUiThread(() -> new AlertDialog.Builder(this)
                                .setTitle("选择模型")
                                .setItems(names, (d, which) -> {
                                    prefs.edit().putString(target == null ? "siwc_model"
                                            : "siwc_model_" + target.id, models.get(which)[0]).apply();
                                    showSettingsFor(target);
                                }).show());
                    } catch (Exception e) {
                        runOnUiThread(() -> siwcStatus.setText("拉不到模型：" + shortError(e)));
                    }
                }).start();
            });
            chatGptSection.addView(pickModel);
            Button siwcOut = bigButton("断开 ChatGPT", Color.WHITE, Color.rgb(250, 81, 81));
            siwcOut.setOnClickListener(v -> {
                auth.disconnect();
                toast("已断开");
                showSettingsFor(target);
            });
            chatGptSection.addView(siwcOut);
        }
        LinearLayout apiSection = new LinearLayout(this);
        apiSection.setOrientation(LinearLayout.VERTICAL);
        apiSection.setVisibility(showApiKey ? View.VISIBLE : View.GONE);
        TextView apiKeyTitle = tv("API Key 设置", 17, TEXT, true);
        apiKeyTitle.setPadding(0, dp(18), 0, 0);
        apiSection.addView(apiKeyTitle);
        if (!showChatGpt && !showApiKey) {
            TextView localNote = tv("本地小猫不用填地址和 Key，直接去聊天就好。想换通道点下面切换。",
                    14, GREY, false);
            localNote.setPadding(0, dp(16), 0, 0);
            box.addView(localNote);
        }


        // 每个联系人分开管理：单独页只显示它自己的设置，留空=跟随全部默认
        // 每家服务商再分开一份档案：点哪家显示哪家的地址/Key/模型
        final String[] selectedVendor = {apiVendorFor(target)};
        final java.util.List<String> fetchedModels = new java.util.ArrayList<>();
        final Runnable[] autoFetchModels = new Runnable[1];
        java.util.function.Function<String, String> own = f ->
                prefs.getString(f + suffix, "");
        java.util.function.Function<String, String> ownVendor = f -> {
            String v = prefs.getString(f + suffix + "_" + selectedVendor[0], null);
            if (v != null) return v;
            if (target == null) {
                if ("base_url".equals(f)) return vendorRow(selectedVendor[0])[2];
                if ("model".equals(f)) return vendorRow(selectedVendor[0])[3];
            }
            return "";
        };
        EditText base = field("base", ownVendor.apply("base_url"),
                target == null ? vendorRow(selectedVendor[0])[2] : "留空跟随全部默认", false, false);
        EditText key = field("key", ownVendor.apply("api_key"),
                target == null ? "sk-…" : "留空跟随全部默认", true, false);
        EditText model = field("model", ownVendor.apply("model"),
                target == null ? vendorRow(selectedVendor[0])[3] : "留空跟随全部默认", false, false);
        EditText extra = field("extra", own.apply("extra_prompt"),
                "比如：回复更短一点，多用颜文字", false, true);
        EditText memory = field("memory", own.apply("memory_note"),
                "比如：她生日12月29号，喜欢罗小黑，备考雅思", false, true);

        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, dp(14), 0, dp(2));
        java.util.List<Contact> chipTargets = new java.util.ArrayList<>();
        chipTargets.add(null);
        chipTargets.addAll(visibleContacts());
        for (Contact ct : chipTargets) {
            boolean selected = (ct == null && target == null)
                    || (ct != null && target != null && ct.id.equals(target.id));
            TextView chip = tv(ct == null ? "全部默认" : displayName(ct), 14,
                    selected ? Color.WHITE : TEXT, selected);
            chip.setGravity(Gravity.CENTER);
            chip.setBackground(round(selected ? TEXT : Color.WHITE, 16));
            chip.setPadding(dp(14), dp(8), dp(14), dp(8));
            LinearLayout.LayoutParams chipP = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipP.rightMargin = dp(8);
            chip.setLayoutParams(chipP);
            chip.setOnClickListener(v -> {
                saveApiFields(suffix, selectedVendor[0], base, key, model, extra, memory);
                showSettingsFor(ct);
            });
            chips.addView(chip);
        }
        chipScroll.addView(chips);
        box.addView(chipScroll);
        // 这个联系人（或全部默认）走哪条通道
        TextView providerTitle = tv((target == null ? "全部默认" : displayName(target))
                + " 走哪条通道", 15, TEXT, true);
        providerTitle.setPadding(0, dp(16), 0, dp(8));
        box.addView(providerTitle);
        LinearLayout providerRow = new LinearLayout(this);
        providerRow.setOrientation(LinearLayout.HORIZONTAL);
        String providerKey = target == null ? "provider" : "provider_" + target.id;
        String currentProvider = prefs.getString(providerKey,
                target == null ? (chatGpt().connected() ? "chatgpt" : "apikey") : "");
        String[][] providerOptions = target == null
                ? new String[][]{{"chatgpt", "ChatGPT Plus"}, {"apikey", "API Key"}, {"local", "本地小猫"}}
                : new String[][]{{"", "跟随默认"}, {"chatgpt", "ChatGPT Plus"},
                        {"apikey", "API Key"}, {"local", "本地小猫"}};
        for (String[] opt : providerOptions) {
            boolean selected = opt[0].equals(currentProvider);
            TextView chip = tv(opt[1], 13, selected ? Color.WHITE : TEXT, selected);
            chip.setGravity(Gravity.CENTER);
            chip.setBackground(round(selected ? TEXT : Color.WHITE, 16));
            chip.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            pp.rightMargin = dp(6);
            chip.setLayoutParams(pp);
            chip.setOnClickListener(v -> {
                saveApiFields(suffix, selectedVendor[0], base, key, model, extra, memory);
                if (opt[0].isEmpty()) prefs.edit().remove(providerKey).apply();
                else prefs.edit().putString(providerKey, opt[0]).apply();
                showSettingsFor(target);
            });
            providerRow.addView(chip);
        }
        box.addView(providerRow);
        box.addView(tv(showChatGpt
                        ? "每只小猫可以单独选通道。走 ChatGPT Plus 就不用填 API Key，模型在上面选（打开页面会自动拉取）。"
                        : showApiKey
                        ? "每只小猫可以单独选通道。API Key 在下面填，每只小猫也能单独填地址和模型，模型打开页面会自动拉取。"
                        : "每只小猫可以单独选通道，本地小猫不用填任何东西。",
                13, GREY, false));


        box.addView(apiSection);
        TextView vendorTitle = tv("选一家填它的 API，三家分开存、互不打扰", 13, GREY, false);
        vendorTitle.setPadding(0, dp(16), 0, dp(8));
        apiSection.addView(vendorTitle);
        LinearLayout presets = new LinearLayout(this);
        presets.setOrientation(LinearLayout.HORIZONTAL);
        java.util.List<Button> vendorButtons = new java.util.ArrayList<>();
        for (String[] p : API_VENDORS) {
            Button b = new Button(this);
            b.setText(p[1]);
            b.setTextSize(14);
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(48), 1);
            bp.rightMargin = dp(8);
            b.setLayoutParams(bp);
            b.setOnClickListener(v -> {
                if (p[0].equals(selectedVendor[0])) return;
                // 先把当前输入存回当前家档案，再加载目标家，填一半切换不丢
                saveApiFields(suffix, selectedVendor[0], base, key, model, extra, memory);
                selectedVendor[0] = p[0];
                prefs.edit().putString("api_vendor" + suffix, p[0]).apply();
                base.setText(ownVendor.apply("base_url"));
                base.setHint(target == null ? p[2] : "留空跟随全部默认");
                key.setText(ownVendor.apply("api_key"));
                model.setText(ownVendor.apply("model"));
                model.setHint(target == null ? p[3] : "留空跟随全部默认");
                for (int i = 0; i < vendorButtons.size(); i++) {
                    boolean sel = API_VENDORS[i][0].equals(selectedVendor[0]);
                    vendorButtons.get(i).setTextColor(sel ? Color.WHITE : TEXT);
                    vendorButtons.get(i).setBackground(round(sel ? TEXT : Color.WHITE, 16));
                }
                fetchedModels.clear();
                if (autoFetchModels[0] != null) autoFetchModels[0].run();
            });
            vendorButtons.add(b);
            presets.addView(b);
        }
        for (int i = 0; i < vendorButtons.size(); i++) {
            boolean sel = API_VENDORS[i][0].equals(selectedVendor[0]);
            vendorButtons.get(i).setTextColor(sel ? Color.WHITE : TEXT);
            vendorButtons.get(i).setBackground(round(sel ? TEXT : Color.WHITE, 16));
        }
        apiSection.addView(presets);

        addField(apiSection, "接口地址 Base URL", base);
        addField(apiSection, "API Key", key);
        CheckBox show = new CheckBox(this);
        show.setText("显示 Key");
        show.setTextSize(14);
        show.setOnCheckedChangeListener((v, checked) -> key.setInputType(
                InputType.TYPE_CLASS_TEXT | (checked
                        ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                        : InputType.TYPE_TEXT_VARIATION_PASSWORD)));
        apiSection.addView(show);
        addField(apiSection, "模型 Model", model);
        Button pickVendorModel = bigButton("选模型 ▾", Color.WHITE, TEXT);
        TextView modelFetchStatus = tv("", 13, GREY, false);
        modelFetchStatus.setPadding(0, dp(6), 0, 0);
        pickVendorModel.setOnClickListener(v -> {
            if (!fetchedModels.isEmpty()) {
                new android.app.AlertDialog.Builder(this)
                        .setTitle("选模型（已自动拉取）")
                        .setItems(fetchedModels.toArray(new String[0]),
                                (dd, w) -> model.setText(fetchedModels.get(w)))
                        .show();
                return;
            }
            String[] builtins = API_VENDOR_MODELS.get(selectedVendor[0]);
            String b0 = base.getText().toString().trim();
            String effBase = b0.isEmpty() ? vendorRow(selectedVendor[0])[2] : b0;
            String effKey = key.getText().toString().trim();
            if (effKey.isEmpty() && selectedVendor[0].equals(apiVendorFor(target)))
                effKey = apiPref(target, "api_key", "").trim();
            // 自定义中转站地址（如 wochar）内置模型名根本不存在，直接拉接口列表；
            // 官方地址也先拉，拉到的排前面，内置的补在后面去重。
            if (effKey.isEmpty()) {
                new android.app.AlertDialog.Builder(this)
                        .setTitle(vendorRow(selectedVendor[0])[1] + " 模型")
                        .setItems(builtins, (d, which) -> model.setText(builtins[which]))
                        .show();
                return;
            }
            toast("正在拉模型列表…");
            String fk = effKey;
            new Thread(() -> {
                java.util.List<String> merged = new java.util.ArrayList<>();
                String err = null;
                try {
                    merged.addAll(ApiClient.listModels(effBase, fk));
                } catch (Exception e) {
                    err = shortError(e);
                }
                boolean custom = !ApiClient.normalizeBase(effBase)
                        .equals(ApiClient.normalizeBase(vendorRow(selectedVendor[0])[2]));
                if (!custom) {
                    for (String bi : builtins) if (!merged.contains(bi)) merged.add(bi);
                }
                String ferr = err;
                runOnUiThread(() -> {
                    if (merged.isEmpty()) {
                        new android.app.AlertDialog.Builder(this)
                                .setTitle("没拉到模型")
                                .setMessage("没拉到：" + (ferr == null ? "列表是空的" : ferr)
                                        + "。检查一下地址和 Key，或者手动填模型名。")
                                .setPositiveButton("知道啦", null).show();
                        return;
                    }
                    new android.app.AlertDialog.Builder(this)
                            .setTitle(custom ? "这个接口的模型" : "选模型")
                            .setItems(merged.toArray(new String[0]),
                                    (dd, w) -> model.setText(merged.get(w)))
                            .show();
                });
            }).start();
        });
        apiSection.addView(pickVendorModel);
        apiSection.addView(modelFetchStatus);
        // 模型默认直接拉取：打开设置 / 切通道（重建页面）/ 切服务商 / 改完地址或 Key 自动拉 /models，
        // 填好下拉；没选模型或所选模型这个接口没有时，自动选一个默认并保存，不用手动点。
        autoFetchModels[0] = () -> {
            if (!showApiKey) return;
            String b0 = base.getText().toString().trim();
            String effBase = b0.isEmpty() ? vendorRow(selectedVendor[0])[2] : b0;
            String effKey = key.getText().toString().trim();
            if (effKey.isEmpty() && selectedVendor[0].equals(apiVendorFor(target)))
                effKey = apiPref(target, "api_key", "").trim();
            if (effKey.isEmpty()) {
                modelFetchStatus.setText("填好 Key 后会自动拉模型列表。");
                return;
            }
            String vendor = selectedVendor[0];
            modelFetchStatus.setText("正在自动拉模型列表……");
            String fk = effKey;
            new Thread(() -> {
                java.util.List<String> merged = new java.util.ArrayList<>();
                String err = null;
                try {
                    merged.addAll(ApiClient.listModels(effBase, fk));
                } catch (Exception e) {
                    err = shortError(e);
                }
                boolean custom = !ApiClient.normalizeBase(effBase)
                        .equals(ApiClient.normalizeBase(vendorRow(vendor)[2]));
                if (!custom) {
                    for (String bi : API_VENDOR_MODELS.get(vendor))
                        if (!merged.contains(bi)) merged.add(bi);
                }
                String ferr = err;
                runOnUiThread(() -> {
                    if (!"settings".equals(screen) || settingsContact != target) return;
                    if (!vendor.equals(selectedVendor[0])) return;
                    if (merged.isEmpty()) {
                        modelFetchStatus.setText("模型没拉到：" + (ferr == null ? "列表是空的" : ferr)
                                + "，可以点「选模型」重试或手动填。");
                        return;
                    }
                    fetchedModels.clear();
                    fetchedModels.addAll(merged);
                    pickVendorModel.setText("选模型 ▾（已拉到 " + merged.size() + " 个）");
                    String cur = ApiClient.normalizeModel(model.getText().toString());
                    boolean ownEmptyFollow = target != null && cur.isEmpty();
                    if (!ownEmptyFollow && (cur.isEmpty() || (custom && !merged.contains(cur)))) {
                        String pick = merged.get(0);
                        String fam = "deepseek".equals(vendor) ? "deepseek"
                                : "gemini".equals(vendor) ? "gemini" : "gpt";
                        for (String m : merged) if (m.toLowerCase().startsWith(fam)) { pick = m; break; }
                        model.setText(pick);
                        saveApiFields(suffix, selectedVendor[0], base, key, model, extra, memory);
                        modelFetchStatus.setText("已自动拉到 " + merged.size() + " 个模型，默认选了「"
                                + pick + "」，点「选模型」可换。");
                    } else {
                        modelFetchStatus.setText("已自动拉到 " + merged.size() + " 个模型，点「选模型」可换。");
                    }
                });
            }).start();
        };
        // 改完地址/Key 失焦就自动拉，不用再点按钮
        View.OnFocusChangeListener refetchOnBlur = (v, hasFocus) -> {
            if (!hasFocus) { fetchedModels.clear(); autoFetchModels[0].run(); }
        };
        base.setOnFocusChangeListener(refetchOnBlur);
        key.setOnFocusChangeListener(refetchOnBlur);
        if (target == null) {
            addCollapsibleField(box, "补充人设（可选）", extra);
            addCollapsibleField(box, "长期记忆（可选，每只小猫独立）", memory);
        } else {
            TextView moved = tv("补充人设和长期记忆搬到「聊天信息 → 查找聊天记录」里啦，在那边改。", 13, GREY, false);
            moved.setPadding(0, dp(14), 0, dp(2));
            box.addView(moved);
        }

        TextView status = tv("", 14, GREY, false);
        status.setPadding(0, dp(14), 0, 0);

        Button save = bigButton("保存", GREEN, Color.WHITE);
        save.setOnClickListener(v -> {
            saveApiFields(suffix, selectedVendor[0], base, key, model, extra, memory);
            String effP = currentProvider.isEmpty() ? providerFor(target) : currentProvider;
            status.setText("chatgpt".equals(effP)
                    ? (chatGpt().connected()
                            ? "已保存。走 ChatGPT 登录通道，不用填 API Key，去说句话试试吧。"
                            : "已保存。还差登录 ChatGPT，点上面 Continue with ChatGPT。")
                    : "local".equals(effP)
                    ? "已保存。走本地小猫陪你聊。"
                    : key.getText().toString().trim().isEmpty()
                    ? "已保存。没填 Key，先用本地小猫陪你聊。"
                    : "已保存，去和" + (target == null ? "小猫" : displayName(target)) + "说句话试试吧。");
            toast("保存好啦");
        });
        box.addView(save);

        Button test = bigButton("测试连接", Color.WHITE, TEXT);
        test.setOnClickListener(v -> {
            String b = base.getText().toString().trim();
            String k = key.getText().toString().trim();
            String effProvider = currentProvider.isEmpty() ? providerFor(target) : currentProvider;
            if ("local".equals(effProvider)) {
                status.setText("现在走本地小猫，不用联网测试，直接聊天就好。");
                toast("本地小猫不用测试哦");
                return;
            }
            if ("chatgpt".equals(effProvider) && !chatGpt().connected()) {
                status.setText("还没登录 ChatGPT，先点上面的 Continue with ChatGPT 登录再测试。");
                toast("先登录 ChatGPT 再测试哦");
                return;
            }
            if ("apikey".equals(effProvider) && k.isEmpty()
                    && !(selectedVendor[0].equals(apiVendorFor(target))
                    && !apiPref(target, "api_key", "").trim().isEmpty())) {
                status.setText("先填 Key 再测试哦。"); toast("先填 Key 再测试哦"); return;
            }
            status.setText("chatgpt".equals(effProvider)
                    ? "正在用 ChatGPT 登录通道敲门……" : "正在敲门……");
            test.setText("正在测试…");
            test.setEnabled(false);
            new Thread(() -> {
                String result;
                try {
                    if ("chatgpt".equals(effProvider)) {
                        JSONArray hist = new JSONArray();
                        hist.put(new JSONObject().put("role", "user")
                                .put("content", "只回复两个字：通啦"));
                        String reply = chatGpt().chat(target == null ? chatGpt().model()
                                : prefs.getString("siwc_model_" + target.id, chatGpt().model()),
                                "你正在做连接测试，只回复：通啦", hist);
                        result = "通啦！ChatGPT 登录通道能用，小猫回了「" + reply + "」，不用填 API Key。";
                    } else {
                        // 用当前所选模型真发一句最小聊天，模型能聊才算通
                        String effBase = b.isEmpty() ? vendorRow(selectedVendor[0])[2] : b;
                        String effKey = k;
                        if (effKey.isEmpty() && selectedVendor[0].equals(apiVendorFor(target)))
                            effKey = apiPref(target, "api_key", "").trim();
                        String effModel = ApiClient.normalizeModel(model.getText().toString());
                        if (effModel.isEmpty()) effModel = vendorRow(selectedVendor[0])[3];
                        String reply = ApiClient.testConnection(effBase, effKey, effModel);
                        String used = ApiClient.lastUsedModel;
                        if (used == null || used.isEmpty()) used = effModel;
                        String fu = used;
                        runOnUiThread(() -> model.setText(fu));
                        result = used.equals(effModel)
                                ? "通啦！模型「" + used + "」能聊天，小猫回了「"
                                        + reply + "」，记得点保存。"
                                : "通啦！「" + effModel + "」这个接口没有，已自动换成「"
                                        + used + "」能聊天，小猫回了「" + reply
                                        + "」，模型名已帮你改好，记得点保存。";
                    }
                } catch (Exception e) {
                    String em = shortError(e);
                    boolean quota = em.contains("额度") || em.contains("usage_limit")
                            || em.contains("429") || em.contains("rate_limit");
                    boolean authErr = em.contains("401") || em.contains("403");
                    result = em.contains("HTTP 404")
                            ? "没连上：" + em + "。"
                            : quota && "chatgpt".equals(effProvider)
                            ? "没连上：ChatGPT 套餐额度可能用完了或被限流，等额度重置，或换 API Key 通道。（" + em + "）"
                            : quota
                            ? "没连上：这个接口额度可能用完了或被限流（HTTP 429），等一会、检查余额，或者点「选模型」换一个模型试试。（" + em + "）"
                            : authErr && "chatgpt".equals(effProvider)
                            ? "没连上：登录可能过期了，断开 ChatGPT 重新登录一次试试。（" + em + "）"
                            : authErr
                            ? "没连上：Key 不对或没权限，检查一下 API Key。（" + em + "）"
                            : "没连上：" + em;
                }
                String r = result;
                runOnUiThread(() -> {
                    status.setText(r);
                    test.setText("测试连接");
                    test.setEnabled(true);
                    toast(r);
                    new android.app.AlertDialog.Builder(this)
                            .setTitle(r.startsWith("通啦") ? "连接成功" : "连接没成功")
                            .setMessage(r)
                            .setPositiveButton("知道啦", null)
                            .show();
                });
            }).start();
        });
        if (!"local".equals(effProvider0)) box.addView(test);

        Button clearKey = bigButton("清除这一家的 Key", Color.WHITE, Color.rgb(250, 81, 81));
        clearKey.setOnClickListener(v -> {
            key.setText("");
            prefs.edit().remove("api_key" + suffix + "_" + selectedVendor[0]).apply();
            status.setText(vendorRow(selectedVendor[0])[1] + " 的 Key 清掉啦，其他家的还在。");
        });
        apiSection.addView(clearKey);

        if (hasWocharResidue()) {
            Button disconnectRelay = bigButton("断开连接（wochar）", Color.WHITE,
                    Color.rgb(250, 81, 81));
            disconnectRelay.setOnClickListener(v ->
                    confirmDisconnectWochar(() -> showSettingsFor(target)));
            box.addView(disconnectRelay);
        } else {
            TextView relayClean = tv("断开连接：已断开，没有 wochar 残留配置。", 13, GREY, false);
            relayClean.setPadding(0, dp(10), 0, 0);
            box.addView(relayClean);
        }

        // Muse 中继入口暂时隐藏（部署搁置中，代码保留不启用）
        if (false && target == null) {
            TextView relayTitle = tv("Muse 中继（念念专用）", 17, TEXT, true);
            relayTitle.setPadding(0, dp(24), 0, 0);
            box.addView(relayTitle);
            TextView relayIntro = tv("填好后端地址和设备令牌后，你在念念里发的消息会进队列，Muse 本人定时取走回复（可能等几分钟，不是秒回）。令牌只存在这台手机里，不要发给任何人。两个都清空就回到本地/API 模式。", 14, GREY, false);
            relayIntro.setLineSpacing(dp(3), 1f);
            relayIntro.setPadding(0, dp(6), 0, 0);
            box.addView(relayIntro);
            EditText relayUrl = field("relay_url", prefs.getString("relay_url", ""),
                    "https://…（中继后端地址）", false, false);
            EditText relayToken = field("relay_token", prefs.getString("relay_token", ""),
                    "设备令牌", true, false);
            addField(box, "中继后端地址", relayUrl);
            addField(box, "设备令牌", relayToken);
            Button relaySave = bigButton("保存中继设置", GREEN, Color.WHITE);
            relaySave.setOnClickListener(v -> {
                prefs.edit()
                        .putString("relay_url", relayUrl.getText().toString().trim())
                        .putString("relay_token", relayToken.getText().toString().trim())
                        .apply();
                status.setText(relayUrl.getText().toString().trim().isEmpty()
                        ? "中继已清空，念念回到本地/API 模式。"
                        : "中继保存好啦，去念念里发句话试试（回复可能要等几分钟）。");
                toast("保存好啦");
            });
            box.addView(relaySave);
            Button relayTest = bigButton("测试中继连接", Color.WHITE, TEXT);
            relayTest.setOnClickListener(v -> {
                String u = relayUrl.getText().toString().trim();
                String t = relayToken.getText().toString().trim();
                if (u.isEmpty() || t.isEmpty()) { status.setText("先填地址和令牌再测试哦。"); return; }
                status.setText("正在敲中继的门……");
                new Thread(() -> {
                    boolean ok = RelayClient.ping(u, t);
                    runOnUiThread(() -> status.setText(ok
                            ? "中继通啦！记得点保存。"
                            : "没连上，检查一下地址和令牌。"));
                }).start();
            });
            box.addView(relayTest);
        }


        scroll.addView(box);
        root.addView(scroll);
        setRoot(root);
        // 打开页面就自动拉模型：API Key 通道拉 /models，ChatGPT 通道拉账号模型
        if (showApiKey) autoFetchModels[0].run();
        if (showChatGpt && auth.connected()) {
            new Thread(() -> {
                try {
                    java.util.List<String[]> models = auth.listModels();
                    runOnUiThread(() -> {
                        if (!"settings".equals(screen) || settingsContact != target) return;
                        chatGptModels.clear();
                        chatGptModels.addAll(models);
                        if (models.isEmpty()) return;
                        String modelKey = target == null ? "siwc_model" : "siwc_model_" + target.id;
                        String cur = prefs.getString(modelKey, "");
                        boolean valid = false;
                        for (String[] m : models) if (m[0].equals(cur)) { valid = true; break; }
                        if (!valid) {
                            cur = models.get(0)[0];
                            prefs.edit().putString(modelKey, cur).apply();
                        }
                        siwcStatus.setText("已连接：" + auth.email()
                                + "\nChatGPT 套餐额度已启用\n模型：" + cur
                                + "（已自动拉到 " + models.size() + " 个，点「选择模型」可换）");
                    });
                } catch (Exception ignored) { /* 拉不到不打扰，点选择模型时会再试 */ }
            }).start();
        }
    }


    // ---------- 实验室：预留功能（UI 先行，接入逻辑后续扩展） ----------
    private LinearLayout labCard(String title, String desc) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(glassTheme() ? glassDrawable(20, 185) : round(Color.WHITE, 12));
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.topMargin = dp(12);
        card.setLayoutParams(cp);
        card.addView(tv(title, 16, TEXT, true));
        TextView d = tv(desc, 13, GREY, false);
        d.setPadding(0, dp(5), 0, 0);
        d.setLineSpacing(dp(2), 1f);
        card.addView(d);
        return card;
    }

    private void addToggle(LinearLayout card, String label, String prefKey) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, 0);
        TextView t = tv(label, 14, TEXT, false);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(t);
        Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(prefKey, false));
        sw.setOnCheckedChangeListener((v, checked) -> {
            prefs.edit().putBoolean(prefKey, checked).apply();
            if ("lab_proactive".equals(prefKey)) {
                if (checked) ProactiveReceiver.ensureScheduled(this);
                else ProactiveReceiver.cancel(this);
            }
        });
        row.addView(sw);
        card.addView(row);
    }

    private void showLab() {
        screen = "lab";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar("实验室", true, null, ""));
        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(4), dp(14), dp(24));
        TextView intro = tv("待办同步、语音、塔罗计划和后台权限都在这里，改完直接生效。", 13, GREY, false);
        box.addView(intro);
        box.addView(labCard("分享收件箱 · 事件日志",
                "从别的 App 分享到念念的内容只进这一个收件箱（已收 " + shareInboxCount()
                        + " 条，重复分享不重复进），再分流给念念聊或存成待办。"
                        + "分享/待办/朋友圈删除/游戏通关都记一条事件（已记 " + eventLogCount()
                        + " 条，重复事件不重复生效），出问题能查。"));

        boolean wocharLeft = hasWocharResidue();
        LinearLayout relayCard = labCard("断开连接",
                wocharLeft
                        ? "检测到还有 wochar 残留配置，一键清掉地址、Key、模型和用量记录，"
                                + "相关小猫切回 ChatGPT Plus 或本地。聊天记录、人设、记忆不删。"
                        : "已断开，没有 wochar 残留配置（地址、Key、模型、用量记录都查过）。");
        if (wocharLeft) {
            Button disconnectRelayLab = bigButton("断开连接（wochar）", Color.WHITE,
                    Color.rgb(250, 81, 81));
            disconnectRelayLab.setOnClickListener(v ->
                    confirmDisconnectWochar(() -> showLab()));
            relayCard.addView(disconnectRelayLab);
        }
        box.addView(relayCard);

        LinearLayout dsh = labCard("塔罗与主动消息",
                "塔罗机制、边聊边记和小猫主动消息都在这里开关，改完直接生效。");
        if (!prefs.contains("lab_dsh_tarot")) prefs.edit().putBoolean("lab_dsh_tarot", true).apply();
        addToggle(dsh, "塔罗机制（回复前真抽牌定语气，不提牌名）", "lab_dsh_tarot");
        if (!prefs.contains("lab_auto_memory")) prefs.edit().putBoolean("lab_auto_memory", true).apply();
        addToggle(dsh, "边聊边记（自动提炼新事实进长期记忆）", "lab_auto_memory");
        if (!prefs.contains("lab_proactive"))
            prefs.edit().putBoolean("lab_proactive", true).apply();
        addToggle(dsh, "小猫主动消息（间隔严格按塔罗抽牌，约40分钟到4.5小时，稀疏自然不扎堆；塔罗计划到点没打开 App 也会发消息并弹通知）", "lab_proactive");
        TextView tarotPlan = tv("塔罗计划：" + ProactiveReceiver.tarotPlanSummary(prefs)
                + "。每次聊完她自己抽牌定下次时间和内容方向，结合你们刚聊的和她的作息作业喜好，到点直接发，没打开 App 也弹通知提示。", 13, GREY, false);
        tarotPlan.setPadding(0, dp(8), 0, 0);
        dsh.addView(tarotPlan);
        // 后台权限引导：没打开 App 也能到点发+通知，需要这几项都开
        boolean notifOk = android.os.Build.VERSION.SDK_INT < 33
                || checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                        == android.content.pm.PackageManager.PERMISSION_GRANTED;
        android.app.AlarmManager amgr = (android.app.AlarmManager)
                getSystemService(ALARM_SERVICE);
        boolean exactOk = android.os.Build.VERSION.SDK_INT < 31
                || (amgr != null && amgr.canScheduleExactAlarms());
        android.os.PowerManager pmgr = (android.os.PowerManager)
                getSystemService(POWER_SERVICE);
        boolean batteryOk = pmgr != null
                && pmgr.isIgnoringBatteryOptimizations(getPackageName());
        TextView bgGuide = tv("后台提醒权限（没打开 App 也能收到小猫消息）：\n"
                + "通知权限：" + (notifOk ? "已开 ✓" : "没开 ✗") + "\n"
                + "精确闹钟：" + (exactOk ? "已开 ✓" : "没开 ✗") + "\n"
                + "电池无限制：" + (batteryOk ? "已开 ✓" : "没开 ✗")
                + "\n另外请在系统设置里把念念的自启动打开、省电策略改无限制，"
                + "不要从最近任务里划掉念念。", 13, GREY, false);
        bgGuide.setPadding(0, dp(10), 0, 0);
        bgGuide.setLineSpacing(dp(3), 1f);
        dsh.addView(bgGuide);
        if (!notifOk) {
            Button b = bigButton("打开通知权限", GREEN, Color.WHITE);
            b.setOnClickListener(v -> {
                if (android.os.Build.VERSION.SDK_INT >= 33)
                    requestPermissions(new String[]{
                            android.Manifest.permission.POST_NOTIFICATIONS}, 2001);
            });
            dsh.addView(b);
        }
        if (!exactOk) {
            Button b = bigButton("打开精确闹钟权限", GREEN, Color.WHITE);
            b.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + getPackageName())));
                } catch (Exception e) { toast("在系统设置里搜「闹钟和提醒」打开念念"); }
            });
            dsh.addView(b);
        }
        if (!batteryOk) {
            Button b = bigButton("电池改无限制", GREEN, Color.WHITE);
            b.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:" + getPackageName())));
                } catch (Exception e) {
                    try {
                        startActivity(new Intent(
                                Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                    } catch (Exception ignored) {}
                }
            });
            dsh.addView(b);
        }
        Button autostartBtn = bigButton("去开自启动（系统设置）", Color.WHITE, TEXT);
        autostartBtn.setOnClickListener(v -> {
            // 小米自启动页，失败回落应用详情
            try {
                Intent i = new Intent();
                i.setComponent(new android.content.ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity"));
                startActivity(i);
            } catch (Exception e) {
                try {
                    startActivity(new Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName())));
                    toast("在权限/省电里打开自启动，省电策略改无限制");
                } catch (Exception ignored) {}
            }
        });
        dsh.addView(autostartBtn);
        box.addView(dsh);

        LinearLayout voice = labCard("小猫语音消息",
                "小猫回复和主动报备偶尔会发语音气泡，点一下就能听，气泡下方点「转文字」看文字。"
                + "念念只用 Qwen B 版音色，其他小猫用在线音色，不用手机系统语音。");
        if (!prefs.contains(CatVoice.PREF_ENABLED))
            prefs.edit().putBoolean(CatVoice.PREF_ENABLED, true).apply();
        addToggle(voice, "小猫发语音消息", CatVoice.PREF_ENABLED);
        Button freqBtn = bigButton("语音频率：" + CatVoice.frequencyLabel(
                CatVoice.frequency(prefs)) + "（点我换）", Color.WHITE, TEXT);
        freqBtn.setOnClickListener(v -> {
            int cur = CatVoice.frequency(prefs);
            int next = cur == 15 ? 30 : cur == 30 ? 50 : 15;
            prefs.edit().putInt(CatVoice.PREF_FREQ, next).apply();
            showLab();
        });
        voice.addView(freqBtn);
        Contact niannianCat = contactById("niannian");
        Button pickNiannian = bigButton("给念念选音色", GREEN, Color.WHITE);
        pickNiannian.setOnClickListener(v -> showVoiceSettings(niannianCat, "lab"));
        voice.addView(pickNiannian);
        Button pickDefault = bigButton("默认音色（其他小猫）", Color.WHITE, TEXT);
        pickDefault.setOnClickListener(v -> showVoiceSettings(null, "lab"));
        voice.addView(pickDefault);
        box.addView(voice);

        LinearLayout vision = labCard("图片识别", "发照片给小猫，它能看懂图片内容再回复。");
        box.addView(vision);

        String lastSummary = prefs.getString("last_memory_summary_date", "");
        String lastResult = prefs.getString("last_memory_summary_result", "");
        LinearLayout memCard = labCard("长期记忆精简",
                "每周日自动把所有小猫的长期记忆总结一遍：删重复和繁杂的，保留重要事实。"
                + "精简前原文会备份在本机，太短的记忆不动。\n上次精简："
                + (lastSummary.isEmpty() ? "还没精简过" : lastSummary
                        + (lastResult.isEmpty() ? "" : "（" + lastResult + "）")));
        Button memBtn = bigButton(memorySummaryRunning ? "正在精简……" : "立即精简长期记忆",
                GREEN, Color.WHITE);
        memBtn.setEnabled(!memorySummaryRunning);
        memBtn.setOnClickListener(v -> {
            toast("开始精简啦，后台慢慢整理，不耽误聊天");
            runMemorySummary(true);
            showLab();
        });
        memCard.addView(memBtn);
        box.addView(memCard);

        // 待办同步：配对码换令牌或手填令牌才联网，没配对时待办和以前一样只存本地。黑白灰，不用彩色。
        LinearLayout syncCard = labCard("待办同步",
                "把待办小猫的任务、日记、背单词和空间同步：进待办页自动拉取合并，"
                + "改完几秒后自动推送，离线失败下次进入会补。最简单的方法：填 Muse "
                + "给你的配对码点「配对」，令牌会自动填好并开始同步；也可以在下面手填令牌。"
                + "令牌只存在这台手机里，导出数据时不会带上。没配对时完全不联网。");
        EditText syncBase = field("sync_base",
                prefs.getString("sync_base", SyncClient.DEFAULT_BASE),
                SyncClient.DEFAULT_BASE, false, false);
        EditText pairCode = field("pair_code", "",
                "填 Muse 告诉你的配对码", false, false);
        Button pairBtn = bigButton("配对", Color.rgb(23, 23, 23), Color.WHITE);
        EditText syncToken = field("sync_token", prefs.getString("sync_token", ""),
                "同步令牌（配对后自动填好，也可手填）", true, false);
        addField(syncCard, "中转地址", syncBase);
        addField(syncCard, "配对码", pairCode);
        syncCard.addView(pairBtn);
        addField(syncCard, "同步令牌", syncToken);
        CheckBox syncShow = new CheckBox(this);
        syncShow.setText("显示令牌");
        syncShow.setTextSize(14);
        syncShow.setTextColor(TEXT);
        syncShow.setOnCheckedChangeListener((v, checked) -> syncToken.setInputType(
                InputType.TYPE_CLASS_TEXT | (checked
                        ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                        : InputType.TYPE_TEXT_VARIATION_PASSWORD)));
        syncCard.addView(syncShow);
        TextView syncStatus = tv(SyncClient.statusText(prefs), 13, GREY, false);
        syncStatus.setPadding(0, dp(10), 0, 0);
        syncStatus.setLineSpacing(dp(2), 1f);
        LinearLayout syncToggleRow = new LinearLayout(this);
        syncToggleRow.setOrientation(LinearLayout.HORIZONTAL);
        syncToggleRow.setGravity(Gravity.CENTER_VERTICAL);
        syncToggleRow.setPadding(0, dp(8), 0, 0);
        TextView syncToggleLabel = tv("启用待办同步", 14, TEXT, false);
        syncToggleLabel.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        syncToggleRow.addView(syncToggleLabel);
        Switch syncSwitch = new Switch(this);
        syncSwitch.setChecked(SyncClient.enabled(prefs));
        syncSwitch.setThumbTintList(android.content.res.ColorStateList.valueOf(Color.rgb(23, 23, 23)));
        syncSwitch.setTrackTintList(android.content.res.ColorStateList.valueOf(Color.rgb(200, 200, 200)));
        syncSwitch.setOnCheckedChangeListener((v, checked) -> {
            prefs.edit().putBoolean("sync_enabled", checked).apply();
            syncStatus.setText(SyncClient.statusText(prefs));
        });
        syncToggleRow.addView(syncSwitch);
        syncCard.addView(syncToggleRow);
        Button syncNowBtn = bigButton("立即同步", Color.rgb(23, 23, 23), Color.WHITE);
        Runnable saveSyncFields = () -> {
            String b = syncBase.getText().toString().trim();
            prefs.edit()
                    .putString("sync_base", b.isEmpty() ? SyncClient.DEFAULT_BASE : b)
                    .putString("sync_token", syncToken.getText().toString().trim())
                    .putBoolean("sync_enabled", syncSwitch.isChecked())
                    .apply();
        };
        syncNowBtn.setOnClickListener(v -> {
            saveSyncFields.run();
            if (!SyncClient.configured(prefs)) {
                syncStatus.setText(SyncClient.statusText(prefs));
                toast(SyncClient.token(prefs).isEmpty() ? "先填同步令牌哦" : "同步还没启用");
                return;
            }
            syncNowBtn.setEnabled(false);
            syncNowBtn.setText("正在同步…");
            syncStatus.setText("正在同步…");
            SyncClient.syncNow(this, prefs, (ok, msg, changed) -> {
                syncNowBtn.setEnabled(true);
                syncNowBtn.setText("立即同步");
                syncStatus.setText(SyncClient.statusText(prefs));
                toast(msg);
            });
        });
        pairBtn.setOnClickListener(v -> {
            String code = pairCode.getText().toString().trim();
            if (code.isEmpty()) {
                toast("先填配对码哦");
                return;
            }
            pairBtn.setEnabled(false);
            pairBtn.setText("正在配对…");
            syncStatus.setText("正在配对…");
            SyncClient.pair(prefs, syncBase.getText().toString(), code, (ok, msg) -> {
                pairBtn.setEnabled(true);
                pairBtn.setText("配对");
                if (!ok) {
                    syncStatus.setText(msg);
                    toast(msg);
                    return;
                }
                // 令牌已存好：回填到令牌框（保持遮挡、不显示明文，免得保存时被空框覆盖），
                // 打开启用开关，清掉配对码，然后立即同步一次。
                syncShow.setChecked(false);
                syncToken.setText(SyncClient.token(prefs));
                syncSwitch.setChecked(true);
                pairCode.setText("");
                toast(msg);
                syncNowBtn.performClick();
            });
        });
        syncCard.addView(syncNowBtn);
        Button syncSaveBtn = bigButton("保存同步设置", Color.WHITE, TEXT);
        syncSaveBtn.setOnClickListener(v -> {
            saveSyncFields.run();
            syncStatus.setText(SyncClient.statusText(prefs));
            toast(SyncClient.configured(prefs)
                    ? "保存好啦，进待办页就会自动同步"
                    : "保存好啦，还没填令牌，不会联网");
        });
        syncCard.addView(syncSaveBtn);
        syncCard.addView(syncStatus);
        box.addView(syncCard);

        LinearLayout data = labCard("数据导入 / 导出",
                "导出聊天记录、人设和长期记忆（不含 API Key，Key 永远只留在这台手机里）。导出内容复制到剪贴板，可粘贴保存；导入时先把导出文本复制好，再点导入。聊天里的照片和视频文件存在 App 私有目录，导出文本只带它们的引用路径、不带文件本身：同一台手机导入后还能正常看，换手机导入后引用还在、但文件不在新手机上，会显示不见了。");
        Button exportBtn = bigButton("导出数据（复制到剪贴板）", GREEN, Color.WHITE);
        exportBtn.setOnClickListener(v -> exportData());
        data.addView(exportBtn);
        Button importBtn = bigButton("从剪贴板导入", Color.WHITE, TEXT);
        importBtn.setOnClickListener(v -> importData());
        data.addView(importBtn);
        box.addView(data);

        scroll.addView(box);
        root.addView(scroll);
        setRoot(root);
    }

    private void exportData() {
        try {
            JSONObject out = new JSONObject();
            out.put("app", "niannian");
            out.put("version", 2);
            JSONObject data = new JSONObject();
            for (java.util.Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
                String k = e.getKey();
                if (k.startsWith("api_key") || k.startsWith("siwc_") || k.equals("relay_token")
                        || k.equals("sync_token")
                        || k.startsWith("memory_note_backup")
                        || k.startsWith("pending_capture_")) continue; // Key/令牌/记忆备份永不导出
                data.put(k, e.getValue());
            }
            out.put("data", data);
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("niannian-export", out.toString()));
            toast("导出好啦，已复制到剪贴板（不含 API Key）");
        } catch (Exception e) {
            toast("导出失败：" + shortError(e));
        }
    }

    private void importData() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm.getPrimaryClip() == null || cm.getPrimaryClip().getItemCount() == 0) {
                toast("剪贴板是空的，先复制导出文本"); return;
            }
            CharSequence text = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            JSONObject in = new JSONObject(text.toString());
            if (!"niannian".equals(in.optString("app"))) { toast("这不是念念的导出数据哦"); return; }
            JSONObject data = in.getJSONObject("data");
            new AlertDialog.Builder(this)
                    .setTitle("导入数据？")
                    .setMessage("会用导入内容覆盖现在的聊天记录、人设和记忆。API Key 不受影响。照片和视频只导入引用路径，文件本身不在导出文本里：同一台手机导入后还能看，换手机则文件不在、会显示不见了。")
                    .setNegativeButton("再想想", null)
                    .setPositiveButton("导入", (d, w) -> {
                        SharedPreferences.Editor ed = prefs.edit();
                        java.util.Iterator<String> keys = data.keys();
                        while (keys.hasNext()) {
                            String k = keys.next();
                            if (k.startsWith("api_key") || k.startsWith("siwc_") || k.equals("relay_token")
                                    || k.equals("sync_token")
                                    || k.startsWith("memory_note_backup")
                                    || k.startsWith("pending_capture_")) continue;
                            Object val = data.opt(k);
                            if (val instanceof String) ed.putString(k, (String) val);
                            else if (val instanceof Boolean) ed.putBoolean(k, (Boolean) val);
                            else if (val instanceof Integer) ed.putInt(k, (Integer) val);
                            else if (val instanceof Long) ed.putLong(k, (Long) val);
                            else if (val instanceof Double) ed.putFloat(k, ((Double) val).floatValue());
                        }
                        ed.apply();
                        toast("导入好啦，回来看看小猫们");
                        showList();
                    }).show();
        } catch (Exception e) {
            toast("导入失败，剪贴板里不是有效的导出文本");
        }
    }

    private String normalizeBase(String base) { return ApiClient.normalizeBase(base); }

    // 把聊天里的图片转成模型能看的格式（base64），最近 3 张；
    // 每条都带发送时间标记，模型才能分清昨天和今天的话题。
    private JSONArray visionHistory(JSONArray history) {
        JSONArray out = new JSONArray();
        int imagesLeft = 3;
        long now = System.currentTimeMillis();
        for (int i = history.length() - 1; i >= 0; i--) {
            JSONObject o = history.optJSONObject(i);
            if (o == null) continue;
            String content = o.optString("content", "");
            // 旧开发串话不喂回模型，免得它接着聊开发语境
            if ("assistant".equals(o.optString("role", ""))
                    && CatPersona.devLeakSuspect(content)) continue;
            String stamp = TimeSense.messageStamp(o.optLong("time", 0), now);
            boolean isImage = content.startsWith("[图片表情]") || content.startsWith("[图片]");
            boolean isVideo = content.startsWith("[视频]");
            JSONObject copy = new JSONObject();
            try {
                copy.put("role", o.optString("role", "user"));
                if ((isImage || isVideo) && imagesLeft > 0) {
                    String src = isVideo ? videoCoverPath(content.substring(4))
                            : content.startsWith("[图片表情]")
                            ? content.substring(6) : content.substring(4);
                    String dataUrl = src == null ? null : imageDataUrl(src);
                    String note = stamp + (isVideo
                            ? "（怡宝发来一段视频，下面是视频的封面帧。你只能看到封面，看不到完整视频内容，回复时不要假装看过全片，可以就封面聊聊、问问她视频里发生了什么）"
                            : "（怡宝发来一张图片）");
                    if (dataUrl != null) {
                        imagesLeft--;
                        JSONArray parts = new JSONArray();
                        parts.put(new JSONObject().put("type", "text")
                                .put("text", note));
                        parts.put(new JSONObject().put("type", "image_url")
                                .put("image_url", new JSONObject().put("url", dataUrl)));
                        copy.put("content", parts);
                    } else {
                        copy.put("content", note);
                    }
                } else if (isImage) {
                    copy.put("content", stamp + "（怡宝发来一张图片）");
                } else if (isVideo) {
                    copy.put("content", stamp + "（怡宝发来一段视频，你看不到视频内容，不要假装看过，可以问问她拍了什么）");
                } else {
                    copy.put("content", stamp + content);
                }
            } catch (Exception ignored) {}
            JSONArray tmp = new JSONArray();
            tmp.put(copy);
            for (int j = 0; j < out.length(); j++) tmp.put(out.opt(j));
            out = tmp;
        }
        return out;
    }

    private String imageDataUrl(String src) {
        try {
            android.graphics.Bitmap bmp;
            if (src.startsWith("/")) {
                bmp = android.graphics.BitmapFactory.decodeFile(src);
            } else {
                java.io.InputStream in = getContentResolver().openInputStream(Uri.parse(src));
                bmp = android.graphics.BitmapFactory.decodeStream(in);
                if (in != null) in.close();
            }
            if (bmp == null) return null;
            int max = 1024;
            if (bmp.getWidth() > max || bmp.getHeight() > max) {
                float scale = (float) max / Math.max(bmp.getWidth(), bmp.getHeight());
                bmp = android.graphics.Bitmap.createScaledBitmap(bmp,
                        Math.round(bmp.getWidth() * scale),
                        Math.round(bmp.getHeight() * scale), true);
            }
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, bos);
            return "data:image/jpeg;base64," + android.util.Base64.encodeToString(
                    bos.toByteArray(), android.util.Base64.NO_WRAP);
        } catch (Exception e) {
            return null;
        }
    }

    /** 这只猫的自有补充人设（不含全局默认，只用于定性格池）。 */
    private String ownExtra(Contact c) {
        return c != null && prefs.contains("extra_prompt_" + c.id)
                ? prefs.getString("extra_prompt_" + c.id, "") : "";
    }

    /** 统一人设注入：人设+补充人设+长期记忆+性格口吻+一致性约束，所有生成入口共用。 */
    private String personaFor(Contact c) {
        return CatPersona.systemPrompt(c.id, c.name,
                prefs.getString("remark_" + c.id, ""), c.persona,
                apiPref(c, "extra_prompt", ""), apiPref(c, "memory_note", ""),
                ownExtra(c));
    }

    /** 模型输出自检清洗：冒充/自称AI判废返回 null，串口头禅摘掉。 */
    private String cleanFor(Contact c, String text) {
        return CatPersona.cleanOutput(
                CatPersona.trait(c.id, c.name, c.persona, ownExtra(c)),
                displayName(c), TimeSense.stripMeta(text == null ? "" : text));
    }


    /** 取最近 assistant 文本（防重复用）。 */
    private java.util.List<String> recentAssistantOf(JSONArray history) {
        java.util.List<String> roles = new java.util.ArrayList<>();
        java.util.List<String> contents = new java.util.ArrayList<>();
        if (history != null) for (int i = 0; i < history.length(); i++) {
            JSONObject o = history.optJSONObject(i);
            if (o == null) continue;
            roles.add(o.optString("role", ""));
            contents.add(o.optString("content", ""));
        }
        return CatPersona.recentAssistant(roles, contents, 30);
    }

    /** 历史里怡宝最后一句（防复读用）。 */
    private String lastUserText(JSONArray history) {
        if (history != null) for (int i = history.length() - 1; i >= 0; i--) {
            JSONObject o = history.optJSONObject(i);
            if (o != null && "user".equals(o.optString("role")))
                return o.optString("content", "");
        }
        return "";
    }


    /** 短期上下文锁（最近对话复述），单聊/群聊共用。 */
    private String shortTermPrompt(Contact c, JSONArray history) {
        java.util.List<String> roles = new java.util.ArrayList<>();
        java.util.List<String> contents = new java.util.ArrayList<>();
        java.util.List<String> senders = new java.util.ArrayList<>();
        if (history != null) for (int i = 0; i < history.length(); i++) {
            JSONObject o = history.optJSONObject(i);
            if (o == null) continue;
            roles.add(o.optString("role", ""));
            contents.add(o.optString("content", ""));
            String sn = o.optString("senderName", "");
            if (sn.isEmpty() && !o.optString("sender", "").isEmpty()) {
                Contact s = contactById(o.optString("sender", ""));
                if (s != null) sn = displayName(s);
            }
            senders.add(sn);
        }
        return CatPersona.shortTermContextPrompt(roles, contents, senders,
                displayName(c));
    }

    private boolean isNiannian(Contact c) {
        return c != null && CatPersona.NIANNIA.equals(
                CatPersona.trait(c.id, c.name, c.persona, ownExtra(c)));
    }

    /** 最近几句怡宝的话（追问「最喜欢呢，是哪个」时认上文话题用）。 */
    private String recentUserContext(JSONArray history) {
        StringBuilder sb = new StringBuilder();
        int found = 0;
        if (history != null) for (int i = history.length() - 1; i >= 0 && found < 4; i--) {
            JSONObject o = history.optJSONObject(i);
            if (o != null && "user".equals(o.optString("role"))) {
                sb.insert(0, o.optString("content", "") + "\n");
                found++;
            }
        }
        return sb.toString();
    }

    // ---------- 回复来源诊断（怡宝问：用的 Gemini API 为什么串到本地） ----------
    // 记录最近一次回复到底走的哪条路、为什么，API 设置页能看（不含 Key）。
    private void recordReplyDiag(Contact c, String source, String reason) {
        try {
            prefs.edit()
                    .putString("diag_reply_source", source)
                    .putString("diag_reply_reason", reason == null ? "" : reason)
                    .putString("diag_reply_contact",
                            c == null ? "" : displayName(c))
                    .putLong("diag_reply_time", System.currentTimeMillis())
                    .apply();
        } catch (Exception ignored) {}
    }

    /** 通道判定没接上模型的具体原因（hasApi=false 时）。 */
    private String noApiReason(Contact c) {
        String provider = providerFor(c);
        if ("local".equals(provider))
            return "通道选的是「本地小猫」，根本没走 API（在 API 设置里切换通道）";
        if ("chatgpt".equals(provider))
            return "通道选的是 ChatGPT，但还没登录连接，所以走本地";
        return "通道是 API Key，但当前选中的服务商（" + apiVendorFor(c)
                + "）那一栏 Key 是空的，所以没发请求、直接走本地"
                + "（Key 可能填在别的服务商栏里了）";
    }

    /** API 报错分类成人话（额度/超时/Key/模型名/网络）。 */
    private String classifyApiError(Exception e) {
        String m = e == null ? "" : String.valueOf(e.getMessage());
        String low = m.toLowerCase(java.util.Locale.US);
        if (m.contains("429") || low.contains("quota") || low.contains("resource_exhausted")
                || m.contains("额度"))
            return "API 额度/限流（" + shortError(e) + "）";
        if (low.contains("timeout") || low.contains("timed out"))
            return "API 请求超时（" + shortError(e) + "）";
        if (m.contains("401") || m.contains("403") || low.contains("api key")
                || low.contains("permission"))
            return "API Key/权限问题（" + shortError(e) + "）";
        if (m.contains("404") || low.contains("not found") || m.contains("模型"))
            return "模型名/地址问题（" + shortError(e) + "）";
        return "API 请求失败（" + shortError(e) + "）";
    }

    /** API 设置页诊断文案：当前有效通道 + 最近一次回复来源/原因。 */
    private String replyDiagText(Contact target) {
        String provider = providerFor(target);
        String channel = "local".equals(provider) ? "本地小猫"
                : "chatgpt".equals(provider)
                ? "ChatGPT" + (chatGpt().connected() ? "（已连接）" : "（未连接）")
                : "API Key · 服务商 " + apiVendorFor(target)
                + " · 模型 " + currentModelLabel(target)
                + (hasApi(target) ? " · Key 已填" : " · Key 是空的");
        Contact nn = contactById("niannian");
        String nnChannel = nn == null ? "（没找到念念）"
                : "local".equals(providerFor(nn)) ? "本地小猫"
                : "chatgpt".equals(providerFor(nn))
                ? "ChatGPT Plus（已连接）· 模型 " + currentModelLabel(nn)
                + "（不是 Gemini）"
                : "API Key · 服务商 " + apiVendorFor(nn)
                + " · 模型 " + currentModelLabel(nn);
        StringBuilder sb = new StringBuilder("【回复诊断】念念实际通道：")
                .append(nnChannel)
                .append("\n当前页面通道：").append(channel);
        long t = prefs.getLong("diag_reply_time", 0);
        if (t > 0) {
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat(
                    "MM-dd HH:mm", java.util.Locale.CHINA);
            sb.append("\n最近一次回复：").append(fmt.format(new java.util.Date(t)))
                    .append(" · ").append(prefs.getString("diag_reply_contact", ""))
                    .append(" · 来源=").append(prefs.getString("diag_reply_source", ""))
                    .append("\n原因：").append(prefs.getString("diag_reply_reason", ""));
        } else {
            sb.append("\n最近一次回复：还没记录（更新后聊一句再来看）");
        }
        sb.append("\n（这里不显示 Key。截图发给 Muse 就能判断为什么走本地。）");
        return sb.toString();
    }

    /** API 挂了时的本地塔罗答案：同问答案抽一次就记住，和发出去的一致。 */
    private String tarotLocalAnswerSaving(String text, String context) {
        String[] d = CatPersona.tarotSentenceDraws(new Random(), text,
                context, 1, savedTarotAnswer(text, context));
        saveTarotAnswer(text, context, d[2]);
        return CatPersona.tarotLocalAnswerFor(d, text, new Random());
    }

    private String nickDiagNote(String[] tarotAnswer, String forcedAnswer) {
        if (tarotAnswer == null || tarotAnswer[2] == null
                || tarotAnswer[2].isEmpty()) return "";
        return "；定下的答案=" + tarotAnswer[2]
                + (forcedAnswer != null ? "（记住的，没重新抽）" : "（本次抽牌定的，已记住）");
    }

    // 同问答案一致性：称呼/选择/是非题抽牌定一次后按问题键记住，
    // 后续同问按记住的答不翻供；她明确说重新抽才换。
    // 存储：tarot_answers 每行「问题键\t答案」，最多留 50 条；
    // 旧称呼答案 tarot_nickname_answer 兼容读取。
    private String savedTarotAnswer(String userText, String context) {
        String key = CatPersona.tarotQuestionKey(userText, context);
        if (key == null) return null;
        if (CatPersona.wantsRedraw(userText)) return null;
        for (String line : prefs.getString("tarot_answers", "").split("\n")) {
            int tab = line.indexOf('\t');
            if (tab > 0 && key.equals(line.substring(0, tab)))
                return line.substring(tab + 1);
        }
        if ("nickname".equals(key)) {
            String v = prefs.getString("tarot_nickname_answer", "");
            return v == null || v.isEmpty() ? null : v;
        }
        return null;
    }

    private void saveTarotAnswer(String userText, String context, String chosen) {
        String key = CatPersona.tarotQuestionKey(userText, context);
        if (key == null || chosen == null || chosen.isEmpty()) return;
        java.util.List<String> lines = new java.util.ArrayList<>();
        for (String line : prefs.getString("tarot_answers", "").split("\n")) {
            int tab = line.indexOf('\t');
            if (tab > 0 && !key.equals(line.substring(0, tab))) lines.add(line);
        }
        lines.add(key + "\t" + chosen);
        while (lines.size() > 50) lines.remove(0);
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            if (sb.length() > 0) sb.append("\n");
            sb.append(line);
        }
        SharedPreferences.Editor ed = prefs.edit()
                .putString("tarot_answers", sb.toString())
                .putLong("tarot_answer_time", System.currentTimeMillis());
        if ("nickname".equals(key))
            ed.putString("tarot_nickname_answer", chosen);
        ed.apply();
    }

    private String callApi(Contact c, JSONArray history) throws Exception {
        return callApi(c, history, "");
    }

    private String callApi(Contact c, JSONArray history, String linkNote) throws Exception {
        String persona = personaFor(c);
        String lastUserForTarot = lastUserText(history);
        String tarotContext = recentUserContext(history);
        // 抽牌范围：日常对话按以前的塔罗语气方式（tarotDraw 定语气，
        // 受实验室开关）；只有她提问/要他表态选择时才严格抽牌，
        // 只抽 1 张定答案+语气，不许打太极。同问答案记住不翻供。
        String forcedAnswer = isNiannian(c)
                && CatPersona.isTarotQuestion(lastUserForTarot, tarotContext)
                ? savedTarotAnswer(lastUserForTarot, tarotContext) : null;
        String[] tarotAnswer = isNiannian(c)
                && CatPersona.isTarotQuestion(lastUserForTarot, tarotContext)
                ? CatPersona.tarotSentenceDraws(new Random(), lastUserForTarot,
                        tarotContext, 1, forcedAnswer)
                : null;
        if (tarotAnswer != null)
            saveTarotAnswer(lastUserForTarot, tarotContext, tarotAnswer[2]);
        if (tarotAnswer != null) {
            persona += "\n" + tarotAnswer[0];
        } else if (prefs.getBoolean("lab_dsh_tarot", true)) {
            persona += "\n" + tarotDraw(history);
        }
        persona += "\n回复像真人发微信一样分气泡：每句话单独一行，或者用 ||| 分隔，一次最多 4 个气泡，不要写成一大段。";
        persona += "\n你能发语音消息：怡宝让你发语音、想听你声音时，App 会把你这条回复念成语音条发给她（念念是她选定的 B 版音色）。绝对不要说发不了语音、只能打字。语音台词要像真人随口说：最多两句、每句 8 到 15 个字，一句一个意思，用句号断开留气口；口语短句，不要书面连接词、不要括号旁白、不要儿化词（一会儿说一会，不说一下；不说这儿/歇会儿）、不要说咋样；语气词嗯诶最多一个，不要把想字说得很重，不要朗读腔。";
        persona += "\n你有画笔：怡宝让你画图、或你想发图片时，单独一行写 [画图:详细的英文画面描述]，App 会真的画出来发给她。不要说你不能画图。";
        persona += stickerInstruction(c);
        persona += LinkShare.personaNote(linkNote);
        persona += TimeSense.contextPrompt(System.currentTimeMillis(),
                previousMessageTime(history));
        // 念念单聊不设防重复守卫（怡宝 05:33 明确要求）：不塞禁重清单逼他换说法
        if (!isNiannian(c))
            persona += CatPersona.antiRepeatPrompt(recentAssistantOf(history));
        persona += shortTermPrompt(c, history);
        java.util.List<String> recent = recentAssistantOf(history);
        String lastUser = lastUserText(history);
        // 念念单聊防重复清干净：不拼 forbiddenPrompt 禁重清单
        if (!isNiannian(c))
            persona += CatPersona.forbiddenPrompt(null, lastUser);
        if (lastUser != null && lastUser.contains("[表情包:"))
            persona += "\n她刚发了一个表情包。按表情的情绪自然接一句，"
                    + "可短可逗、带一点你的反应，不许说这个表情好可爱我先存下了，"
                    + "不许每次都同一句。";
        if (CatPersona.isNicknameCall(lastUser))
            persona += "\n她这句只是叫你的称呼，没在讲事情。你要自然应声"
                    + "（在呢/怎么啦/想我啦这类），不许夸她讲事情认真、"
                    + "不许说听得入迷、不许答非所问。";
        String cleaned = null;
        String softCandidate = null; // 只撞软守卫的模型回复（硬守卫全过）
        StringBuilder rejectLog = new StringBuilder();
        // 守卫重试：硬守卫（打太极/预设/硬切话题/答非所问/复读/清洗判废）
        // 判废重试；软守卫（和最近太像）最多重试 1 次就接受模型回复。
        // 第 4 次仍 hardBad：置空落本地，绝不把坏回复发出去，
        // 也不回退到前面的软候选。
        for (int attempt = 0; attempt < 4; attempt++) {
            String reply = chatAny(c, persona, visionHistory(history));
            cleaned = cleanFor(c, reply);
            boolean evasive = tarotAnswer != null && cleaned != null
                    && CatPersona.tarotEvasiveSuspect(cleaned, lastUser,
                            tarotContext, tarotAnswer[2], tarotAnswer[4]);
            boolean echoes = cleaned != null
                    && CatPersona.echoesUser(cleaned, lastUser);
            boolean presumption = cleaned != null
                    && CatPersona.presumptionSuspect(cleaned, lastUser);
            boolean relevance = cleaned != null
                    && CatPersona.relevanceSuspect(cleaned, lastUser, tarotContext);
            boolean scene = cleaned != null
                    && CatPersona.sceneSuspect(cleaned, lastUser, tarotContext);
            boolean topicJump = cleaned != null
                    && CatPersona.topicJumpSuspect(cleaned, lastUser, tarotContext);
            boolean hardBad = cleaned == null || evasive || echoes
                    || presumption || relevance || topicJump;
            // 念念单聊取消防重复守卫：和最近太像不拦、不重试，只留整句
            // 一字不差连发多次的极端情况；其他联系人保留放宽后的软守卫。
            boolean softBad = !hardBad && (isNiannian(c)
                    ? CatPersona.exactRepeatExtreme(cleaned, recent)
                    : CatPersona.tooSimilar(cleaned, recent)
                            || CatPersona.isRepeatOfRecent(cleaned, recent));
            if (!hardBad && !softBad) {
                recordReplyDiag(c, "模型 API",
                        "请求成功，第" + (attempt + 1) + "次生成通过守卫"
                                + (rejectLog.length() > 0
                                        ? "（此前拦过：" + rejectLog + "）" : "")
                                + nickDiagNote(tarotAnswer, forcedAnswer));
                break;
            }
            String reason = cleaned == null ? "清洗判废(空/病句/串话/自称猫)"
                    : evasive ? "打太极/方向相反被拦"
                    : scene ? "无关食物场景被拦"
                    : relevance ? "答非所问被拦"
                    : presumption ? "预设她状态被拦"
                    : topicJump ? "硬切话题被拦"
                    : echoes ? "复读她的话被拦"
                    : "和最近说过太像被拦(软守卫)";
            if (rejectLog.length() > 0) rejectLog.append("；");
            rejectLog.append("第").append(attempt + 1).append("次:").append(reason);
            if (softBad) {
                if (softCandidate == null) softCandidate = cleaned;
                // 只是软守卫：重试 1 次仍软就接受模型回复，不连拦逼怪话，
                // 诊断如实写软守卫放行，不冒充通过守卫。
                if (attempt >= 1) {
                    recordReplyDiag(c, "模型 API",
                            "请求成功，第" + (attempt + 1)
                                    + "次生成只撞防重复软守卫，已优先用模型回复，没走本地（"
                                    + rejectLog + "）"
                                    + nickDiagNote(tarotAnswer, forcedAnswer));
                    break;
                }
            }
            if (attempt == 3) {
                // 重试耗尽：第 4 次仍 hardBad 就置空落本地，软候选也作废
                if (hardBad) {
                    cleaned = null;
                    softCandidate = null;
                } else {
                    recordReplyDiag(c, "模型 API",
                            "请求成功，第4次生成只撞防重复软守卫，"
                                    + "已优先用模型回复，没走本地（" + rejectLog + "）"
                                    + nickDiagNote(tarotAnswer, forcedAnswer));
                }
                break;
            }
            // 重试禁令按真实原因写，不拿防重复话术糊弄其他守卫
            String prev = cleaned == null ? ""
                    : cleaned.replaceAll("\\s+", " ");
            if (cleaned == null) {
                persona += "\n【重试禁令】你上一版被系统清洗判废了（空/病句/串话/"
                        + "自称猫/冒充别人）。这次用短句通顺地说：主语分清、"
                        + "你是人不是猫、只以自己的身份说话，直接回应她刚说的话。";
            } else if (evasive) {
                persona += "\n【重试禁令】你上一版「" + prev
                        + "」在打太极或方向和定下的答案相反，被系统拦下了。"
                        + "这次第一句就明确给出定下的答案"
                        + (tarotAnswer[2].isEmpty() ? "（明确倾向）"
                                : "「" + tarotAnswer[2] + "」")
                        + "，不许说都行/都顺耳/都喜欢，不许反问她，"
                        + "后续气泡不许引入新倾向或改口。";
            } else if (scene) {
                persona += "\n【重试禁令】你上一版「" + prev
                        + "」凭空摆出无关食物场景，被系统拦下了。她刚说的是「"
                        + lastUser + "」，这次只回应这一句，不许编豆浆/奶茶等"
                        + "她没提的吃喝场景。";
            } else if (relevance) {
                persona += "\n【重试禁令】你上一版「" + prev
                        + "」答非所问被系统拦下了。她刚说的是「" + lastUser
                        + "」，这次直接回应这一句：她只是叫称呼就自然应声，"
                        + "不许夸她讲事情、不许说听得入迷。";
            } else if (presumption) {
                persona += "\n【重试禁令】你上一版「" + prev
                        + "」预设了她正在做什么/什么状态，被系统拦下了。"
                        + "你不知道她现在在干嘛，不许断言她没睡/在做作业/眼睛酸，"
                        + "只能问她在干嘛，或只说你自己的事。";
            } else if (topicJump) {
                persona += "\n【重试禁令】你上一版「" + prev
                        + "」硬切到她没提的兴趣话题，被系统拦下了。"
                        + "这次只接当前话题「" + lastUser + "」，不许扯无畏契约等游戏话题。";
            } else if (echoes) {
                persona += "\n【重试禁令】你上一版「" + prev
                        + "」复读了怡宝的话，被系统拦下了。这次用你自己的话"
                        + "回应她刚说的「" + lastUser + "」，带一点新内容。";
            } else {
                persona += "\n【重试禁令】你上一版「" + prev
                        + "」和你最近说过的话太像，被系统拦下了。"
                        + "这次换一个具体细节或新角度，按你的人设重新说，不许只换几个字。";
            }
            cleaned = null;
        }
        if (cleaned == null && softCandidate != null) {
            // 只有软守卫拦过、硬守卫全过的候选才优先模型回复
            cleaned = softCandidate;
            recordReplyDiag(c, "模型 API",
                    "请求成功，防重复软守卫拦过（" + rejectLog
                            + "），已优先用模型回复，没走本地"
                            + nickDiagNote(tarotAnswer, forcedAnswer));
        }
        maybeAutoMemory(c, history);
        if (cleaned != null) cleaned = CatPersona.stripRecentStickers(
                CatPersona.trimSingleChat(cleaned), recent);
        if (cleaned != null && tarotAnswer != null
                && "card".equals(tarotAnswer[4])
                && !cleaned.contains(tarotAnswer[3].replaceAll("正位|逆位", "")))
            cleaned = "抽到的是「" + tarotAnswer[3] + "」。\n" + cleaned;
        if (cleaned != null) return cleaned;
        recordReplyDiag(c, "本地兜底",
                "API 请求通了，但模型回复被硬守卫连续判废4次（" + rejectLog
                        + "），第4次仍不合格已置空、重试耗尽才落本地"
                        + nickDiagNote(tarotAnswer, forcedAnswer));
        // 模型重试全被硬守卫拦：念念提问走本地严格抽牌兜底（必给明确答案，
        // 用定下的答案不翻供），日常走原本地池
        return tarotAnswer != null
                ? CatPersona.tarotLocalize(
                        CatPersona.localChatAvoiding(c.id, c.name, c.persona,
                                ownExtra(c), false, recent, lastUser, new Random()),
                        lastUser, tarotContext, new Random(), tarotAnswer[2])
                : CatPersona.localChatAvoiding(c.id, c.name, c.persona, ownExtra(c), false,
                        recent, lastUser, new Random());
    }


    // ---------- 每周日精简长期记忆：删重复繁杂，保留重要事实 ----------
    private String currentWeekKey() {
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setFirstDayOfWeek(java.util.Calendar.MONDAY);
        cal.setMinimalDaysInFirstWeek(4);
        return cal.get(java.util.Calendar.YEAR) + "-W"
                + cal.get(java.util.Calendar.WEEK_OF_YEAR);
    }

    private void maybeWeeklyMemorySummary() {
        if (prefs == null || memorySummaryRunning) return;
        java.util.Calendar cal = java.util.Calendar.getInstance();
        if (cal.get(java.util.Calendar.DAY_OF_WEEK) != java.util.Calendar.SUNDAY) return;
        if (currentWeekKey().equals(prefs.getString("last_memory_summary_week", ""))) return;
        runMemorySummary(false);
    }

    private Contact contactById(String id) {
        for (Contact c : contacts) if (c.id.equals(id)) return c;
        return null;
    }

    // manual=true 为实验室按钮手动触发；false 为周日自动
    private void runMemorySummary(final boolean manual) {
        if (memorySummaryRunning) return;
        memorySummaryRunning = true;
        new Thread(() -> {
            int done = 0, skipped = 0, failed = 0;
            try {
                // 收集全部长期记忆条目：全部默认 + 每联系人（含自定义）
                java.util.List<String> keys = new java.util.ArrayList<>();
                for (String k : prefs.getAll().keySet()) {
                    if (k.equals("memory_note")
                            || (k.startsWith("memory_note_")
                                    && !k.startsWith("memory_note_backup")))
                        keys.add(k);
                }
                java.util.Collections.sort(keys);
                for (String key : keys) {
                    String original = prefs.getString(key, "");
                    String trimmed = original.trim();
                    if (trimmed.length() < 200) { skipped++; continue; }
                    String suffix = key.substring("memory_note".length());
                    Contact c = suffix.isEmpty() ? null
                            : contactById(suffix.substring(1));
                    // 本地小猫 / 没接模型：跳过保留原文
                    if (!hasApi(c)) { skipped++; continue; }
                    try {
                        JSONArray h = new JSONArray();
                        JSONObject ask = new JSONObject();
                        ask.put("role", "user");
                        ask.put("content",
                                "下面是一份关于怡宝的长期记忆。请把它精简整理一遍："
                                + "删去重复、过时、繁杂啰嗦的表述，合并同类内容；"
                                + "保留全部重要事实，包括喜好、雷区、关系、重要日期、习惯和约定；删去 App 开发过程行（改界面、图标、版本、发版、代码、Hermes、Muse 改动），那不是小猫的记忆；"
                                + "人名、数字、日期一个都不要丢，不要编造原文没有的信息；"
                                + "条理化分行，每条一行，简短具体。"
                                + "只输出精简后的记忆正文，不要解释，不要加标题，不要用代码块包裹。\n\n"
                                + "长期记忆原文：\n" + trimmed);
                        h.put(ask);
                        String out = chatAny(c,
                                "你负责整理长期记忆，只输出精简后的记忆正文。", h).trim();
                        if (out.startsWith("```")) {
                            out = out.replaceFirst("^```[a-zA-Z]*\\n?", "")
                                     .replaceFirst("\\n?```$", "").trim();
                        }
                        out = CatPersona.stripDevLines(out); // 开发行代码级摘掉，不只靠提示词
                        // 安全校验：非空、不长于原文、不少于原文 20%（防模型抽风丢光）
                        if (out.isEmpty() || out.length() > trimmed.length()
                                || out.length() < trimmed.length() * 0.2) {
                            failed++; continue;
                        }
                        // 精简期间记忆被改过（她手动编辑/边聊边记追加）：不覆盖新内容
                        if (!original.equals(prefs.getString(key, ""))) {
                            skipped++; continue;
                        }
                        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
                                .format(new Date());
                        prefs.edit()
                                .putString("memory_note_backup" + suffix, original)
                                .putString("memory_note_backup_date" + suffix, today)
                                .putString(key, out)
                                .apply();
                        done++;
                    } catch (Exception e) {
                        failed++; // 失败保留原文，下周再试
                    }
                }
            } catch (Exception ignored) {
            } finally {
                String when = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
                        .format(new Date());
                String result = "精简了 " + done + " 条"
                        + (skipped > 0 ? "，跳过 " + skipped + " 条" : "")
                        + (failed > 0 ? "，失败 " + failed + " 条" : "");
                SharedPreferences.Editor ed = prefs.edit()
                        .putString("last_memory_summary_date", when)
                        .putString("last_memory_summary_result", result);
                if (!manual) ed.putString("last_memory_summary_week", currentWeekKey());
                ed.apply();
                memorySummaryRunning = false;
                if (manual) {
                    final String msg = "长期记忆精简完啦：" + result;
                    runOnUiThread(() -> {
                        toast(msg);
                        if ("lab".equals(screen)) showLab();
                    });
                }
            }
        }).start();
    }

    // 边聊边记：每 8 轮在后台提炼新事实，追加进这只小猫的长期记忆
    private void maybeAutoMemory(Contact c, JSONArray history) {
        if (!prefs.getBoolean("lab_auto_memory", true)) return;
        String countKey = "auto_mem_count_" + c.id;
        int n = prefs.getInt(countKey, 0) + 1;
        prefs.edit().putInt(countKey, n).apply();
        if (n % 8 != 0) return;
        final String suffix = prefs.contains("memory_note_" + c.id) ? "_" + c.id : "";
        final String existing = CatPersona.stripDevLines(apiPref(c, "memory_note", ""));
        final JSONArray histCopy = history;
        new Thread(() -> {
            try {
                JSONArray h = new JSONArray();
                JSONObject ask = new JSONObject();
                ask.put("role", "user");
                ask.put("content", "下面是我和怡宝最近的聊天记录。请提炼出值得长期记住的、关于怡宝的新事实（喜好、习惯、重要日期、约定、雷区、近况变化），每条一行，简短具体。已经在已有记忆里的不要重复。不要提炼 App 开发过程（改界面、图标排版、版本号、发版推送、代码 bug、Hermes 监督、Muse 改了什么），那不是小猫的记忆。没有新事实就只回复：无。不要解释，不要编号。\n\n已有记忆：\n"
                        + (existing.isEmpty() ? "（空）" : existing)
                        + "\n\n聊天记录：\n" + histCopy.toString());
                h.put(ask);
                String out = chatAny(c, "你负责整理长期记忆，只输出提炼出的事实行。", h).trim();
                if (out.isEmpty() || out.equals("无")) return;
                StringBuilder merged = new StringBuilder(existing);
                for (String line : out.split("\n")) {
                    String t = line.trim().replaceFirst("^[-•·]\\s*", "");
                    if (t.isEmpty() || t.equals("无") || existing.contains(t)) continue;
                    if (!CatPersona.stripDevLines(t).equals(t)) continue; // 开发语境不进长期记忆
                    if (merged.length() > 0) merged.append("\n");
                    merged.append(t);
                }
                if (merged.length() > existing.length()) {
                    prefs.edit().putString("memory_note" + suffix, merged.toString()).apply();
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private int stickerRes(String name) {
        switch (name) {
            case "我乖乖的": return R.drawable.stk_guai;
            case "抱爱心": return R.drawable.stk_bao;
            case "拍拍": return R.drawable.stk_pai;
            case "星星眼": return R.drawable.stk_xing;
            case "心动": return R.drawable.stk_xindong;
            case "盯": return R.drawable.stk_ding;
            default: return 0;
        }
    }

    private JSONObject stickerCatalogCache;
    private JSONObject stickerCatalog() {
        if (stickerCatalogCache != null) return stickerCatalogCache;
        try {
            java.io.InputStream in = getAssets().open("stickers/catalog.json");
            byte[] buf = new byte[in.available()]; in.read(buf); in.close();
            stickerCatalogCache = new JSONObject(new String(buf, "UTF-8"));
        } catch (Exception e) { stickerCatalogCache = new JSONObject(); }
        return stickerCatalogCache;
    }

    private JSONObject stickerTagsCache;
    private JSONObject stickerTags() {
        if (stickerTagsCache != null) return stickerTagsCache;
        try {
            java.io.InputStream in = getAssets().open("stickers/tags.json");
            byte[] buf = new byte[in.available()]; in.read(buf); in.close();
            stickerTagsCache = new JSONObject(new String(buf, "UTF-8"));
        } catch (Exception e) { stickerTagsCache = new JSONObject(); }
        return stickerTagsCache;
    }

    private java.util.Set<String> stickerAssetNames;
    /** 表情名是否真有图：内置六个、assets 里的分类图、或自定义表情。 */
    private boolean stickerExists(String name) {
        if (name == null || name.isEmpty()) return false;
        if (stickerRes(name) != 0) return true;
        if (name.startsWith("自定义")) return customStickerUri(name) != null;
        if (stickerAssetNames == null) {
            stickerAssetNames = new java.util.HashSet<>();
            try {
                String[] files = getAssets().list("stickers");
                if (files != null) for (String f : files) {
                    int dot = f.lastIndexOf('.');
                    stickerAssetNames.add(dot > 0 ? f.substring(0, dot) : f);
                }
            } catch (Exception ignored) {}
        }
        return stickerAssetNames.contains(name);
    }

    private boolean loadSticker(ImageView img, String name) {
        int res = stickerRes(name);
        if (res != 0) { img.setImageResource(res); return true; }
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            // 表情资产已压缩为 WebP（动图为动态 WebP，仍会动）；gif 为旧资产兜底
            for (String ext : new String[]{".webp", ".gif"}) {
                try {
                    android.graphics.ImageDecoder.Source src = android.graphics.ImageDecoder
                            .createSource(getAssets(), "stickers/" + name + ext);
                    android.graphics.drawable.Drawable d =
                            android.graphics.ImageDecoder.decodeDrawable(src);
                    img.setImageDrawable(d);
                    if (d instanceof android.graphics.drawable.Animatable)
                        ((android.graphics.drawable.Animatable) d).start();
                    return true;
                } catch (Exception ignored) {}
            }
        }
        for (String ext : new String[]{".webp", ".jpg"}) {
            try {
                java.io.InputStream in = getAssets().open("stickers/" + name + ext);
                Bitmap bmp = BitmapFactory.decodeStream(in); in.close();
                if (bmp != null) { img.setImageBitmap(bmp); return true; }
            } catch (Exception ignored) {}
        }
        return false;
    }

    private String customStickerUri(String name) {
        try {
            if (!name.startsWith("自定义")) return null;
            int idx = Integer.parseInt(name.substring(3)) - 1;
            JSONArray arr = new JSONArray(prefs.getString("custom_emojis", "[]"));
            if (idx >= 0 && idx < arr.length()) return arr.getString(idx);
        } catch (Exception ignored) {}
        return null;
    }

    private String stickerInstruction(Contact c) {
        StringBuilder sb = new StringBuilder(CatPersona.stickerInstruction(
                CatPersona.trait(c.id, c.name, c.persona, ownExtra(c))));
        try {
            int n = new JSONArray(prefs.getString("custom_emojis", "[]")).length();
            if (n > 0) {
                sb.append("怡宝自定义的也能用：");
                for (int i = 1; i <= n; i++) sb.append("自定义").append(i).append(i < n ? "、" : "。");
            }
        } catch (Exception ignored) {}
        return sb.toString();
    }

    private String tarotDraw(JSONArray history) {
        String[] major = {"愚者", "魔术师", "女祭司", "女皇", "皇帝", "教皇", "恋人", "战车",
                "力量", "隐者", "命运之轮", "正义", "倒吊人", "死神", "节制", "恶魔",
                "高塔", "星星", "月亮", "太阳", "审判", "世界"};
        String[] suits = {"权杖", "圣杯", "宝剑", "星币"};
        String[] ranks = {"一", "二", "三", "四", "五", "六", "七", "八", "九", "十",
                "侍从", "骑士", "王后", "国王"};
        java.util.List<String> deck = new java.util.ArrayList<>();
        for (String m : major) deck.add(m);
        for (String s : suits) for (String r : ranks) deck.add(s + r);
        String lastUser = "";
        try {
            for (int i = history.length() - 1; i >= 0; i--) {
                JSONObject o = history.getJSONObject(i);
                if ("user".equals(o.optString("role"))) { lastUser = o.optString("content"); break; }
            }
        } catch (Exception ignored) {}
        boolean question = lastUser.contains("?") || lastUser.contains("？")
                || lastUser.contains("怎么办") || lastUser.contains("纠结")
                || lastUser.contains("选哪个") || lastUser.contains("要不要");
        int count = question ? 3 : 1;
        java.util.Collections.shuffle(deck, new java.util.Random());
        StringBuilder sb = new StringBuilder("（后台已为你抽好牌，只当潜意识背景定语气和态度：");
        String[] pos = {"现状", "阻碍", "指引"};
        for (int i = 0; i < count; i++) {
            if (i > 0) sb.append("，");
            if (count == 3) sb.append(pos[i]).append("=");
            sb.append(deck.get(i)).append(new java.util.Random().nextBoolean() ? "正位" : "逆位");
        }
        sb.append("。绝不能提牌名、不能说抽牌感应、不能做动作，把牌意化进语气里。）");
        return sb.toString();
    }

    private int currentVersionCode() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode; }
        catch (Exception e) { return 1; }
    }

    private String httpGetString(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("User-Agent", "NiannianApp");
        int code = conn.getResponseCode();
        InputStream is = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        StringBuilder sb = new StringBuilder();
        if (is != null) {
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }
        }
        conn.disconnect();
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
        return sb.toString();
    }

    private void checkForUpdate(String url, TextView status) {
        new Thread(() -> {
            try {
                JSONObject info = new JSONObject(httpGetString(url));
                int remote = info.optInt("versionCode", 0);
                String name = info.optString("versionName", "");
                String apkUrl = info.optString("apkUrl", "");
                String notes = info.optString("notes", "");
                runOnUiThread(() -> {
                    if (remote <= currentVersionCode()) {
                        status.setText("已经是最新版啦，不用更新。");
                    } else if (apkUrl.isEmpty()) {
                        status.setText("发现新版 v" + name + "，但更新信息里没写下载地址，告诉 Muse 一声。");
                    } else {
                        status.setText("发现新版 v" + name + "。");
                        new AlertDialog.Builder(this)
                                .setTitle("有新版 v" + name)
                                .setMessage(notes.isEmpty() ? "要现在下载更新吗？聊天记录和 API 设置都会保留。" : notes)
                                .setNegativeButton("等会儿", null)
                                .setPositiveButton("下载更新", (d, w) -> downloadUpdate(apkUrl, status))
                                .show();
                    }
                });
            } catch (Exception e) {
                String m = shortError(e);
                runOnUiThread(() -> status.setText("没查到更新：" + m + "。检查一下更新地址对不对、网络通不通。"));
            }
        }).start();
    }

    private void downloadUpdate(String apkUrl, TextView status) {
        status.setText("正在下载新版……");
        new Thread(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(apkUrl).openConnection();
                conn.setConnectTimeout(20000);
                conn.setReadTimeout(60000);
                conn.setRequestProperty("User-Agent", "NiannianApp");
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) throw new Exception("HTTP " + code);
                File out = new File(getCacheDir(), "update.apk");
                if (apkUrl.contains(".b64")) {
                    StringBuilder b64 = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(
                            conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) b64.append(line.trim());
                    }
                    conn.disconnect();
                    byte[] bytes = Base64.decode(b64.toString(), Base64.DEFAULT);
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        fos.write(bytes);
                    }
                    runOnUiThread(() -> installUpdate(status));
                    return;
                }
                long total = conn.getContentLengthLong();
                long done = 0;
                try (InputStream is = conn.getInputStream();
                     FileOutputStream fos = new FileOutputStream(out)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = is.read(buf)) != -1) {
                        fos.write(buf, 0, n);
                        done += n;
                        if (total > 0) {
                            int pct = (int) (done * 100 / total);
                            runOnUiThread(() -> status.setText("正在下载新版……" + pct + "%"));
                        }
                    }
                }
                conn.disconnect();
                runOnUiThread(() -> installUpdate(status));
            } catch (Exception e) {
                String m = shortError(e);
                runOnUiThread(() -> status.setText("下载没成功：" + m));
            }
        }).start();
    }

    private void installUpdate(TextView status) {
        if (!getPackageManager().canRequestPackageInstalls()) {
            status.setText("下载好啦。先允许念念安装应用，回来再点一次检查更新。");
            Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
            return;
        }
        status.setText("下载好啦，点系统弹出的「更新」就行。");
        Uri uri = Uri.parse("content://com.yibao.niannian.fileprovider/update.apk");
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    /** 发现页条目：未读数红点紧跟在标题后面（如「朋友圈 ③」），箭头仍在最右。 */
    private LinearLayout discoverRowBadge(int iconRes, String title, int badgeCount, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (glassTheme()) { row.setBackground(glassInset(16, 200, 14, 3)); row.setElevation(dp(2)); }
        else row.setBackgroundColor(cardColor());
        row.setPadding(dp(glassTheme() ? 28 : 16), dp(16), dp(glassTheme() ? 28 : 16), dp(16));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        if (glassTheme()) icon.setColorFilter(GLASS_DEEP);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
        row.addView(icon);
        TextView t = tv(title, 17, TEXT, false);
        t.setPadding(dp(14), 0, 0, 0);
        row.addView(t);
        if (badgeCount > 0) {
            TextView badge = tv(badgeCount > 99 ? "99+" : String.valueOf(badgeCount), 11, Color.WHITE, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(round(Color.rgb(250, 81, 81), 9));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    badgeCount > 9 ? dp(25) : dp(18), dp(18));
            bp.leftMargin = dp(8);
            badge.setLayoutParams(bp);
            row.addView(badge);
        }
        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
        row.addView(spacer);
        row.addView(tv("›", 20, GREY, false));
        row.setOnClickListener(click);
        return row;
    }

    private LinearLayout discoverRow(int iconRes, String title, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (glassTheme()) { row.setBackground(glassInset(16, 200, 14, 3)); row.setElevation(dp(2)); }
        else row.setBackgroundColor(cardColor());
        row.setPadding(dp(glassTheme() ? 28 : 16), dp(16), dp(glassTheme() ? 28 : 16), dp(16));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        if (glassTheme()) icon.setColorFilter(GLASS_DEEP);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
        row.addView(icon);
        TextView t = tv(title, 17, TEXT, false);
        t.setPadding(dp(14), 0, 0, 0);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(t);
        row.addView(tv("›", 20, GREY, false));
        row.setOnClickListener(click);
        return row;
    }

    /** 怡宝自己的帖子是否私密：私密帖小猫看不到，不点赞不评论不进互动消息。 */
    private boolean isPrivateOwnPost(String postId) {
        JSONArray own = ownPosts();
        for (int i = 0; i < own.length(); i++) {
            JSONObject o = own.optJSONObject(i);
            if (o != null && postId.equals(o.optString("id")))
                return "私密".equals(o.optString("visibility"));
        }
        return false;
    }

    private JSONArray ownPosts() {
        return storedMomentPosts("moments_posts");
    }

    private JSONObject momentsState() {
        try { return new JSONObject(prefs.getString("moments_state", "{}")); }
        catch (Exception e) { return new JSONObject(); }
    }

    private void saveMomentsState(JSONObject o) {
        prefs.edit().putString("moments_state", o.toString()).apply();
    }

    private void showMoments() { showMomentsOf(null); }

    /** 点赞/评论/新帖刷新时保持滚动位置，不闪回顶部。 */
    private void showMomentsPreservingScroll() {
        momentsRestoreY = momentsScrollView == null ? -1 : momentsScrollView.getScrollY();
        showMomentsOf(momentsFilter);
    }

    /** 朋友圈返回：从互动消息进来就回互动消息列表，否则按原路（资料页/发现页）。 */
    private void momentsBack() {
        if (momentsFromNotices) { momentsFromNotices = false; showMomentsNotices(); }
        else if (momentsFilter != null) showProfile();
        else showTab("discover");
    }

    private void showMomentsOf(Contact filter) {
        maybeCatMoments();
        momentsFilter = filter;
        screen = "moments";
        if (filter == null) markMomentsSeen();
        FrameLayout root = new FrameLayout(this);
        root.setBackground(pageBackgroundWhite());

        final LinearLayout[] topBarRef = new LinearLayout[1];
        ScrollView scroll = new ScrollView(this) {
            @Override
            protected void onScrollChanged(int l, int t, int oldl, int oldt) {
                super.onScrollChanged(l, t, oldl, oldt);
                if (topBarRef[0] != null) {
                    float alpha = Math.min(1f, Math.max(0f, (t - dp(240)) / (float) dp(60)));
                    topBarRef[0].setAlpha(alpha);
                    topBarRef[0].setVisibility(alpha > 0 ? View.VISIBLE : View.INVISIBLE);
                }
            }
        };
        scroll.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final float[] pullStartY = {-1};
        scroll.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN && scroll.getScrollY() == 0)
                pullStartY[0] = e.getRawY();
            else if (e.getAction() == MotionEvent.ACTION_UP && pullStartY[0] >= 0) {
                float dy = e.getRawY() - pullStartY[0];
                pullStartY[0] = -1;
                if (dy > dp(110) && scroll.getScrollY() == 0) {
                    toast("刷新好啦");
                    showMomentsOf(momentsFilter);
                    return true;
                }
            }
            return false;
        });
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        FrameLayout header = new FrameLayout(this);
        header.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(342)));
        ImageView coverImg = new ImageView(this);
        String coverUri = prefs.getString("moments_cover_uri", "");
        if (coverUri.isEmpty()) coverImg.setImageResource(R.drawable.moments_cover);
        else loadThumb(coverImg, coverUri, 1080);
        coverImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        coverImg.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(300)));
        coverImg.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try { startActivityForResult(intent, 1003); }
            catch (Exception e) { toast("相册打不开"); }
        });
        header.addView(coverImg);
        TextView back = tv("‹", 34, Color.WHITE, true);
        back.setGravity(Gravity.CENTER);
        back.setShadowLayer(6, 0, 2, Color.BLACK);
        FrameLayout.LayoutParams bkp = new FrameLayout.LayoutParams(dp(48), dp(48));
        bkp.gravity = Gravity.TOP | Gravity.START;
        bkp.topMargin = dp(8);
        back.setLayoutParams(bkp);
        back.setOnClickListener(v -> momentsBack());
        header.addView(back);
        ImageView camera = new ImageView(this);
        camera.setImageResource(R.drawable.icon_camera_white);
        camera.setPadding(dp(6), dp(6), dp(6), dp(6));
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(dp(46), dp(46));
        cp.gravity = Gravity.TOP | Gravity.END;
        cp.topMargin = dp(10); cp.rightMargin = dp(10);
        camera.setLayoutParams(cp);
        camera.setOnClickListener(v -> momentsCameraSheet());
        camera.setBackground(round(Color.argb(64, 0, 0, 0), 23));
        camera.setOnLongClickListener(v -> {
            composeSavedText = ""; composeImageUri = ""; composeVideoUri = ""; composeImages.clear();
            composeTextOnly = true;
            showCompose();
            return true;
        });
        header.addView(camera);
        // 互动消息入口（铃铛+未读红点）
        FrameLayout bellWrap = new FrameLayout(this);
        FrameLayout.LayoutParams bwp = new FrameLayout.LayoutParams(dp(46), dp(46));
        bwp.gravity = Gravity.TOP | Gravity.END;
        bwp.topMargin = dp(10); bwp.rightMargin = dp(62);
        bellWrap.setLayoutParams(bwp);
        ImageView bell = new ImageView(this);
        bell.setImageResource(R.drawable.icon_bell);
        // 顶部封面区：和右上角相机一致用白色图标，垫一层半透明深色圆保证浅色封面也看得清
        bell.setColorFilter(Color.WHITE);
        bell.setBackground(round(Color.argb(64, 0, 0, 0), 23));
        bell.setPadding(dp(7), dp(7), dp(7), dp(7));
        bellWrap.addView(bell);
        int unreadNotices = momentsUnreadCount();
        if (unreadNotices > 0) {
            TextView badge = tv(String.valueOf(unreadNotices), 10, Color.WHITE, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(round(Color.rgb(250, 81, 81), 9));
            FrameLayout.LayoutParams bp2 = new FrameLayout.LayoutParams(
                    unreadNotices > 9 ? dp(25) : dp(18), dp(18));
            bp2.gravity = Gravity.TOP | Gravity.END;
            badge.setLayoutParams(bp2);
            bellWrap.addView(badge);
        }
        bellWrap.setOnClickListener(v -> showMomentsNotices());
        header.addView(bellWrap);
        TextView myName = tv(momentsFilter == null ? "怡宝" : displayName(momentsFilter), 19, TEXT, true);
        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.gravity = Gravity.BOTTOM | Gravity.END;
        np.rightMargin = dp(96); np.bottomMargin = dp(24);
        myName.setLayoutParams(np);
        header.addView(myName);
        ImageView myAvatar = momentsFilter == null
                ? avatarView(R.drawable.avatar_yibao, 68) : avatarView(momentsFilter, 68);
        if (momentsFilter != null) {
            final Contact headerCat = momentsFilter;
            myName.setOnClickListener(v -> openProfileFromMoments(headerCat));
            myAvatar.setOnClickListener(v -> openProfileFromMoments(headerCat));
        }
        myAvatar.setBackgroundColor(cardColor());
        myAvatar.setPadding(dp(3), dp(3), dp(3), dp(3));
        FrameLayout.LayoutParams map = new FrameLayout.LayoutParams(dp(68), dp(68));
        map.gravity = Gravity.BOTTOM | Gravity.END;
        map.rightMargin = dp(16); map.bottomMargin = dp(8);
        myAvatar.setLayoutParams(map);
        header.addView(myAvatar);
        box.addView(header);

        if (momentsFilter == null) {
            // 怡宝自己的 + 所有小猫的，按时间混排
            java.util.List<Object[]> feed = new ArrayList<>();
            JSONArray own = ownPosts();
            for (int i = 0; i < own.length(); i++) {
                JSONObject o = own.optJSONObject(i);
                if (o != null) feed.add(new Object[]{o.optLong("ts", 0), null, o});
            }
            for (Contact c : visibleContacts())
                if (!isGroup(c)) for (String[] post : catPosts(c))
                    feed.add(new Object[]{Long.parseLong(post[5]), c, post});
            feed.sort((a, b) -> {
                int byTime = Long.compare((Long) b[0], (Long) a[0]);
                if (byTime != 0) return byTime;
                String ai = a[1] == null ? ((JSONObject) a[2]).optString("id")
                        : ((String[]) a[2])[0];
                String bi = b[1] == null ? ((JSONObject) b[2]).optString("id")
                        : ((String[]) b[2])[0];
                return ai.compareTo(bi);
            });
            // 懒加载：先渲染最近 30 条，点「加载更多」再追加，进朋友圈不一次性建全部帖子
            final int[] shown = {0};
            final Runnable[] renderMore = {null};
            renderMore[0] = () -> {
                int end = Math.min(feed.size(), shown[0] + 30);
                for (int fi = shown[0]; fi < end; fi++) {
                Object[] item = feed.get(fi);
                if (item[1] == null) {
                    JSONObject o = (JSONObject) item[2];
                    long ts = o.optLong("ts", 0);
                    StringBuilder ownImgs = new StringBuilder();
                    JSONArray oi = o.optJSONArray("images");
                    if (oi != null) for (int j = 0; j < oi.length(); j++) {
                        if (ownImgs.length() > 0) ownImgs.append("\n");
                        ownImgs.append(oi.optString(j, ""));
                    }
                    box.addView(momentPost(o.optString("id"), "yibao", ts, "怡宝", R.drawable.avatar_yibao,
                            o.optString("text"), o.optString("imageUri"), o.optString("videoUri"),
                            0, CatMoments.timeLabel(ts, System.currentTimeMillis()),
                            "", "", "", "", "", ownImgs.toString()));
                } else {
                    Contact c = (Contact) item[1];
                    String[] post = (String[]) item[2];
                    box.addView(momentPost(post[0], c.id, Long.parseLong(post[5]), displayName(c), c.avatar,
                            post[1], post[4], "", Integer.parseInt(post[2]), post[3],
                            post.length > 6 ? post[6] : "", post.length > 7 ? post[7] : "",
                            post.length > 8 ? post[8] : "", post.length > 9 ? post[9] : "",
                            post.length > 10 ? post[10] : "",
                            post.length > 11 ? post[11] : post[4]));
                }
                }
                shown[0] = end;
                if (shown[0] < feed.size()) {
                    TextView more = tv("加载更多", 14, GREY, false);
                    more.setGravity(Gravity.CENTER);
                    more.setPadding(0, dp(16), 0, dp(24));
                    more.setOnClickListener(v -> {
                        box.removeView(more);
                        renderMore[0].run();
                    });
                    box.addView(more);
                }
            };
            renderMore[0].run();
        } else {
            java.util.List<String[]> posts = catPosts(momentsFilter);
            if (posts.isEmpty()) {
                TextView empty = tv("它还没发过朋友圈，催催它嘛", 15, GREY, false);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(0, dp(40), 0, dp(40));
                box.addView(empty);
            }
            for (String[] post : posts)
                box.addView(momentPost(post[0], momentsFilter.id, Long.parseLong(post[5]), displayName(momentsFilter), momentsFilter.avatar,
                        post[1], post[4], "", Integer.parseInt(post[2]), post[3],
                        post.length > 6 ? post[6] : "", post.length > 7 ? post[7] : "",
                        post.length > 8 ? post[8] : "", post.length > 9 ? post[9] : "",
                        post.length > 10 ? post[10] : "",
                        post.length > 11 ? post[11] : post[4]));
        }

        scroll.addView(box);
        root.addView(scroll);
        LinearLayout momentsBar = new LinearLayout(this);
        momentsBar.setOrientation(LinearLayout.HORIZONTAL);
        momentsBar.setGravity(Gravity.CENTER_VERTICAL);
        if (glassTheme()) { momentsBar.setBackground(glassBar()); momentsBar.setElevation(dp(4)); } else momentsBar.setBackgroundColor(Color.rgb(247, 247, 247));
        momentsBar.setPadding(dp(8), dp(8), dp(12), dp(8));
        momentsBar.setAlpha(0f);
        momentsBar.setVisibility(View.INVISIBLE);
        TextView barBack = tv("‹", 30, TEXT, false);
        barBack.setGravity(Gravity.CENTER);
        barBack.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        barBack.setOnClickListener(v -> momentsBack());
        momentsBar.addView(barBack);
        TextView barTitle = tv("朋友圈", 17, TEXT, true);
        barTitle.setGravity(Gravity.CENTER);
        barTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        momentsBar.addView(barTitle);
        // 下滑后浮栏是浅色底，铃铛变黑色才看得清
        FrameLayout barBellWrap = new FrameLayout(this);
        barBellWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        ImageView barBell = new ImageView(this);
        barBell.setImageResource(R.drawable.icon_bell);
        barBell.setColorFilter(TEXT);
        barBell.setPadding(dp(7), dp(7), dp(7), dp(7));
        barBellWrap.addView(barBell);
        int barUnread = momentsUnreadCount();
        if (barUnread > 0) {
            TextView bb = tv(String.valueOf(barUnread), 10, Color.WHITE, true);
            bb.setGravity(Gravity.CENTER);
            bb.setBackground(round(Color.rgb(250, 81, 81), 9));
            FrameLayout.LayoutParams bbp = new FrameLayout.LayoutParams(
                    barUnread > 9 ? dp(25) : dp(18), dp(18));
            bbp.gravity = Gravity.TOP | Gravity.END;
            bb.setLayoutParams(bbp);
            barBellWrap.addView(bb);
        }
        barBellWrap.setOnClickListener(v -> showMomentsNotices());
        momentsBar.addView(barBellWrap);
        ImageView barCamera = new ImageView(this);
        barCamera.setImageResource(R.drawable.icon_camera_white);
        barCamera.setColorFilter(TEXT);
        barCamera.setPadding(dp(6), dp(6), dp(6), dp(6));
        barCamera.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        barCamera.setOnClickListener(v -> momentsCameraSheet());
        momentsBar.addView(barCamera);
        FrameLayout.LayoutParams barP = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        barP.gravity = Gravity.TOP;
        momentsBar.setLayoutParams(barP);
        topBarRef[0] = momentsBar;
        root.addView(momentsBar);
        setRoot(root);
        momentsScrollView = scroll;
        if (momentsFocusPostId != null) {
            final String fid = momentsFocusPostId;
            momentsFocusPostId = null;
            scroll.post(() -> {
                View target = box.findViewWithTag("momentpost:" + fid);
                if (target != null) {
                    scroll.scrollTo(0, Math.max(0, target.getTop() - dp(60)));
                    target.setBackgroundColor(Color.rgb(255, 243, 205));
                    target.postDelayed(() -> target.setBackgroundColor(Color.TRANSPARENT), 1500);
                }
            });
        } else if (momentsRestoreY >= 0) {
            final int y = momentsRestoreY;
            // 等内容布局完再滚（图片/评论高度定型后），避免被 clamp 回顶部
            scroll.post(() -> scroll.scrollTo(0, y));
            scroll.getViewTreeObserver().addOnGlobalLayoutListener(
                    new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                        @Override public void onGlobalLayout() {
                            scroll.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                            scroll.scrollTo(0, y);
                        }
                    });
        }
        momentsRestoreY = -1;
    }

    /** 从朋友圈点头像/名字进联系人主页；记下滚动位置，返回时直接回到原处。 */
    private void openProfileFromMoments(Contact c) {
        momentsRestoreY = momentsScrollView == null ? -1 : momentsScrollView.getScrollY();
        momentsReturnFilter = momentsFilter;
        profileFromMoments = true;
        current = c;
        showProfile();
    }

    /** 微信式视频卡：封面图（抓不到就深色底）+ 播放钮 + 标题 + 平台，点击跳原链接播放。 */
    private View videoShareCard(String title, String url, String coverUrl,
                                String platform, int widthDp) {
        FrameLayout card = new FrameLayout(this);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                dp(widthDp), dp(widthDp * 9 / 16));
        cp.topMargin = dp(10);
        card.setLayoutParams(cp);
        ImageView cover = new ImageView(this);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setBackgroundColor(Color.rgb(35, 35, 35));
        cover.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (coverUrl != null && coverUrl.startsWith("http")) loadUriImage(cover, coverUrl);
        card.addView(cover);
        TextView play = tv("▶", 20, Color.WHITE, true);
        play.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable pg =
                new android.graphics.drawable.GradientDrawable();
        pg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        pg.setColor(Color.argb(150, 0, 0, 0));
        play.setBackground(pg);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(48), dp(48),
                Gravity.CENTER);
        play.setLayoutParams(plp);
        card.addView(play);
        String label = (title == null || title.isEmpty() ? "视频" : title)
                + (platform == null || platform.isEmpty() ? "" : " · " + platform);
        TextView cap = tv(label, 13, Color.WHITE, false);
        cap.setMaxLines(1);
        cap.setEllipsize(android.text.TextUtils.TruncateAt.END);
        cap.setBackgroundColor(Color.argb(140, 0, 0, 0));
        cap.setPadding(dp(10), dp(5), dp(10), dp(5));
        FrameLayout.LayoutParams capLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM);
        cap.setLayoutParams(capLp);
        card.addView(cap);
        card.setOnClickListener(v -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
            catch (Exception e) { toast("这个视频打不开"); }
        });
        return card;
    }

    /** 微信九宫格：1 张大图、2/4 田字、3/5/6/7/8/9 三列，间距 4dp、圆角 4dp。 */
    private View momentImageGrid(java.util.List<String> imgs) {
        int n = Math.min(9, imgs.size());
        java.util.List<String> group = new ArrayList<>(imgs.subList(0, n));
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.topMargin = dp(10); grid.setLayoutParams(gp);
        int cols = CatMoments.momentGridCols(n);
        int cell = n == 1 ? 200 : 82;
        for (int r = 0; r * cols < n; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            if (r > 0) {
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.topMargin = dp(4); row.setLayoutParams(rp);
            }
            for (int cIdx = 0; cIdx < cols && r * cols + cIdx < n; cIdx++) {
                final int idx = r * cols + cIdx;
                ImageView img = new ImageView(this);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                img.setBackgroundColor(Color.rgb(238, 238, 238));
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(cell), dp(cell));
                if (cIdx > 0) ip.leftMargin = dp(4);
                img.setLayoutParams(ip);
                img.setOutlineProvider(new android.view.ViewOutlineProvider() {
                    @Override public void getOutline(View v, android.graphics.Outline o) {
                        o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(4));
                    }
                });
                img.setClipToOutline(true);
                loadThumb(img, group.get(idx));
                img.setOnClickListener(v -> showImageLightboxGroup(0, group, idx));
                row.addView(img);
            }
            grid.addView(row);
        }
        return grid;
    }

    private LinearLayout momentPost(String id, String authorId, long postTs, String name, int avatarRes, String text,
                                    String imageUri, String videoUri, int imageRes, String timeLabel) {
        return momentPost(id, authorId, postTs, name, avatarRes, text,
                imageUri, videoUri, imageRes, timeLabel, "", "", "", "", "");
    }

    private LinearLayout momentPost(String id, String authorId, long postTs, String name, int avatarRes, String text,
                                    String imageUri, String videoUri, int imageRes, String timeLabel,
                                    String storedLinkUrl, String storedLinkTitle,
                                    String linkKind, String coverUrl, String platform) {
        return momentPost(id, authorId, postTs, name, avatarRes, text, imageUri, videoUri,
                imageRes, timeLabel, storedLinkUrl, storedLinkTitle, linkKind, coverUrl,
                platform, imageUri);
    }

    private LinearLayout momentPost(String id, String authorId, long postTs, String name, int avatarRes, String text,
                                    String imageUri, String videoUri, int imageRes, String timeLabel,
                                    String storedLinkUrl, String storedLinkTitle,
                                    String linkKind, String coverUrl, String platform,
                                    String imagesJoined) {
        LinearLayout post = new LinearLayout(this);
        post.setOrientation(LinearLayout.HORIZONTAL);
        post.setPadding(dp(16), dp(16), dp(16), dp(16));
        if ("yibao".equals(authorId)) {
            post.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this)
                        .setMessage("删掉这条朋友圈？点赞评论和互动消息会一起清掉。")
                        .setNegativeButton("取消", null)
                        .setPositiveButton("删除", (d, w) -> deleteOwnMoment(id))
                        .show();
                return true;
            });
        }
        // 头像实时用联系人当前头像（她换过头像就显示新头像），不读帖子存的旧资源
        Contact author = contactById(authorId);
        ImageView postAvatar = author == null ? avatarView(avatarRes, 48) : avatarView(author, 48);
        // 朋友圈点头像进该联系人主页（和点名字一样），返回回原滚动位置
        if (author != null && !isGroup(author))
            postAvatar.setOnClickListener(v -> openProfileFromMoments(author));
        post.addView(postAvatar);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(12), 0, 0, 0);
        body.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView authorName = tv(name, 16, Color.rgb(70, 80, 95), true);
        if (author != null && !isGroup(author))
            authorName.setOnClickListener(v -> openProfileFromMoments(author));
        body.addView(authorName);
        if (!text.isEmpty()) {
            TextView t = tv(text, 16, TEXT, false);
            t.setPadding(0, dp(5), 0, 0);
            t.setLineSpacing(dp(3), 1f);
            body.addView(t);
        }
        {
            java.util.List<String> imgs = new ArrayList<>();
            if (imagesJoined != null && !imagesJoined.isEmpty())
                for (String u : imagesJoined.split("\n")) if (!u.isEmpty()) imgs.add(u);
            if (imgs.isEmpty() && !imageUri.isEmpty()) imgs.add(imageUri);
            if (imageRes != 0 && imgs.isEmpty()) {
                ImageView img = new ImageView(this);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(180), dp(180));
                ip.topMargin = dp(10); img.setLayoutParams(ip);
                img.setImageResource(imageRes);
                img.setOnClickListener(v -> showImageLightbox(imageRes, ""));
                body.addView(img);
            } else if (!imgs.isEmpty()) {
                body.addView(momentImageGrid(imgs));
            }
        }
        if (!videoUri.isEmpty()) {
            TextView v = tv("▶  视频", 15, TEXT, false);
            v.setBackground(round(Color.rgb(240, 240, 240), 8));
            v.setPadding(dp(14), dp(18), dp(14), dp(18));
            LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(dp(180), ViewGroup.LayoutParams.WRAP_CONTENT);
            vp.topMargin = dp(10);
            v.setLayoutParams(vp);
            v.setOnClickListener(view -> {
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setDataAndType(Uri.parse(videoUri), "video/*");
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try { startActivity(intent); } catch (Exception e) { toast("这个视频打不开"); }
            });
            body.addView(v);
        }
        String linkUrl = storedLinkUrl == null || storedLinkUrl.isEmpty()
                ? extractUrl(text) : storedLinkUrl;
        boolean videoPost = "video".equals(linkKind) || LinkShare.isVideoUrl(linkUrl);
        if (!linkUrl.isEmpty() && videoPost) {
            body.addView(videoShareCard(storedLinkTitle, linkUrl, coverUrl, platform, 230));
        } else if (!linkUrl.isEmpty()) {
            String linkLabel = storedLinkTitle == null || storedLinkTitle.isEmpty()
                    ? "🔗  " + linkUrl : "🔗  " + storedLinkTitle;
            TextView link = tv(linkLabel, 14, Color.rgb(70, 90, 120), false);
            link.setBackground(round(Color.rgb(240, 240, 240), 8));
            link.setPadding(dp(12), dp(12), dp(12), dp(12));
            link.setMaxLines(2);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(10);
            link.setLayoutParams(lp);
            link.setOnClickListener(v -> {
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(linkUrl))); }
                catch (Exception e) { toast("这个链接打不开"); }
            });
            body.addView(link);
        }
        JSONObject state = momentsState();
        JSONObject mine = state.optJSONObject(id);
        boolean liked = mine != null && mine.optBoolean("liked", false);
        JSONArray comments = mine == null ? null : mine.optJSONArray("comments");
        boolean privatePost = "yibao".equals(authorId) && isPrivateOwnPost(id);
        java.util.List<String> catLikeNames = privatePost
                ? new ArrayList<>() : catLikesFor(id, authorId, postTs);
        java.util.List<String[]> catComments = privatePost
                ? new ArrayList<>() : catCommentsFor(id, authorId, postTs, text);
        if (liked || !catLikeNames.isEmpty() || !catComments.isEmpty()
                || (comments != null && comments.length() > 0)) {
            LinearLayout likeBox = new LinearLayout(this);
            likeBox.setOrientation(LinearLayout.VERTICAL);
            likeBox.setBackground(glassTheme() ? glassDrawable(10, 185) : round(Color.rgb(247, 247, 247), 6));
            likeBox.setPadding(dp(10), dp(7), dp(10), dp(7));
            LinearLayout.LayoutParams lbp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lbp.topMargin = dp(10);
            likeBox.setLayoutParams(lbp);
            java.util.List<String> likeNames = new ArrayList<>();
            if (liked) likeNames.add("怡宝");
            likeNames.addAll(catLikeNames);
            if (!likeNames.isEmpty())
                likeBox.addView(tv("♡ " + String.join("、", likeNames), 14, Color.rgb(70, 80, 95), false));
            if (comments != null) {
                for (int i = 0; i < comments.length(); i++) {
                    // 新格式 {text,replyToName,imageUri}，旧格式纯字符串兼容
                    JSONObject co = comments.optJSONObject(i);
                    String ctext = co == null ? comments.optString(i) : co.optString("text");
                    String rname = co == null ? "" : co.optString("replyToName", "");
                    String cimg = co == null ? "" : co.optString("imageUri", "");
                    String label = (rname.isEmpty() ? "怡宝：" : "怡宝 回复" + rname + "：") + ctext;
                    likeBox.addView(commentRow(label, cimg, null));
                }
            }
            for (String[] cc : catComments) {
                String label = cc[2].isEmpty() ? cc[0] + "：" + cc[1]
                        : cc[0] + " 回复怡宝：" + cc[1];
                final String ccid = cc.length > 3 ? cc[3] : "";
                final String ccname = cc[0];
                // 点小猫的评论直接回复它
                likeBox.addView(commentRow(label, "", ccid.isEmpty() ? null
                        : v -> commentDialog(id, authorId, text, ccid, ccname)));
            }
            body.addView(likeBox);
        }
        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.setPadding(0, dp(10), 0, 0);
        TextView time = tv(privatePost ? timeLabel + " · 私密" : timeLabel, 13, GREY, false);
        time.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        foot.addView(time);
        if (privatePost) { // 私密帖没有赞/评论入口
            body.addView(foot);
            post.addView(body);
            LinearLayout wrap = new LinearLayout(this);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.setTag("momentpost:" + id);
            wrap.addView(post);
            View line = new View(this);
            line.setBackgroundColor(LINE);
            line.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 1));
            wrap.addView(line);
            return wrap;
        }
        TextView more = tv("··", 18, Color.rgb(70, 80, 95), true);
        more.setGravity(Gravity.CENTER);
        more.setBackground(glassTheme() ? glassDrawable(10, 185) : round(Color.rgb(247, 247, 247), 6));
        more.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(40)));
        more.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(this, v);
            menu.getMenu().add(liked ? "取消赞" : "赞");
            menu.getMenu().add("评论");
            menu.setOnMenuItemClickListener(item -> {
                if ("评论".contentEquals(item.getTitle())) commentDialog(id, authorId, text);
                else {
                    JSONObject st = momentsState();
                    JSONObject m = st.optJSONObject(id);
                    if (m == null) m = new JSONObject();
                    try { m.put("liked", !liked); st.put(id, m); } catch (Exception ignored) {}
                    saveMomentsState(st);
                    showMomentsPreservingScroll();
                }
                return true;
            });
            menu.show();
        });
        foot.addView(more);
        body.addView(foot);
        post.addView(body);

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setTag("momentpost:" + id);
        wrap.addView(post);
        View line = new View(this);
        line.setBackgroundColor(LINE);
        line.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1));
        wrap.addView(line);
        return wrap;
    }

    /** 评论一行：文字（可带图缩略图，点开大图）；点评论回复对方，长按复制/取消。 */
    private LinearLayout commentRow(String label, String imageUri, View.OnClickListener replyClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(2), 0, dp(2));
        if (!label.trim().endsWith("：") || (imageUri == null || imageUri.isEmpty()))
            row.addView(tv(label, 14, TEXT, false));
        else
            row.addView(tv(label.replaceAll("：$", ""), 14, TEXT, false));
        if (imageUri != null && !imageUri.isEmpty()) {
            ImageView thumb = new ImageView(this);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(110), dp(110));
            tp.topMargin = dp(4); tp.bottomMargin = dp(2);
            thumb.setLayoutParams(tp);
            loadThumb(thumb, imageUri, 300);
            thumb.setOnClickListener(v -> showImageLightbox(0, imageUri));
            row.addView(thumb);
        }
        if (replyClick != null) row.setOnClickListener(replyClick);
        row.setOnLongClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setItems(new String[]{"复制", "取消"}, (d, which) -> {
                        if (which == 0) {
                            ClipboardManager cm = (ClipboardManager)
                                    getSystemService(Context.CLIPBOARD_SERVICE);
                            if (cm != null) cm.setPrimaryClip(
                                    ClipData.newPlainText("comment", label));
                            toast("复制好啦");
                        }
                    }).show();
            return true;
        });
        return row;
    }

    /**
     * 小猫随机互赞：每帖按帖子 id 确定性抽 1-3 只其他小猫（不全点），
     * 按名次错开 2-75 分钟到期；到期后写入 moments_state 持久化，同一猫只点一次。
     * 怡宝自己的帖子同样适用（authorId=yibao，全部小猫都是候选）。
     */
    private java.util.List<String> catLikesFor(String postId, String authorId, long postTs) {
        java.util.List<Contact> candidates = new ArrayList<>();
        for (Contact c : visibleContacts())
            if (!c.id.equals(authorId) && !isGroup(c)
                    && !c.id.startsWith("group_")) candidates.add(c);
        candidates.sort((a, b) -> Integer.compare(
                (postId + "|" + a.id).hashCode(), (postId + "|" + b.id).hashCode()));
        int count = candidates.isEmpty() ? 0
                : 1 + (postId.hashCode() & Integer.MAX_VALUE) % Math.min(3, candidates.size());
        long now = System.currentTimeMillis();
        JSONObject st = momentsState();
        JSONObject m = st.optJSONObject(postId);
        JSONArray saved = m == null ? null : m.optJSONArray("catLikes");
        java.util.Set<String> likedIds = new java.util.HashSet<>();
        if (saved != null) for (int i = 0; i < saved.length(); i++) likedIds.add(saved.optString(i));
        boolean changed = false;
        java.util.List<Contact> newlyLiked = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Contact c = candidates.get(i);
            long delay = (i + 1) * (2 + ((postId + c.id).hashCode() & Integer.MAX_VALUE) % 24) * 60_000L;
            if (validMomentTs(postTs, now) && now >= postTs + delay && likedIds.add(c.id)) {
                changed = true;
                newlyLiked.add(c);
            }
        }
        if (changed) {
            try {
                if (m == null) m = new JSONObject();
                JSONArray arr = new JSONArray();
                for (String cid : likedIds) arr.put(cid);
                m.put("catLikes", arr);
                st.put(postId, m);
                saveMomentsState(st);
            } catch (Exception ignored) {}
        }
        if (!newlyLiked.isEmpty()
                && ("yibao".equals(authorId) || herParticipated(postId))) {
            String postText = postTextById(postId);
            for (Contact c : newlyLiked)
                addMomentNotice("like", c, postId, postText, "");
        }
        java.util.List<String> names = new ArrayList<>();
        for (Contact c : candidates) if (likedIds.contains(c.id)) names.add(displayName(c));
        return names;
    }

    // 小猫评论生成队列：串行跑，避免一屏帖子同时打模型
    private final java.util.ArrayDeque<Runnable> catCommentQueue = new java.util.ArrayDeque<>();
    private boolean catCommentWorkerRunning = false;
    private final java.util.Set<String> catCommentInFlight = new java.util.HashSet<>();

    private void enqueueCatComment(String key, Runnable job) {
        synchronized (catCommentQueue) {
            if (!catCommentInFlight.add(key)) return;
            catCommentQueue.add(() -> {
                try { job.run(); } finally {
                    synchronized (catCommentQueue) { catCommentInFlight.remove(key); }
                }
            });
            if (catCommentWorkerRunning) return;
            catCommentWorkerRunning = true;
        }
        new Thread(() -> {
            while (true) {
                Runnable r;
                synchronized (catCommentQueue) {
                    r = catCommentQueue.poll();
                    if (r == null) { catCommentWorkerRunning = false; return; }
                }
                try { r.run(); } catch (Exception ignored) {}
            }
        }).start();
    }

    private String themeForPost(String postId) {
        JSONArray dyn = catMomentPosts();
        for (int i = 0; i < dyn.length(); i++) {
            JSONObject o = dyn.optJSONObject(i);
            if (o != null && postId.equals(o.optString("id"))) return o.optString("theme", "");
        }
        return "";
    }

    /**
     * 小猫随机互相评论：每帖确定性抽 0-2 只其他小猫，错开 3-90 分钟到期；
     * 到期后串行生成（模型优先、本地池兜底）写入 moments_state.catComments 持久化，
     * 同一猫对同一帖只评一次。怡宝帖子同样适用；作者回复怡宝评论的待办也在这里到期生成。
     * 返回已生成的评论 [显示名, 正文, replyTo]。
     */
    private java.util.List<String[]> catCommentsFor(String postId, String authorId, long postTs, String postText) {
        long now = System.currentTimeMillis();
        JSONObject st = momentsState();
        JSONObject m = st.optJSONObject(postId);
        JSONArray saved = m == null ? null : m.optJSONArray("catComments");
        java.util.List<String[]> out = new ArrayList<>();
        java.util.Set<String> doneIds = new java.util.HashSet<>();
        if (saved != null) for (int i = 0; i < saved.length(); i++) {
            JSONObject o = saved.optJSONObject(i);
            if (o == null) continue;
            String cid = o.optString("cid");
            if (o.optString("replyTo", "").isEmpty()) doneIds.add(cid);
            Contact c = contactById(cid);
            out.add(new String[]{c == null ? cid : displayName(c),
                    o.optString("text"), o.optString("replyTo", ""), cid});
        }
        // 随机互评到期生成
        java.util.List<Contact> candidates = new ArrayList<>();
        for (Contact c : visibleContacts())
            if (!c.id.equals(authorId) && !isGroup(c)
                    && !c.id.startsWith("group_")) candidates.add(c);
        candidates.sort((a, b) -> Integer.compare(
                (postId + "|comment|" + a.id).hashCode(), (postId + "|comment|" + b.id).hashCode()));
        int count = CatMoments.commentCount(postId, candidates.size());
        for (int i = 0; i < count; i++) {
            Contact c = candidates.get(i);
            if (doneIds.contains(c.id)) continue;
            long delay = (i + 1) * (3 + ((postId + "|c|" + c.id).hashCode() & Integer.MAX_VALUE) % 28) * 60_000L;
            if (!validMomentTs(postTs, now) || now < postTs + delay) continue;
            enqueueCatComment(postId + "|" + c.id, () ->
                    generateCatComment(postId, authorId, postText, c, null));
        }
        // 作者回复怡宝评论的待办到期生成
        JSONArray pending = m == null ? null : m.optJSONArray("pendingAuthorReplies");
        if (pending != null) for (int i = 0; i < pending.length(); i++) {
            JSONObject o = pending.optJSONObject(i);
            if (o == null || now < o.optLong("due", Long.MAX_VALUE)) continue;
            Contact replier = contactById(o.optString("cid", authorId));
            if (replier == null) continue;
            String herComment = o.optString("comment", "");
            enqueueCatComment(postId + "|reply|" + o.optLong("due", 0), () ->
                    generateCatComment(postId, authorId, postText, replier, herComment));
        }
        return out;
    }

    /** 生成一条小猫评论并持久化；replyTo 非空表示作者回复怡宝的评论。 */
    private void generateCatComment(String postId, String authorId, String postText,
                                    Contact commenter, String replyTo) {
        String theme = themeForPost(postId);
        String text = null;
        // 念念在朋友圈的回复也抽牌：牌意定语气基调，化进回复里不报牌名
        boolean commenterNiannian = CatPersona.isNiannian(commenter.id, commenter.name,
                commenter.persona, ownExtra(commenter));
        String[] tarot = commenterNiannian
                ? CatPersona.tarotMomentDraw(new Random()) : null;
        String tarotNote = tarot == null ? null : tarot[0];
        String tarotMood = tarot == null ? null : tarot[1];
        // 已有评论：新评论不能和别人说的雷同（角度可撞，措辞不能一样）
        java.util.List<String> existingComments = new ArrayList<>();
        try {
            JSONObject m0 = momentsState().optJSONObject(postId);
            JSONArray arr0 = m0 == null ? null : m0.optJSONArray("catComments");
            if (arr0 != null) for (int i = 0; i < arr0.length(); i++) {
                JSONObject o0 = arr0.optJSONObject(i);
                if (o0 != null) existingComments.add(o0.optString("text", ""));
            }
        } catch (Exception ignored) {}
        if (hasApi(commenter)) {
            String persona = personaFor(commenter); // 人设+补充+长期记忆+口吻+一致性
            Contact author = contactById(authorId);
            String authorName = author == null ? "怡宝" : displayName(author);
            boolean authorIsYibao = "yibao".equals(authorId);
            for (int attempt = 0; attempt < 3 && text == null; attempt++) {
                try {
                    JSONArray h = new JSONArray();
                    JSONObject msg = new JSONObject();
                    msg.put("role", "user");
                    msg.put("content", CatMoments.commentPrompt(authorName,
                            displayName(commenter), theme, postText, replyTo, tarotNote)
                            + (attempt == 0 ? "" : "上一稿围着怡宝转被退回，"
                                    + "这稿自然接作者的话，不要提怡宝、不要喊话。"));
                    h.put(msg);
                    String out = cleanFor(commenter, chatAny(commenter, persona, h));
                    if (out == null || out.length() > 120) continue;
                    boolean homogeneous = CatPersona.momentHomogeneous(out,
                            existingComments, null, null);
                    if (!homogeneous && !CatPersona.commentCueSuspect(
                            out, authorIsYibao, replyTo != null)) {
                        text = out;
                    } else if (attempt == 2 && !homogeneous) {
                        boolean nn = CatPersona.isNiannian(commenter.id, commenter.name,
                                commenter.persona, ownExtra(commenter));
                        String stripped = CatPersona.stripCueClauses(out, nn);
                        if (!stripped.isEmpty() && !CatPersona.commentCueSuspect(
                                stripped, authorIsYibao, replyTo != null)) text = stripped;
                    }
                } catch (Exception ignored) { break; }
            }
        }
        if (text == null) {
            Random rnd = new Random((postId + commenter.id + (replyTo == null ? "" : replyTo)).hashCode());
            Contact authorC = contactById(authorId);
            String authorNm = authorC == null ? "怡宝" : displayName(authorC);
            boolean authorIsYibaoLocal = "yibao".equals(authorId);
            for (int attempt = 0; attempt < 6; attempt++) {
                Random r2 = new Random(rnd.nextLong());
                text = replyTo != null
                        ? CatMoments.localAuthorReplyTarot(commenter.id, commenter.name,
                                commenter.persona, ownExtra(commenter), r2, tarotMood)
                        : CatMoments.localCommentTarot(commenter.id, commenter.name,
                                commenter.persona, ownExtra(commenter),
                                authorNm, theme, postText, r2, tarotMood);
                // 本地池（含塔罗池）也过 cue 守卫，不过就重抽
                if (!CatPersona.momentHomogeneous(text, existingComments, null, null)
                        && !CatPersona.commentCueSuspect(text, authorIsYibaoLocal,
                                replyTo != null))
                    break;
                text = null;
            }
            if (text == null) text = "这条不错，点个赞";
        }
        boolean addedComment = false;
        synchronized (catCommentQueue) {
            JSONObject st = momentsState();
            JSONObject m = st.optJSONObject(postId);
            if (m == null) m = new JSONObject();
            JSONArray arr = m.optJSONArray("catComments");
            if (arr == null) arr = new JSONArray();
            // 去重：同一猫普通评论只一条；作者回复按待办消费
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && commenter.id.equals(o.optString("cid"))
                        && (replyTo == null) == o.optString("replyTo", "").isEmpty()
                        && replyTo == null) return;
            }
            try {
                JSONObject o = new JSONObject();
                o.put("cid", commenter.id); o.put("text", text);
                o.put("replyTo", replyTo == null ? "" : "怡宝");
                o.put("ts", System.currentTimeMillis());
                arr.put(o);
                m.put("catComments", arr);
                if (replyTo != null) {
                    JSONArray pending = m.optJSONArray("pendingAuthorReplies");
                    JSONArray kept = new JSONArray();
                    boolean consumed = false;
                    if (pending != null) for (int i = 0; i < pending.length(); i++) {
                        JSONObject po = pending.optJSONObject(i);
                        if (!consumed && po != null && replyTo.equals(po.optString("comment"))
                                && System.currentTimeMillis() >= po.optLong("due", Long.MAX_VALUE)) {
                            consumed = true; continue;
                        }
                        if (po != null) kept.put(po);
                    }
                    m.put("pendingAuthorReplies", kept);
                }
                st.put(postId, m);
                addedComment = true;
            } catch (Exception ignored) {}
            saveMomentsState(st);
        }
        if (addedComment && (replyTo != null || "yibao".equals(authorId)
                || herParticipated(postId)))
            addMomentNotice(replyTo != null ? "reply" : "comment", commenter, postId, postText, text);
        runOnUiThread(() -> { if ("moments".equals(screen)) showMomentsPreservingScroll(); });
    }


    // ---------- 朋友圈互动消息 ----------
    private JSONArray momentNotices() {
        try { return new JSONArray(prefs.getString("moments_notices", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    /** 最新一条小猫动态帖的时间（种子帖不算；缺失/未来时间不污染未读水位）。 */
    private long latestCatMomentTs() {
        long latest = 0;
        long now = System.currentTimeMillis();
        JSONArray dyn = catMomentPosts();
        for (int i = 0; i < dyn.length(); i++) {
            JSONObject o = dyn.optJSONObject(i);
            if (o == null) continue;
            long ts = o.optLong("ts", 0);
            if (validMomentTs(ts, now)) latest = Math.max(latest, ts);
        }
        return latest;
    }

    /** 有没有她还没看过的小猫新帖。旧版布尔标记迁移成时间水位，避免无中生有亮红点。 */
    private boolean momentsNewPostsUnread() {
        if (prefs == null) return false;
        long latest = latestCatMomentTs();
        if (!prefs.contains("moments_seen_ts")) {
            boolean legacyNew = prefs.getBoolean("moments_new", false);
            // 旧标记说有新帖就保留一次真实未读；没标记就把存量帖子都算看过
            prefs.edit().putLong("moments_seen_ts", legacyNew ? 0 : latest).apply();
            return legacyNew && latest > 0;
        }
        long seen = prefs.getLong("moments_seen_ts", 0);
        // 旧版可能把未来时间写进水位，导致之后的新帖全被算已读；发现就修回最新有效帖。
        if (seen > System.currentTimeMillis() + 5 * 60_000L) {
            prefs.edit().putLong("moments_seen_ts", latest).apply();
            seen = latest;
        }
        return latest > seen;
    }

    /** 发现红点只对应真实未读：没看过的新帖，或没读的互动消息。 */
    private boolean momentsHasUnread() {
        return momentsNewPostsUnread() || momentsUnreadCount() > 0;
    }

    /** 进了朋友圈就算看过：新帖水位抬到最新，互动消息一并已读，发现红点清零。 */
    private void markMomentsSeen() {
        long seen = latestCatMomentTs();
        prefs.edit().putLong("moments_seen_ts", seen)
                .putBoolean("moments_new", false).apply();
        JSONArray arr = momentNotices();
        boolean changed = false;
        try {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && !o.optBoolean("read", false)) {
                    o.put("read", true);
                    changed = true;
                }
            }
        } catch (Exception ignored) {}
        if (changed) prefs.edit().putString("moments_notices", arr.toString()).apply();
    }

    private int momentsUnreadCount() {
        if (prefs == null) return 0;
        JSONArray arr = momentNotices();
        int n = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && !o.optBoolean("read", false)
                    && !isPrivateOwnPost(o.optString("postId"))) n++;
        }
        return n;
    }

    /** 怡宝是否参与过这条帖子（点过赞或评论过）。 */
    private boolean herParticipated(String postId) {
        JSONObject m = momentsState().optJSONObject(postId);
        if (m == null) return false;
        if (m.optBoolean("liked", false)) return true;
        JSONArray comments = m.optJSONArray("comments");
        return comments != null && comments.length() > 0;
    }

    private String postTextById(String postId) {
        JSONArray own = ownPosts();
        for (int i = 0; i < own.length(); i++) {
            JSONObject o = own.optJSONObject(i);
            if (o != null && postId.equals(o.optString("id"))) return o.optString("text");
        }
        JSONArray dyn = catMomentPosts();
        for (int i = 0; i < dyn.length(); i++) {
            JSONObject o = dyn.optJSONObject(i);
            if (o != null && postId.equals(o.optString("id"))) return o.optString("text");
        }
        for (Contact c : visibleContacts())
            for (String[] post : catPosts(c))
                if (postId.equals(post[0])) return post[1];
        return "";
    }

    /** 记一条互动消息（去重、只留最近100条）；不在朋友圈页时顺带系统通知，节制不刷屏。 */
    private void addMomentNotice(String kind, Contact from, String postId,
                                 String postText, String commentText) {
        String nid = kind + "|" + postId + "|" + from.id + "|"
                + (commentText == null ? "" : commentText).hashCode();
        JSONArray arr = momentNotices();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && nid.equals(o.optString("id"))) return;
        }
        try {
            JSONObject o = new JSONObject();
            o.put("id", nid); o.put("kind", kind); o.put("cid", from.id);
            o.put("postId", postId);
            o.put("postText", postText == null ? "" : postText);
            o.put("commentText", commentText == null ? "" : commentText);
            o.put("ts", System.currentTimeMillis());
            // 点赞/评论是在她打开朋友圈渲染时才补生成的，她正看着就直接算已读，
            // 不然会出现发现红点亮了、通知栏却没新消息的假未读
            boolean viewing = appForeground
                    && ("moments".equals(screen) || "momentsnotices".equals(screen));
            o.put("read", viewing);
            arr.put(o);
            while (arr.length() > 100) arr.remove(0);
            prefs.edit().putString("moments_notices", arr.toString()).apply();
        } catch (Exception ignored) { return; }
        if (!(appForeground && ("moments".equals(screen)
                || "momentsnotices".equals(screen))))
            notifyMoment(from, kind, commentText);
    }

    private void notifyMoment(Contact from, String kind, String commentText) {
        try {
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                android.app.NotificationChannel ch = new android.app.NotificationChannel(
                        "niannian_msg", "念念消息", android.app.NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            intent.putExtra("open_moments_notices", true);
            android.app.PendingIntent pi = android.app.PendingIntent.getActivity(this, 7301, intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
                            | android.app.PendingIntent.FLAG_IMMUTABLE);
            String body = "like".equals(kind) ? "赞了你的朋友圈"
                    : "reply".equals(kind) ? "回复了你的评论：" + commentText
                    : "评论了朋友圈：" + commentText;
            if (body.length() > 60) body = body.substring(0, 60) + "…";
            android.app.Notification.Builder b = android.os.Build.VERSION.SDK_INT >= 26
                    ? new android.app.Notification.Builder(this, "niannian_msg")
                    : new android.app.Notification.Builder(this);
            b.setSmallIcon(android.R.drawable.sym_action_chat)
                    .setContentTitle(displayName(from) + " · 朋友圈互动")
                    .setContentText(body)
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            nm.notify(7301, b.build());
        } catch (Exception ignored) {}
    }

    private void showMomentsNotices() {
        screen = "momentsnotices";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackgroundWhite());
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        if (glassTheme()) bar.setBackground(glassBar()); else bar.setBackgroundColor(Color.rgb(247, 247, 247));
        bar.setPadding(dp(8), dp(8), dp(12), dp(8));
        TextView back = tv("‹", 30, TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        back.setOnClickListener(v -> showMoments());
        bar.addView(back);
        TextView title = tv("互动消息", 17, TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(title);
        TextView allRead = tv("全部已读", 14, Color.rgb(70, 80, 95), false);
        allRead.setPadding(dp(8), dp(8), dp(4), dp(8));
        allRead.setOnClickListener(v -> {
            JSONArray arr = momentNotices();
            try {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null) o.put("read", true);
                }
                prefs.edit().putString("moments_notices", arr.toString()).apply();
            } catch (Exception ignored) {}
            showMomentsNotices();
        });
        bar.addView(allRead);
        root.addView(bar);
        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        JSONArray arr = momentNotices();
        if (arr.length() == 0) {
            TextView empty = tv("还没有互动消息，小猫点赞评论了会出现在这里", 15, GREY, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(24), dp(60), dp(24), dp(60));
            box.addView(empty);
        }
        for (int i = arr.length() - 1; i >= 0; i--) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Contact from = contactById(o.optString("cid"));
            boolean read = o.optBoolean("read", false);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundColor(read ? cardColor() : Color.rgb(255, 248, 230));
            row.setPadding(dp(16), dp(12), dp(16), dp(12));
            row.addView(from == null ? avatarView(R.drawable.avatar_niannian, 44)
                    : avatarView(from, 44));
            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            mid.setPadding(dp(12), 0, dp(8), 0);
            mid.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            String kind = o.optString("kind");
            String action = "like".equals(kind) ? "赞了你的朋友圈"
                    : "reply".equals(kind) ? "回复了你的评论"
                    : "评论了你参与的朋友圈";
            mid.addView(tv((from == null ? o.optString("cid") : displayName(from)) + " " + action,
                    15, TEXT, !read));
            String commentText = o.optString("commentText");
            if (!commentText.isEmpty()) {
                TextView ct = tv(commentText, 14, TEXT, false);
                ct.setPadding(0, dp(3), 0, 0);
                mid.addView(ct);
            }
            String postText = o.optString("postText");
            if (!postText.isEmpty()) {
                TextView pt = tv("原帖：" + postText, 13, GREY, false);
                pt.setSingleLine(true);
                pt.setPadding(0, dp(3), 0, 0);
                mid.addView(pt);
            }
            row.addView(mid);
            row.addView(tv(CatMoments.timeLabel(o.optLong("ts", 0), System.currentTimeMillis()),
                    12, GREY, false));
            if (!read) {
                TextView dot = tv("", 6, TEXT, false);
                dot.setBackground(round(Color.rgb(250, 81, 81), 5));
                LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(dp(9), dp(9));
                dp2.leftMargin = dp(6);
                dot.setLayoutParams(dp2);
                row.addView(dot);
            }
            final String nid = o.optString("id");
            final String postId = o.optString("postId");
            row.setOnClickListener(v -> {
                JSONArray a2 = momentNotices();
                try {
                    for (int j = 0; j < a2.length(); j++) {
                        JSONObject oo = a2.optJSONObject(j);
                        if (oo != null && nid.equals(oo.optString("id"))) oo.put("read", true);
                    }
                    prefs.edit().putString("moments_notices", a2.toString()).apply();
                } catch (Exception ignored) {}
                momentsFocusPostId = postId;
                momentsFromNotices = true;
                showMoments();
            });
            box.addView(row);
            View line = new View(this);
            line.setBackgroundColor(LINE);
            line.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 1));
            box.addView(line);
        }
        scroll.addView(box);
        root.addView(scroll);
        setRoot(root);
        // 进了互动列表就算读过：本次还高亮显示新消息，离开后红点清零
        JSONArray all = momentNotices();
        boolean changed = false;
        try {
            for (int i = 0; i < all.length(); i++) {
                JSONObject o = all.optJSONObject(i);
                if (o != null && !o.optBoolean("read", false)) {
                    o.put("read", true);
                    changed = true;
                }
            }
        } catch (Exception ignored) {}
        if (changed) prefs.edit().putString("moments_notices", all.toString()).apply();
    }

    private void commentDialog(String postId, String authorId, String postText) {
        commentDialog(postId, authorId, postText, "", "");
    }

    /** 评论/回复评论：可带一张图片。replyToId 非空表示回复某只小猫的评论。 */
    private void commentDialog(String postId, String authorId, String postText,
                               String replyToId, String replyToName) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        EditText edit = new EditText(this);
        edit.setHint(replyToName == null || replyToName.isEmpty()
                ? "评论" : "回复 " + replyToName);
        if (postId.equals(commentPickPostId) && !commentPickDraft.isEmpty())
            edit.setText(commentPickDraft);
        box.addView(edit);
        final String[] pickedImage = {postId.equals(commentPickPostId)
                ? commentPickImageUri : ""};
        ImageView preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(110), dp(110));
        pp.topMargin = dp(8);
        preview.setLayoutParams(pp);
        if (!pickedImage[0].isEmpty()) {
            preview.setImageURI(Uri.parse(pickedImage[0]));
            box.addView(preview);
        }
        TextView pickBtn = tv(pickedImage[0].isEmpty() ? "🖼 选图片" : "🖼 换图片", 15,
                Color.rgb(70, 80, 95), false);
        pickBtn.setPadding(0, dp(10), 0, dp(4));
        box.addView(pickBtn);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(replyToName == null || replyToName.isEmpty()
                        ? "评论" : "回复 " + replyToName)
                .setView(box)
                .setNegativeButton("取消", (d, w) -> clearCommentPick())
                .setPositiveButton("发送", (d, w) -> {
                    String text = edit.getText().toString().trim();
                    if (text.isEmpty() && pickedImage[0].isEmpty()) return;
                    JSONObject st = momentsState();
                    JSONObject m = st.optJSONObject(postId);
                    if (m == null) m = new JSONObject();
                    JSONArray comments = m.optJSONArray("comments");
                    if (comments == null) comments = new JSONArray();
                    try {
                        JSONObject co = new JSONObject();
                        co.put("text", text);
                        co.put("replyToId", replyToId == null ? "" : replyToId);
                        co.put("replyToName", replyToName == null ? "" : replyToName);
                        co.put("imageUri", pickedImage[0]);
                        co.put("ts", System.currentTimeMillis());
                        comments.put(co);
                        m.put("comments", comments);
                        // 被回复的小猫（或作者小猫）随机回一句（约65%），1-6分钟后出现
                        String replierId = replyToId != null && !replyToId.isEmpty()
                                ? replyToId : authorId;
                        if (!"yibao".equals(replierId) && contactById(replierId) != null
                                && new Random().nextInt(100) < 65) {
                            JSONArray pending = m.optJSONArray("pendingAuthorReplies");
                            if (pending == null) pending = new JSONArray();
                            JSONObject po = new JSONObject();
                            po.put("comment", text.isEmpty() ? "[图片]" : text);
                            po.put("cid", replierId);
                            po.put("due", System.currentTimeMillis()
                                    + (1 + new Random().nextInt(6)) * 60_000L);
                            pending.put(po);
                            m.put("pendingAuthorReplies", pending);
                        }
                        st.put(postId, m);
                    } catch (Exception ignored) {}
                    saveMomentsState(st);
                    clearCommentPick();
                    showMomentsPreservingScroll();
                })
                .create();
        pickBtn.setOnClickListener(v -> {
            commentPickPostId = postId;
            commentPickAuthorId = authorId;
            commentPickPostText = postText == null ? "" : postText;
            commentPickReplyToId = replyToId == null ? "" : replyToId;
            commentPickReplyToName = replyToName == null ? "" : replyToName;
            commentPickDraft = edit.getText().toString();
            dialog.dismiss();
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try { startActivityForResult(intent, 1014); }
            catch (Exception e) { toast("相册打不开"); }
        });
        dialog.show();
    }

    private void clearCommentPick() {
        commentPickPostId = null; commentPickAuthorId = null;
        commentPickPostText = ""; commentPickReplyToId = "";
        commentPickReplyToName = ""; commentPickDraft = ""; commentPickImageUri = "";
    }

    private void momentsCameraSheet() {
        new AlertDialog.Builder(this)
                .setItems(new String[]{"拍照片", "拍视频", "从手机相册选择", "取消"}, (d, which) -> {
                    composeSavedText = "";
                    composeTextOnly = false;
                    if (which == 0) launchMomentCapture("photo");
                    else if (which == 1) launchMomentCapture("video");
                    else if (which == 2) pickFromAlbum();
                })
                .show();
    }

    /** 朋友圈拍摄写全尺寸文件（走 fileprovider 授权），不再只有缩略图、也能拍视频。 */
    private void launchMomentCapture(String kind) {
        try {
            java.io.File dir = new java.io.File(getFilesDir(), "chat_media");
            if (!dir.exists()) dir.mkdirs();
            boolean photo = "photo".equals(kind);
            java.io.File f = new java.io.File(dir, (photo ? "moment_photo_" : "moment_video_")
                    + System.currentTimeMillis() + (photo ? ".jpg" : ".mp4"));
            prefs.edit().putString("moment_capture_path", f.getAbsolutePath())
                    .putString("moment_capture_kind", kind).apply();
            Uri uri = Uri.parse("content://com.yibao.niannian.fileprovider/chat_media/"
                    + Uri.encode(f.getName()));
            Intent intent = new Intent(photo ? MediaStore.ACTION_IMAGE_CAPTURE
                    : MediaStore.ACTION_VIDEO_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_OUTPUT, uri);
            if (!photo) {
                intent.putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 1);
                intent.putExtra(MediaStore.EXTRA_DURATION_LIMIT, 180);
            }
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            intent.setClipData(ClipData.newRawUri("capture", uri));
            java.util.List<android.content.pm.ResolveInfo> apps = getPackageManager()
                    .queryIntentActivities(intent,
                            android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if (apps.isEmpty()) { toast("这台手机没有可用的相机"); return; }
            for (android.content.pm.ResolveInfo ri : apps) {
                try {
                    grantUriPermission(ri.activityInfo.packageName, uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                } catch (Exception ignored) {}
            }
            startActivityForResult(intent, photo ? 1015 : 1016);
        } catch (Exception e) {
            toast("相机打不开");
        }
    }

    private void pickFromAlbum() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"image/*", "video/*"});
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(intent, 1001); }
        catch (Exception e) { toast("相册打不开"); }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 1012 || requestCode == 1013) {
            restorePendingCapture();
            java.io.File f = new java.io.File(pendingCapturePath);
            if (resultCode == RESULT_OK && (!f.exists() || f.length() == 0)
                    && data != null && data.getData() != null) {
                // 个别相机不认 EXTRA_OUTPUT、只回一个 uri，把文件拷进私有目录
                try (java.io.InputStream in =
                             getContentResolver().openInputStream(data.getData());
                     java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while (in != null && (n = in.read(buf)) > 0) out.write(buf, 0, n);
                } catch (Exception ignored) {}
            }
            if (resultCode == RESULT_OK && f.exists() && f.length() > 0) {
                prepareCapturePreview();
            } else {
                Contact c = contactById(pendingCaptureContactId);
                if (c == null) c = current;
                clearPendingCapture(true);
                toast("没拍成，下次再拍嘛");
                if (c != null) openChat(c); else showList();
            }
            return;
        }
        if (requestCode == 1015 || requestCode == 1016) {
            String path = prefs.getString("moment_capture_path", "");
            String kind = prefs.getString("moment_capture_kind", "photo");
            java.io.File f = new java.io.File(path);
            if (resultCode == RESULT_OK && (!f.exists() || f.length() == 0)
                    && data != null && data.getData() != null) {
                try (java.io.InputStream in =
                             getContentResolver().openInputStream(data.getData());
                     java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while (in != null && (n = in.read(buf)) > 0) out.write(buf, 0, n);
                } catch (Exception ignored) {}
            }
            if (resultCode == RESULT_OK && f.exists() && f.length() > 0) {
                if ("video".equals(kind)) {
                    composeVideoUri = Uri.fromFile(f).toString();
                    composeImageUri = ""; composeImages.clear();
                } else {
                    if (composeImages.size() < 9) composeImages.add(Uri.fromFile(f).toString());
                    composeImageUri = composeImages.isEmpty() ? "" : composeImages.get(0);
                    composeVideoUri = "";
                }
                composeTextOnly = false;
                showCompose();
            } else {
                if (f.exists() && f.length() == 0) f.delete();
                toast("没拍成，下次再拍嘛");
                showMoments();
            }
            return;
        }
        if (requestCode == 1014) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                Uri uri = data.getData();
                try {
                    getContentResolver().takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) {}
                commentPickImageUri = uri.toString();
            }
            if (commentPickPostId != null)
                commentDialog(commentPickPostId, commentPickAuthorId, commentPickPostText,
                        commentPickReplyToId, commentPickReplyToName);
            return;
        }
        if (resultCode != RESULT_OK || data == null) {
            if (composeActive) showCompose();
            else if ("moments".equals(screen)) showMoments();
            else if ("todo".equals(screen)) showTodo();
            return;
        }
        if (requestCode == 1010 && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            tdPendingShot = uri.toString();
            showTodo();
            return;
        }
        if (requestCode == 1011) {
            java.util.List<Uri> uris = new ArrayList<>();
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++)
                    uris.add(data.getClipData().getItemAt(i).getUri());
            } else if (data.getData() != null) uris.add(data.getData());
            JSONArray arr = tdDiary();
            String date = tdDiaryDate == null ? tdToday() : tdDiaryDate;
            JSONObject entry = tdDiaryOn(arr, date);
            if (entry == null) {
                entry = new JSONObject();
                try {
                    entry.put("date", date); entry.put("mood", "");
                    entry.put("content", ""); entry.put("schedule", "");
                    entry.put("ielts_note", ""); entry.put("media", new JSONArray());
                } catch (Exception ignored) {}
                arr.put(entry);
            }
            JSONArray media = entry.optJSONArray("media");
            if (media == null) media = new JSONArray();
            for (Uri uri : uris) {
                try {
                    getContentResolver().takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) {}
                media.put(uri.toString());
            }
            try { entry.put("media", media); } catch (Exception ignored) {}
            tdSave("td_diary", arr);
            showTodo();
            return;
        }
        if (requestCode == 1008 && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            if (current != null)
                prefs.edit().putString("avatar_uri_" + current.id, uri.toString()).apply();
            toast("头像换好啦");
            showProfile();
        } else if (requestCode == 1007 && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            sendImageEmoji(current, uri.toString());
        } else if (requestCode == 1006 && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            try {
                JSONArray arr = new JSONArray(prefs.getString("custom_emojis", "[]"));
                arr.put(uri.toString());
                prefs.edit().putString("custom_emojis", arr.toString()).apply();
            } catch (Exception ignored) {}
            toast("表情导入好啦");
            emojiPanelOpen = true;
            openChat(current);
        } else if ((requestCode == 1004 || requestCode == 1005) && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            if (requestCode == 1004) {
                prefs.edit().putString("chat_bg_" + current.id, uri.toString()).apply();
                toast("聊天背景换好啦");
                showChatInfo();
            } else {
                prefs.edit().putString("remark_photo_" + current.id, uri.toString()).apply();
                showRemark();
            }
        } else if (requestCode == 1003 && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            prefs.edit().putString("moments_cover_uri", uri.toString()).apply();
            toast("背景图换好啦");
            showMoments();
        } else if (requestCode == 1001) {
            java.util.List<Uri> picked = new ArrayList<>();
            if (data.getClipData() != null)
                for (int i = 0; i < data.getClipData().getItemCount(); i++)
                    picked.add(data.getClipData().getItemAt(i).getUri());
            else if (data.getData() != null) picked.add(data.getData());
            boolean trimmed = false;
            for (Uri uri : picked) {
                try {
                    getContentResolver().takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) {}
                String type = getContentResolver().getType(uri);
                if (type != null && type.startsWith("video")) {
                    if (picked.size() == 1) {
                        composeVideoUri = uri.toString();
                        composeImages.clear(); composeImageUri = "";
                    }
                } else if (!composeImages.contains(uri.toString())) {
                    if (composeImages.size() >= 9) trimmed = true;
                    else composeImages.add(uri.toString());
                }
            }
            if (!composeImages.isEmpty()) {
                composeVideoUri = "";
                composeImageUri = composeImages.get(0);
            }
            if (trimmed) toast("最多选 9 张哦");
            showCompose();
        } else if (requestCode == 1002 && data.getExtras() != null) {
            Bitmap bmp = (Bitmap) data.getExtras().get("data");
            if (bmp != null) {
                try {
                    File f = new File(getFilesDir(), "moment_" + System.currentTimeMillis() + ".png");
                    try (FileOutputStream fos = new FileOutputStream(f)) {
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
                    }
                    composeImageUri = Uri.fromFile(f).toString();
                    composeVideoUri = "";
                } catch (Exception ignored) {}
            }
            showCompose();
        }
    }

    private void showCompose() {
        screen = "compose";
        composeActive = true;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackgroundWhite());

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(12), dp(16), dp(12));
        TextView cancel = tv("取消", 16, TEXT, false);
        cancel.setOnClickListener(v -> { composeActive = false; showMoments(); });
        bar.addView(cancel);
        TextView title = tv(composeTextOnly ? "发表文字" : "发表", 17, TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(title);
        TextView publish = tv("发表", 15, Color.WHITE, true);
        publish.setGravity(Gravity.CENTER);
        publish.setBackground(round(GREEN, 6));
        publish.setLayoutParams(new LinearLayout.LayoutParams(dp(62), dp(36)));
        bar.addView(publish);
        root.addView(bar);

        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(20));

        EditText edit = new EditText(this);
        edit.setHint("这一刻的想法...（也可以粘贴链接）");
        edit.setText(composeSavedText);
        edit.setTextSize(17);
        edit.setBackgroundColor(Color.TRANSPARENT);
        edit.setGravity(Gravity.TOP);
        edit.setMinLines(4);
        box.addView(edit);

        if (!composeImages.isEmpty()) {
            // 微信式多图预览：九宫格、✕ 删除、◀▶ 调顺序、＋ 继续选（最多9张）
            TextView cnt = tv("已选 " + composeImages.size() + "/9 张 · 点＋继续选，箭头调顺序",
                    13, GREY, false);
            cnt.setPadding(0, dp(8), 0, dp(6));
            box.addView(cnt);
            int cols = 3, cell = 96;
            int tiles = composeImages.size() + (composeImages.size() < 9 ? 1 : 0);
            for (int r = 0; r * cols < tiles; r++) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                if (r > 0) {
                    LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    rp.topMargin = dp(6); row.setLayoutParams(rp);
                }
                for (int cIdx = 0; cIdx < cols && r * cols + cIdx < tiles; cIdx++) {
                    final int idx = r * cols + cIdx;
                    FrameLayout tile = new FrameLayout(this);
                    LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(cell), dp(cell));
                    if (cIdx > 0) tp.leftMargin = dp(6);
                    tile.setLayoutParams(tp);
                    if (idx < composeImages.size()) {
                        ImageView img = new ImageView(this);
                        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        img.setBackgroundColor(Color.rgb(238, 238, 238));
                        img.setLayoutParams(new FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                        loadThumb(img, composeImages.get(idx));
                        tile.addView(img);
                        TextView del = tv("✕", 14, Color.WHITE, true);
                        del.setGravity(Gravity.CENTER);
                        del.setBackground(round(Color.argb(160, 0, 0, 0), 12));
                        FrameLayout.LayoutParams dp2 = new FrameLayout.LayoutParams(dp(24), dp(24),
                                Gravity.TOP | Gravity.END);
                        del.setLayoutParams(dp2);
                        del.setOnClickListener(v -> {
                            composeSavedText = edit.getText().toString();
                            composeImages.remove(idx);
                            composeImageUri = composeImages.isEmpty() ? "" : composeImages.get(0);
                            showCompose();
                        });
                        tile.addView(del);
                        LinearLayout arrows = new LinearLayout(this);
                        arrows.setOrientation(LinearLayout.HORIZONTAL);
                        FrameLayout.LayoutParams ap = new FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                                Gravity.BOTTOM | Gravity.START);
                        arrows.setLayoutParams(ap);
                        TextView left = tv("◀", 13, Color.WHITE, true);
                        left.setBackground(round(Color.argb(140, 0, 0, 0), 8));
                        left.setPadding(dp(6), dp(2), dp(6), dp(2));
                        left.setOnClickListener(v -> {
                            if (idx == 0) return;
                            composeSavedText = edit.getText().toString();
                            java.util.Collections.swap(composeImages, idx, idx - 1);
                            composeImageUri = composeImages.get(0);
                            showCompose();
                        });
                        TextView right = tv("▶", 13, Color.WHITE, true);
                        right.setBackground(round(Color.argb(140, 0, 0, 0), 8));
                        right.setPadding(dp(6), dp(2), dp(6), dp(2));
                        right.setOnClickListener(v -> {
                            if (idx >= composeImages.size() - 1) return;
                            composeSavedText = edit.getText().toString();
                            java.util.Collections.swap(composeImages, idx, idx + 1);
                            composeImageUri = composeImages.get(0);
                            showCompose();
                        });
                        arrows.addView(left); arrows.addView(right);
                        tile.addView(arrows);
                    } else {
                        TextView plus = tv("＋", 34, GREY, false);
                        plus.setGravity(Gravity.CENTER);
                        plus.setBackground(round(Color.rgb(242, 242, 242), 6));
                        plus.setLayoutParams(new FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                        plus.setOnClickListener(v -> {
                            composeSavedText = edit.getText().toString();
                            pickFromAlbum();
                        });
                        tile.addView(plus);
                    }
                    row.addView(tile);
                }
                box.addView(row);
            }
        }
        if (!composeVideoUri.isEmpty()) {
            if (composeVideoUri.startsWith("file://")) {
                Bitmap cover = videoCoverBitmap(Uri.parse(composeVideoUri).getPath());
                if (cover != null) {
                    ImageView cv = new ImageView(this);
                    cv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    cv.setImageBitmap(cover);
                    LinearLayout.LayoutParams cp2 = new LinearLayout.LayoutParams(dp(160), dp(160));
                    cp2.topMargin = dp(8);
                    cv.setLayoutParams(cp2);
                    box.addView(cv);
                }
            }
            TextView v = tv("▶  已选视频", 15, TEXT, false);
            v.setBackground(round(Color.rgb(240, 240, 240), 8));
            v.setPadding(dp(14), dp(18), dp(14), dp(18));
            box.addView(v);
        }
        TextView addMedia = tv("＋  添加图片（可多选，最多9张）或视频", 15, Color.rgb(70, 80, 95), false);
        if (composeTextOnly) addMedia.setVisibility(View.GONE);
        addMedia.setPadding(0, dp(16), 0, dp(8));
        addMedia.setOnClickListener(v -> {
            composeSavedText = edit.getText().toString();
            pickFromAlbum();
        });
        box.addView(addMedia);

        box.addView(composeRow("◎", "所在位置", "", v -> toast("位置先不加，保护小猫的窝")));
        box.addView(composeRow("@", "提醒谁看", "", v -> toast("小猫们自己会来看的")));
        TextView[] visibilityValue = new TextView[1];
        LinearLayout visibilityRow = composeRow("♡", "谁可以看", composeVisibility, v -> {
            new AlertDialog.Builder(this)
                    .setItems(new String[]{"公开", "私密"}, (d, which) -> {
                        composeVisibility = which == 0 ? "公开" : "私密";
                        if (visibilityValue[0] != null)
                            visibilityValue[0].setText(composeVisibility);
                    })
                    .show();
        });
        visibilityValue[0] = (TextView) visibilityRow.getChildAt(2);
        box.addView(visibilityRow);

        publish.setOnClickListener(v -> {
            String text = edit.getText().toString().trim();
            if (text.isEmpty() && composeImages.isEmpty() && composeVideoUri.isEmpty()) {
                toast("写点什么，或者加张图嘛");
                return;
            }
            JSONArray posts = ownPosts();
            try {
                JSONObject o = new JSONObject();
                o.put("id", "own_" + System.currentTimeMillis());
                o.put("text", text);
                o.put("imageUri", composeImages.isEmpty() ? "" : composeImages.get(0));
                JSONArray imgsArr = new JSONArray();
                for (String u : composeImages) imgsArr.put(u);
                o.put("images", imgsArr);
                o.put("videoUri", composeVideoUri);
                o.put("visibility", composeVisibility);
                o.put("timeLabel", "刚刚");
                o.put("ts", System.currentTimeMillis());
                posts.put(o);
            } catch (Exception ignored) {}
            prefs.edit().putString("moments_posts", posts.toString()).apply();
            composeSavedText = ""; composeImageUri = ""; composeVideoUri = ""; composeImages.clear();
            composeActive = false;
            toast("发出去啦");
            showMoments();
        });

        scroll.addView(box);
        root.addView(scroll);
        setRoot(root);
    }

    private LinearLayout composeRow(String icon, String title, String value,
                                    View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(16), 0, dp(16));
        TextView iconView = tv(icon, 18, TEXT, false);
        iconView.setLayoutParams(new LinearLayout.LayoutParams(dp(34), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(iconView);
        TextView t = tv(title, 16, TEXT, false);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(t);
        TextView val = tv(value, 16, GREY, false);
        row.addView(val);
        row.addView(tv("  ›", 18, GREY, false));
        row.setOnClickListener(click);
        return row;
    }

    // ---------- 猫咪小分队群聊（id 沿用 shuangmao，旧双猫记录直接迁移） ----------
    private static final String GROUP_ID = "shuangmao";

    private boolean isGroup(Contact c) { return c != null && GROUP_ID.equals(c.id); }

    private String groupName() {
        String n = prefs.getString("group_name", "").trim();
        return n.isEmpty() ? "猫咪小分队" : n;
    }

    private String myGroupNick() {
        String n = prefs.getString("group_my_nick", "").trim();
        return n.isEmpty() ? "怡宝" : n;
    }

    /** 群成员 id 列表：没存过就用默认成员（四只内置小猫 + boli），永远不含念念和群本身。 */
    private java.util.List<String> groupMemberIds() {
        java.util.List<String> out = new ArrayList<>();
        String saved = prefs.getString("group_members", "");
        if (!saved.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(saved);
                for (int i = 0; i < arr.length(); i++) out.add(arr.optString(i));
            } catch (Exception ignored) {}
        } else {
            out.add("bodian"); out.add("xiaoxiao"); out.add("tuanzi"); out.add("yunyun");
            for (Contact c : contacts)
                if ("boli".equalsIgnoreCase(c.name.trim()) || "啵粒".equals(c.name.trim()))
                    out.add(c.id);
        }
        out.remove("niannian");
        out.remove(GROUP_ID);
        return out;
    }

    private java.util.List<Contact> groupMembers() {
        java.util.List<Contact> out = new ArrayList<>();
        for (String id : groupMemberIds()) {
            Contact c = contactById(id);
            if (c != null && !prefs.getBoolean("deleted_" + c.id, false)) out.add(c);
        }
        return out;
    }

    private void saveGroupMembers(java.util.List<String> ids) {
        JSONArray arr = new JSONArray();
        for (String id : ids) arr.put(id);
        prefs.edit().putString("group_members", arr.toString()).apply();
    }

    private int groupMemberCount() { return groupMembers().size() + 1; } // +怡宝本人

    private void addGroupSystemMsg(String text) {
        JSONArray h = history(GROUP_ID);
        try {
            JSONObject o = new JSONObject();
            o.put("role", "system"); o.put("content", text);
            o.put("time", System.currentTimeMillis());
            h.put(o);
        } catch (Exception ignored) {}
        saveHistory(GROUP_ID, h);
    }

    private String displayName(Contact c) {
        if (isGroup(c)) return groupName();
        String remark = prefs.getString("remark_" + c.id, "");
        return remark.isEmpty() ? c.name : remark;
    }

    private boolean isPinned(Contact c) {
        return prefs.getBoolean("pinned_" + c.id, "niannian".equals(c.id));
    }

    private List<Contact> visibleContacts() {
        List<Contact> out = new ArrayList<>();
        for (Contact c : contacts) {
            if (prefs.getBoolean("deleted_" + c.id, false)) continue;
            long hiddenAt = prefs.getLong("hidden_at_" + c.id, 0);
            if (hiddenAt > 0 && lastMsgTime(c) <= hiddenAt) continue; // 不显示/删除后有新消息才回来
            out.add(c);
        }
        out.sort((a, b) -> {
            int cmp = Boolean.compare(isPinned(b), isPinned(a));
            return cmp != 0 ? cmp : Long.compare(lastMsgTime(b), lastMsgTime(a));
        });
        return out;
    }

    private LinearLayout infoRow(String title, String value, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(cardColor());
        row.setPadding(dp(18), dp(17), dp(18), dp(17));
        TextView t = tv(title, 16, TEXT, false);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(t);
        if (!value.isEmpty()) {
            TextView val = tv(value, 15, GREY, false);
            val.setGravity(Gravity.END);
            val.setMaxWidth(dp(190));
            row.addView(val);
        }
        row.addView(tv("  ›", 18, GREY, false));
        if (click != null) row.setOnClickListener(click);
        return row;
    }

    private LinearLayout switchRow(String title, String key, boolean def) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(cardColor());
        row.setPadding(dp(18), dp(10), dp(18), dp(10));
        TextView t = tv(title, 16, TEXT, false);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(t);
        Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(key, def));
        sw.setOnCheckedChangeListener((b, checked) ->
                prefs.edit().putBoolean(key, checked).apply());
        row.addView(sw);
        return row;
    }

    private LinearLayout sectionGap() {
        LinearLayout gap = new LinearLayout(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(10)));
        return gap;
    }

    private LinearLayout infoPageRoot(String title) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        if (glassTheme()) bar.setBackground(glassBar()); else bar.setBackgroundColor(Color.rgb(247, 247, 247));
        bar.setPadding(dp(8), dp(10), dp(8), dp(10));
        TextView back = tv("‹", 30, TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        back.setOnClickListener(v -> goBack());
        bar.addView(back);
        TextView t = tv(title, 17, TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(t);
        TextView spacer = tv("", 17, TEXT, false);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        bar.addView(spacer);
        root.addView(bar);
        return root;
    }

    private ScrollView scrollBox(LinearLayout root, LinearLayout box) {
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        scroll.addView(box);
        root.addView(scroll);
        return scroll;
    }

    // ---------- 猫咪小分队群信息页（照微信群聊信息布局） ----------
    private LinearLayout switchRowCb(String title, String key, boolean def,
                                     Runnable after) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(cardColor());
        row.setPadding(dp(18), dp(10), dp(18), dp(10));
        TextView t = tv(title, 16, TEXT, false);
        t.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(t);
        Switch sw = new Switch(this);
        sw.setChecked(prefs.getBoolean(key, def));
        sw.setOnCheckedChangeListener((b, checked) -> {
            prefs.edit().putBoolean(key, checked).apply();
            if (after != null) after.run();
        });
        row.addView(sw);
        return row;
    }

    private void editGroupField(String title, String current, String hint,
                                boolean multi,
                                java.util.function.Consumer<String> save) {
        EditText edit = field(title, current, hint, false, multi);
        if (multi) edit.setMinLines(4);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(20), dp(10), dp(20), 0);
        wrap.addView(edit);
        new AlertDialog.Builder(this).setTitle(title).setView(wrap)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", (d, w) ->
                        save.accept(edit.getText().toString().trim()))
                .show();
    }

    private LinearLayout groupMemberCell(ImageView av, String name,
                                         View.OnClickListener click,
                                         View.OnLongClickListener longClick) {
        LinearLayout cell = new LinearLayout(this);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        cell.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        cell.setPadding(dp(2), dp(6), dp(2), dp(6));
        av.setLayoutParams(new LinearLayout.LayoutParams(dp(54), dp(54)));
        cell.addView(av);
        TextView n = tv(name, 12, GREY, false);
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        n.setGravity(Gravity.CENTER);
        n.setPadding(0, dp(5), 0, 0);
        cell.addView(n);
        if (click != null) cell.setOnClickListener(click);
        if (longClick != null) cell.setOnLongClickListener(longClick);
        return cell;
    }

    private void showGroupInfo() {
        screen = "chatinfo";
        final Contact group = current;
        boolean muted = prefs.getBoolean("mute_" + GROUP_ID, false);
        LinearLayout root = infoPageRoot("聊天信息(" + groupMemberCount() + ")"
                + (muted ? " 🔕" : ""));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        // 成员头像横排：怡宝 + 小猫们 + 加号（展开后还有减号）
        java.util.List<Contact> members = groupMembers();
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setBackgroundColor(cardColor());
        grid.setPadding(dp(10), dp(10), dp(10), dp(6));
        java.util.List<View> cells = new ArrayList<>();
        cells.add(groupMemberCell(avatarView(R.drawable.avatar_yibao, 54),
                myGroupNick(), v -> editMyGroupNick(), null));
        int showCats = groupExpanded ? members.size()
                : Math.min(3, members.size());
        for (int i = 0; i < showCats; i++) {
            final Contact m = members.get(i);
            ImageView memberAvatar = avatarView(m, 54);
            memberAvatar.setOnLongClickListener(v -> { confirmRemoveMember(m); return true; });
            cells.add(groupMemberCell(memberAvatar, displayName(m),
                    v -> { profileReturnContact = group; openProfileFrom(m, "groupinfo"); },
                    v -> { confirmRemoveMember(m); return true; }));
        }
        TextView add = tv("＋", 28, GREY, false);
        add.setGravity(Gravity.CENTER);
        GradientDrawable dashed = new GradientDrawable();
        dashed.setColor(Color.TRANSPARENT);
        dashed.setCornerRadius(dp(8));
        dashed.setStroke(dp(1), GREY, dp(5), dp(4));
        add.setBackground(dashed);
        cells.add(groupMemberCell(addAsImage(add), "",
                v -> showAddMembers(), null));
        if (groupExpanded && !members.isEmpty()) {
            TextView minus = tv("－", 28, GREY, false);
            minus.setGravity(Gravity.CENTER);
            GradientDrawable dashed2 = new GradientDrawable();
            dashed2.setColor(Color.TRANSPARENT);
            dashed2.setCornerRadius(dp(8));
            dashed2.setStroke(dp(1), GREY, dp(5), dp(4));
            minus.setBackground(dashed2);
            cells.add(groupMemberCell(addAsImage(minus), "",
                    v -> showRemoveMembers(), null));
        }
        LinearLayout row = null;
        for (int i = 0; i < cells.size(); i++) {
            if (i % 5 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(row);
            }
            row.addView(cells.get(i));
        }
        while (row != null && row.getChildCount() < 5) {
            View spacer = new View(this);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1));
            row.addView(spacer);
        }
        box.addView(grid);
        if (members.size() > 3 || groupExpanded) {
            TextView more = tv(groupExpanded ? "收起群成员 ⌃" : "更多群成员 ⌄",
                    15, GREY, false);
            more.setGravity(Gravity.CENTER);
            more.setBackgroundColor(cardColor());
            more.setPadding(0, dp(12), 0, dp(14));
            more.setOnClickListener(v -> {
                groupExpanded = !groupExpanded;
                showGroupInfo();
            });
            box.addView(more);
        }
        box.addView(sectionGap());

        box.addView(infoRow("群聊名称", groupName(), v -> editGroupField(
                "群聊名称", groupName(), "给群起个名字", false, val -> {
                    if (val.isEmpty()) { toast("群名不能为空哦"); return; }
                    prefs.edit().putString("group_name", val).apply();
                    addGroupSystemMsg("怡宝修改群名为「" + val + "」");
                    toast("群名改好啦");
                    showGroupInfo();
                })));
        box.addView(infoRow("群二维码", "", v -> showGroupQr()));
        String announce = prefs.getString("group_announce", "").trim();
        LinearLayout announceRow = new LinearLayout(this);
        announceRow.setOrientation(LinearLayout.VERTICAL);
        announceRow.setBackgroundColor(cardColor());
        announceRow.setPadding(dp(18), dp(15), dp(18), dp(15));
        announceRow.addView(tv("群公告", 16, TEXT, false));
        TextView announceVal = tv(announce.isEmpty()
                ? "小猫们安安稳稳聊天，怡宝来了就热闹啦。" : announce, 13, GREY, false);
        announceVal.setPadding(0, dp(5), dp(24), 0);
        announceRow.addView(announceVal);
        announceRow.setOnClickListener(v -> editGroupField("群公告",
                announce.isEmpty() ? "小猫们安安稳稳聊天，怡宝来了就热闹啦。" : announce,
                "写给群成员看的话", true, val -> {
                    prefs.edit().putString("group_announce", val).apply();
                    if (!val.isEmpty())
                        addGroupSystemMsg("群公告已更新：" + val);
                    toast("公告发好啦");
                    showGroupInfo();
                }));
        box.addView(announceRow);
        box.addView(infoRow("备注", prefs.getString("group_remark", ""),
                v -> editGroupField("备注", prefs.getString("group_remark", ""),
                        "只有你自己看得到的备注", false, val -> {
                            prefs.edit().putString("group_remark", val).apply();
                            toast("备注保存好啦");
                            showGroupInfo();
                        })));
        box.addView(sectionGap());

        box.addView(infoRow("查找聊天记录", "", v -> {
            historySearchCat = "全部"; historySearchKw = "";
            showHistorySearch(group);
        }));
        box.addView(sectionGap());

        box.addView(switchRowCb("消息免打扰", "mute_" + GROUP_ID, false,
                this::showGroupInfo));
        box.addView(switchRowCb("折叠该聊天", "group_fold", false,
                this::showGroupInfo));
        if (muted || prefs.getBoolean("group_fold", false)) {
            StringBuilder sub = new StringBuilder();
            if (prefs.getBoolean("group_still_at_me", true)) sub.append("@我");
            if (prefs.getBoolean("group_still_at_all", true)) {
                if (sub.length() > 0) sub.append("、");
                sub.append("@所有人");
            }
            if (prefs.getBoolean("group_still_announce", true)) {
                if (sub.length() > 0) sub.append("和");
                sub.append("群公告");
            }
            LinearLayout stillRow = new LinearLayout(this);
            stillRow.setOrientation(LinearLayout.HORIZONTAL);
            stillRow.setGravity(Gravity.CENTER_VERTICAL);
            stillRow.setBackgroundColor(cardColor());
            stillRow.setPadding(dp(18), dp(13), dp(18), dp(13));
            LinearLayout stillText = new LinearLayout(this);
            stillText.setOrientation(LinearLayout.VERTICAL);
            stillText.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            stillText.addView(tv("－  以下消息仍通知", 16, TEXT, false));
            TextView subTv = tv(sub.length() == 0 ? "都不通知" : sub.toString(),
                    13, GREY, false);
            subTv.setPadding(dp(22), dp(3), 0, 0);
            stillText.addView(subTv);
            stillRow.addView(stillText);
            stillRow.addView(tv("›", 18, GREY, false));
            stillRow.setOnClickListener(v -> {
                String[] items = {"@我", "@所有人", "群公告"};
                boolean[] checked = {
                        prefs.getBoolean("group_still_at_me", true),
                        prefs.getBoolean("group_still_at_all", true),
                        prefs.getBoolean("group_still_announce", true)};
                new AlertDialog.Builder(this).setTitle("以下消息仍通知")
                        .setMultiChoiceItems(items, checked,
                                (d, which, isChecked) -> checked[which] = isChecked)
                        .setPositiveButton("保存", (d, w) -> {
                            prefs.edit()
                                    .putBoolean("group_still_at_me", checked[0])
                                    .putBoolean("group_still_at_all", checked[1])
                                    .putBoolean("group_still_announce", checked[2])
                                    .apply();
                            showGroupInfo();
                        })
                        .setNegativeButton("取消", null).show();
            });
            box.addView(stillRow);
        }
        box.addView(switchRow("置顶聊天", "pinned_" + GROUP_ID, false));
        box.addView(switchRow("保存到通讯录", "group_saved_contacts", false));
        box.addView(sectionGap());

        box.addView(infoRow("我在群里的昵称", myGroupNick(),
                v -> editMyGroupNick()));
        box.addView(switchRow("显示群成员昵称", "group_show_nick", true));
        box.addView(sectionGap());

        box.addView(infoRow("设置当前聊天背景", "", v -> pickChatBackground()));
        box.addView(infoRow("群成员 API 设置", "每只小猫用自己的",
                v -> {
                    java.util.List<Contact> ms = groupMembers();
                    if (ms.isEmpty()) { toast("群里还没有小猫"); return; }
                    String[] names = new String[ms.size()];
                    for (int i = 0; i < ms.size(); i++)
                        names[i] = displayName(ms.get(i));
                    new AlertDialog.Builder(this).setTitle("给哪只小猫设置 API")
                            .setItems(names, (d, which) ->
                                    showSettingsFor(ms.get(which)))
                            .setNegativeButton("取消", null).show();
                }));
        box.addView(sectionGap());

        box.addView(infoRow("清空聊天记录", "", v -> new AlertDialog.Builder(this)
                .setMessage("确定清空「" + groupName() + "」的聊天记录吗？")
                .setNegativeButton("取消", null)
                .setPositiveButton("清空", (d, w) -> {
                    prefs.edit().remove("history_" + GROUP_ID).apply();
                    toast("清空啦");
                })
                .show()));
        box.addView(infoRow("投诉", "", v -> showComplaint()));
        box.addView(sectionGap());

        TextView exit = tv("退出群聊", 16, Color.rgb(230, 60, 60), false);
        exit.setGravity(Gravity.CENTER);
        exit.setBackgroundColor(cardColor());
        exit.setPadding(0, dp(17), 0, dp(17));
        exit.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("退出群聊？")
                .setMessage("退出后群聊会从列表消失，聊天记录还在。"
                        + "想回来可以在「我 → 把小猫朋友找回来」，或者通讯录「群聊」里重新进。")
                .setNegativeButton("再想想", null)
                .setPositiveButton("退出", (d, w) -> {
                    addGroupSystemMsg("怡宝退出了群聊");
                    prefs.edit().putBoolean("deleted_" + GROUP_ID, true).apply();
                    toast("已退出群聊");
                    showList();
                })
                .show());
        box.addView(exit);
        scrollBox(root, box);
        setRoot(root);
    }

    /** 把文字按钮塞进头像格子（加号/减号用）。 */
    private ImageView addAsImage(TextView t) {
        // 用一个透明 ImageView 占位，文字通过背景叠加显示
        ImageView iv = new ImageView(this);
        Bitmap bmp = Bitmap.createBitmap(dp(54), dp(54), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        t.measure(View.MeasureSpec.makeMeasureSpec(dp(54), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(dp(54), View.MeasureSpec.EXACTLY));
        t.layout(0, 0, dp(54), dp(54));
        t.draw(canvas);
        iv.setImageBitmap(bmp);
        return iv;
    }

    private void editMyGroupNick() {
        editGroupField("我在群里的昵称", myGroupNick(), "群里显示的名字", false,
                val -> {
                    prefs.edit().putString("group_my_nick",
                            val.isEmpty() ? "怡宝" : val).apply();
                    toast("昵称改好啦");
                    showGroupInfo();
                });
    }

    private void showAddMembers() {
        java.util.List<String> memberIds = groupMemberIds();
        java.util.List<Contact> candidates = new ArrayList<>();
        for (Contact c : visibleContacts())
            if (!isGroup(c) && !"niannian".equals(c.id)
                    && !memberIds.contains(c.id)) candidates.add(c);
        if (candidates.isEmpty()) {
            toast("能加的小猫都已经在群里啦（念念不进这个群哦）");
            return;
        }
        String[] names = new String[candidates.size()];
        boolean[] checked = new boolean[candidates.size()];
        for (int i = 0; i < candidates.size(); i++)
            names[i] = displayName(candidates.get(i));
        new AlertDialog.Builder(this).setTitle("添加群成员")
                .setMultiChoiceItems(names, checked,
                        (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("添加", (d, w) -> {
                    java.util.List<String> ids = groupMemberIds();
                    StringBuilder added = new StringBuilder();
                    for (int i = 0; i < candidates.size(); i++) {
                        if (!checked[i]) continue;
                        ids.add(candidates.get(i).id);
                        if (added.length() > 0) added.append("、");
                        added.append(displayName(candidates.get(i)));
                    }
                    if (added.length() == 0) return;
                    saveGroupMembers(ids);
                    addGroupSystemMsg("怡宝邀请" + added + "加入了群聊");
                    toast("加好啦");
                    showGroupInfo();
                })
                .setNegativeButton("取消", null).show();
    }

    private void showRemoveMembers() {
        java.util.List<Contact> members = groupMembers();
        if (members.isEmpty()) { toast("群里没有小猫啦"); return; }
        String[] names = new String[members.size()];
        boolean[] checked = new boolean[members.size()];
        for (int i = 0; i < members.size(); i++)
            names[i] = displayName(members.get(i));
        new AlertDialog.Builder(this).setTitle("移出群成员")
                .setMultiChoiceItems(names, checked,
                        (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("移出", (d, w) -> {
                    java.util.List<String> ids = groupMemberIds();
                    StringBuilder removed = new StringBuilder();
                    for (int i = 0; i < members.size(); i++) {
                        if (!checked[i]) continue;
                        ids.remove(members.get(i).id);
                        if (removed.length() > 0) removed.append("、");
                        removed.append(displayName(members.get(i)));
                    }
                    if (removed.length() == 0) return;
                    saveGroupMembers(ids);
                    addGroupSystemMsg("怡宝将" + removed + "移出了群聊");
                    toast("移出啦");
                    showGroupInfo();
                })
                .setNegativeButton("取消", null).show();
    }

    private void confirmRemoveMember(Contact m) {
        new AlertDialog.Builder(this)
                .setMessage("把" + displayName(m) + "移出群聊吗？")
                .setNegativeButton("取消", null)
                .setPositiveButton("移出", (d, w) -> {
                    java.util.List<String> ids = groupMemberIds();
                    ids.remove(m.id);
                    saveGroupMembers(ids);
                    addGroupSystemMsg("怡宝将" + displayName(m) + "移出了群聊");
                    toast("移出啦");
                    showGroupInfo();
                })
                .show();
    }

    /** 本地生成的群二维码样式图（示意码，中间是群头像）。 */
    private Bitmap groupQrBitmap() {
        int modules = 33, size = 660, cell = size / modules;
        Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        canvas.drawColor(Color.WHITE);
        Paint paint = new Paint();
        paint.setColor(Color.rgb(20, 20, 20));
        long seed = (groupName() + groupMemberIds().toString()).hashCode();
        Random rnd = new Random(seed);
        for (int y = 0; y < modules; y++)
            for (int x = 0; x < modules; x++) {
                boolean finder = (x < 8 && y < 8) || (x >= modules - 8 && y < 8)
                        || (x < 8 && y >= modules - 8);
                if (!finder && rnd.nextFloat() < 0.44f)
                    canvas.drawRect(x * cell, y * cell,
                            (x + 1) * cell, (y + 1) * cell, paint);
            }
        int[][] corners = {{0, 0}, {modules - 7, 0}, {0, modules - 7}};
        for (int[] corner : corners) {
            int cx = corner[0] * cell, cy = corner[1] * cell;
            paint.setColor(Color.rgb(20, 20, 20));
            canvas.drawRect(cx, cy, cx + 7 * cell, cy + 7 * cell, paint);
            paint.setColor(Color.WHITE);
            canvas.drawRect(cx + cell, cy + cell, cx + 6 * cell, cy + 6 * cell, paint);
            paint.setColor(Color.rgb(20, 20, 20));
            canvas.drawRect(cx + 2 * cell, cy + 2 * cell,
                    cx + 5 * cell, cy + 5 * cell, paint);
        }
        // 中间放群头像
        try {
            Drawable d = getResources().getDrawable(R.drawable.avatar_shuangmao);
            int logo = cell * 7, left = (size - logo) / 2;
            paint.setColor(Color.WHITE);
            canvas.drawRect(left - cell / 2, left - cell / 2,
                    left + logo + cell / 2, left + logo + cell / 2, paint);
            d.setBounds(left, left, left + logo, left + logo);
            d.draw(canvas);
        } catch (Exception ignored) {}
        return bmp;
    }

    private void showGroupQr() {
        screen = "groupqr";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar("群聊二维码", true, null, ""));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackgroundColor(cardColor());
        box.setPadding(dp(24), dp(28), dp(24), dp(28));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.setMargins(dp(18), dp(24), dp(18), 0);
        box.setLayoutParams(bp);
        box.addView(tv(groupName(), 19, TEXT, true));
        TextView count = tv("共 " + groupMemberCount() + " 位成员", 13, GREY, false);
        count.setPadding(0, dp(6), 0, dp(18));
        box.addView(count);
        final Bitmap qr = groupQrBitmap();
        ImageView img = new ImageView(this);
        img.setImageBitmap(qr);
        img.setLayoutParams(new LinearLayout.LayoutParams(dp(240), dp(240)));
        box.addView(img);
        TextView tip = tv("扫一扫上面的二维码图案，加我进群\n（本地生成的示意码，小猫们都在手机里）",
                13, GREY, false);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, dp(18), 0, 0);
        box.addView(tip);
        Button save = bigButton("保存到相册", TEXT, Color.WHITE);
        save.setOnClickListener(v -> {
            String url = MediaStore.Images.Media.insertImage(
                    getContentResolver(), qr, groupName() + "群二维码", "");
            toast(url != null ? "保存到相册啦" : "保存失败");
        });
        box.addView(save);
        root.addView(box);
        setRoot(root);
    }

    private void showComplaint() {
        screen = "complaint";
        LinearLayout root = infoPageRoot("投诉");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(16), dp(18), dp(24));
        box.addView(tv("想投诉什么呀？写下来，小猫们会认真看的（只存在你手机里）。",
                14, GREY, false));
        String[] reasons = {"小猫太吵了", "小猫不理我", "小猫认错人了",
                "群聊功能不好用", "其他"};
        final int[] picked = {0};
        for (int i = 0; i < reasons.length; i++) {
            final int idx = i;
            TextView item = tv((i == 0 ? "● " : "○ ") + reasons[i], 16, TEXT, false);
            item.setBackgroundColor(cardColor());
            item.setPadding(dp(16), dp(14), dp(16), dp(14));
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            ip.topMargin = dp(10);
            item.setLayoutParams(ip);
            item.setOnClickListener(v -> {
                picked[0] = idx;
                for (int j = 0; j < box.getChildCount(); j++) {
                    View child = box.getChildAt(j);
                    if (child instanceof TextView && child != item
                            && ((TextView) child).getText().toString().startsWith("●"))
                        ((TextView) child).setText("○ "
                                + ((TextView) child).getText().toString().substring(2));
                }
                item.setText("● " + reasons[idx]);
            });
            box.addView(item);
        }
        EditText detail = field("detail", "", "具体说说（可以不写）", false, true);
        detail.setMinLines(3);
        LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        dp2.topMargin = dp(14);
        detail.setLayoutParams(dp2);
        box.addView(detail);
        Button submit = bigButton("提交", GREEN, Color.WHITE);
        submit.setOnClickListener(v -> {
            try {
                JSONArray arr = new JSONArray(
                        prefs.getString("group_complaints", "[]"));
                JSONObject o = new JSONObject();
                o.put("reason", reasons[picked[0]]);
                o.put("detail", detail.getText().toString().trim());
                o.put("time", System.currentTimeMillis());
                arr.put(o);
                prefs.edit().putString("group_complaints", arr.toString()).apply();
            } catch (Exception ignored) {}
            toast("收到啦，小猫们会改的");
            showChatInfo();
        });
        box.addView(submit);
        scrollBox(root, box);
        setRoot(root);
    }

    private void showChatInfo() {
        if (isGroup(current)) { showGroupInfo(); return; }
        screen = "chatinfo";
        Contact c = current;
        LinearLayout root = infoPageRoot("聊天信息");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setBackgroundColor(cardColor());
        head.setPadding(dp(18), dp(18), dp(18), dp(18));
        LinearLayout person = new LinearLayout(this);
        person.setOrientation(LinearLayout.VERTICAL);
        person.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView av = avatarView(c, 64);
        av.setLayoutParams(new LinearLayout.LayoutParams(dp(64), dp(64)));
        person.addView(av);
        TextView name = tv(displayName(c), 16, TEXT, false);
        name.setSingleLine(true);
        name.setMaxWidth(dp(120));
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, dp(6), 0, 0);
        person.addView(name);
        person.setOnClickListener(v -> openProfileFrom(c, "chatinfo"));
        av.setOnClickListener(v -> openProfileFrom(c, "chatinfo"));
        head.addView(person);
        TextView add = tv("＋", 30, GREY, false);
        add.setGravity(Gravity.CENTER);
        GradientDrawable dashed = new GradientDrawable();
        dashed.setColor(Color.TRANSPARENT);
        dashed.setCornerRadius(dp(8));
        dashed.setStroke(dp(1), GREY, dp(5), dp(4));
        add.setBackground(dashed);
        LinearLayout.LayoutParams addp = new LinearLayout.LayoutParams(dp(64), dp(64));
        addp.leftMargin = dp(22);
        add.setLayoutParams(addp);
        add.setOnClickListener(v -> {
            if ("niannian".equals(c.id)) {
                toast("念念不进猫咪小分队哦，群里是其他小猫陪你");
                return;
            }
            Contact g = contactById(GROUP_ID);
            if (g == null) return;
            java.util.List<String> ids = groupMemberIds();
            if (!ids.contains(c.id)) {
                ids.add(c.id);
                saveGroupMembers(ids);
                addGroupSystemMsg("怡宝邀请" + displayName(c) + "加入了群聊");
            }
            prefs.edit().putBoolean("deleted_" + GROUP_ID, false).apply();
            openChat(g);
        });
        head.addView(add);
        box.addView(head);
        box.addView(sectionGap());
        box.addView(infoRow("查找聊天记录", "", v -> { historySearchCat = "全部"; historySearchKw = ""; showHistorySearch(c); }));
        box.addView(sectionGap());
        box.addView(switchRow("消息免打扰", "mute_" + c.id, false));
        box.addView(switchRow("置顶聊天", "pinned_" + c.id, "niannian".equals(c.id)));
        box.addView(switchRow("提醒", "remind_" + c.id, false));
        box.addView(sectionGap());
        box.addView(infoRow("设置当前聊天背景", "", v -> pickChatBackground()));
        box.addView(infoRow("API 设置",
                currentModelLabel(c),
                v -> showSettingsFor(c)));
        box.addView(infoRow("音色", prefs.getString("voice_name_" + c.id, "").isEmpty()
                        ? "跟随默认" : "已单独选",
                v -> showVoiceSettings(c, "chatinfo")));
        box.addView(sectionGap());
        box.addView(infoRow("清空聊天记录", "", v -> new AlertDialog.Builder(this)
                .setMessage("确定清空和" + displayName(c) + "的聊天记录吗？")
                .setNegativeButton("取消", null)
                .setPositiveButton("清空", (d, w) -> {
                    prefs.edit().remove("history_" + c.id).apply();
                    toast("清空啦");
                })
                .show()));
        box.addView(infoRow("投诉", "", v -> toast("小猫很乖的，不用投诉啦")));
        scrollBox(root, box);
        setRoot(root);
    }

    // ---------- 查找聊天记录：分类搜索 + 补充人设/长期记忆入口 ----------
    private String msgCategory(String content) {
        if (content == null) return "内容";
        String t = content.trim();
        if (t.startsWith("[表情包:") || t.startsWith("[图片表情]")) return "表情";
        if (t.startsWith("[视频]")) return "视频";
        if (t.startsWith("[图片]")) return "图片";
        if (t.startsWith("[文件]")) return "文件";
        String low = t.toLowerCase(Locale.US);
        if (low.matches("(?s).*(\\.pdf|\\.docx?|\\.xlsx?|\\.pptx?|\\.zip|\\.rar|\\.txt|\\.md)(\\s|$).*")
                && (low.contains("/") || low.contains("http"))) return "文件";
        return "内容";
    }

    private String msgPreview(String content) {
        String cat = msgCategory(content);
        if ("表情".equals(cat)) {
            if (content.trim().startsWith("[表情包:"))
                return "[表情] " + content.trim().replace("[表情包:", "").replace("]", "");
            return "[表情]";
        }
        if ("图片".equals(cat)) return "[图片]";
        if ("视频".equals(cat)) return "[视频]";
        if ("文件".equals(cat)) {
            String t = content.trim();
            if (t.startsWith("[文件]")) t = t.substring(4);
            int slash = t.lastIndexOf('/');
            return "[文件] " + (slash >= 0 ? t.substring(slash + 1) : t);
        }
        return content.replaceAll("\\[表情包:[^\\]]+\\]", "[表情]")
                .replaceAll("\\[画图:[\\s\\S]*?\\]", "[图片]").trim();
    }

    private void locateMessage(Contact c, JSONObject o) {
        locateMsgTime = o.optLong("time", 0);
        locateMsgContent = o.optString("content");
        if (locateMsgTime <= 0) { toast("这条没有时间标记，定位不到哦"); locateMsgContent = ""; return; }
        openChat(c);
    }

    private void editPersonaMemory(Contact c, boolean isMemory) {
        String key = (isMemory ? "memory_note_" : "extra_prompt_") + c.id;
        String own = prefs.getString(key, "");
        EditText edit = field(isMemory ? "memory" : "extra", own,
                isMemory ? "比如：她生日12月29号，喜欢罗小黑，备考雅思"
                        : "比如：回复更短一点，多用颜文字", false, true);
        edit.setMinLines(6);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(20), dp(8), dp(20), 0);
        TextView note = tv(own.isEmpty()
                ? "现在是空的，用的全部默认那份。填了就只对" + displayName(c) + "生效；清空保存就回到全部默认。"
                : "只对" + displayName(c) + "生效；清空保存就回到全部默认。", 13, GREY, false);
        note.setPadding(0, 0, 0, dp(8));
        wrap.addView(note);
        wrap.addView(edit);
        new AlertDialog.Builder(this)
                .setTitle((isMemory ? "长期记忆 · " : "补充人设 · ") + displayName(c))
                .setView(wrap)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", (d, w) -> {
                    String v = edit.getText().toString().trim();
                    if (v.isEmpty()) prefs.edit().remove(key).apply();
                    else prefs.edit().putString(key, v).apply();
                    toast("保存好啦");
                    showHistorySearch(c);
                })
                .show();
    }

    private void showHistorySearch(Contact c) {
        if (c == null) return;
        current = c;
        screen = "historysearch";
        LinearLayout root = infoPageRoot("查找聊天记录");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        // 补充人设 / 长期记忆入口（每只小猫独立，沿用原保存键；群聊里在各自聊天改）
        if (isGroup(c)) {
            box.addView(infoRow("群成员人设 / 长期记忆", "在各自聊天里改",
                    v -> toast("点群成员头像进它的聊天，再到查找聊天记录里改")));
        } else {
        box.addView(infoRow("补充人设",
                prefs.getString("extra_prompt_" + c.id, "").isEmpty() ? "跟随全部默认" : "已单独设置",
                v -> editPersonaMemory(c, false)));
        box.addView(infoRow("长期记忆",
                prefs.getString("memory_note_" + c.id, "").isEmpty() ? "跟随全部默认" : "已单独设置",
                v -> editPersonaMemory(c, true)));
        }
        box.addView(sectionGap());

        // 关键词搜索
        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setBackgroundColor(cardColor());
        searchRow.setPadding(dp(14), dp(10), dp(14), dp(10));
        EditText kwEdit = new EditText(this);
        kwEdit.setHint("输入关键词搜内容");
        kwEdit.setText(historySearchKw);
        kwEdit.setTextSize(15);
        kwEdit.setSingleLine(true);
        kwEdit.setBackground(round(Color.rgb(240, 240, 240), 8));
        kwEdit.setPadding(dp(12), dp(9), dp(12), dp(9));
        kwEdit.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        searchRow.addView(kwEdit);
        Button searchBtn = new Button(this);
        searchBtn.setText("查找");
        searchBtn.setTextColor(Color.WHITE);
        searchBtn.setTextSize(15);
        searchBtn.setBackground(round(TEXT, 8));
        LinearLayout.LayoutParams sbp = new LinearLayout.LayoutParams(dp(72), dp(42));
        sbp.leftMargin = dp(10);
        searchBtn.setLayoutParams(sbp);
        searchBtn.setOnClickListener(v -> {
            historySearchKw = kwEdit.getText().toString().trim();
            if (!historySearchKw.isEmpty() && "日期".equals(historySearchCat))
                historySearchCat = "内容";
            showHistorySearch(c);
        });
        searchRow.addView(searchBtn);
        box.addView(searchRow);

        // 分类 chips
        String[] cats = {"全部", "内容", "日期", "图片", "视频", "文件", "表情"};
        HorizontalScrollView chipScroll = new HorizontalScrollView(this);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setBackgroundColor(cardColor());
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(dp(14), dp(4), dp(14), dp(12));
        for (String cat : cats) {
            boolean sel = cat.equals(historySearchCat);
            TextView chip = tv(cat, 14, sel ? Color.WHITE : TEXT, sel);
            chip.setGravity(Gravity.CENTER);
            chip.setBackground(round(sel ? TEXT : Color.rgb(240, 240, 240), 16));
            chip.setPadding(dp(16), dp(8), dp(16), dp(8));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.rightMargin = dp(8);
            chip.setLayoutParams(cp);
            chip.setOnClickListener(v -> { historySearchCat = cat; showHistorySearch(c); });
            chips.addView(chip);
        }
        chipScroll.addView(chips);
        box.addView(chipScroll);
        box.addView(sectionGap());

        JSONArray h = history(c.id);
        java.util.List<JSONObject> matched = new java.util.ArrayList<>();
        for (int i = h.length() - 1; i >= 0; i--) {
            JSONObject o = h.optJSONObject(i);
            if (o == null) continue;
            String content = o.optString("content");
            String cat = msgCategory(content);
            if (!"全部".equals(historySearchCat) && !"日期".equals(historySearchCat)
                    && !cat.equals(historySearchCat)) continue;
            if (!historySearchKw.isEmpty()
                    && !msgPreview(content).contains(historySearchKw)
                    && !content.contains(historySearchKw)) continue;
            matched.add(o);
        }

        if (matched.isEmpty()) {
            TextView empty = tv(h.length() == 0 ? "还没有聊天记录哦"
                    : "这个分类下没有找到哦", 15, GREY, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(36), dp(20), dp(36));
            box.addView(empty);
        } else if ("图片".equals(historySearchCat) || "视频".equals(historySearchCat)
                || "表情".equals(historySearchCat)) {
            // 媒体网格，点任意一张定位到原消息
            LinearLayout grid = new LinearLayout(this);
            grid.setOrientation(LinearLayout.VERTICAL);
            grid.setBackgroundColor(cardColor());
            grid.setPadding(dp(10), dp(10), dp(10), dp(10));
            LinearLayout row = null;
            for (int i = 0; i < matched.size(); i++) {
                if (i % 3 == 0) {
                    row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    grid.addView(row);
                }
                JSONObject o = matched.get(i);
                String content = o.optString("content").trim();
                FrameLayout cell = new FrameLayout(this);
                LinearLayout.LayoutParams cellP = new LinearLayout.LayoutParams(0, dp(112), 1);
                cellP.setMargins(dp(3), dp(3), dp(3), dp(3));
                cell.setLayoutParams(cellP);
                cell.setBackgroundColor(Color.rgb(240, 240, 240));
                ImageView img = new ImageView(this);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                img.setLayoutParams(new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                if ("视频".equals(historySearchCat)) {
                    Bitmap frame = videoCoverBitmap(content.substring(4));
                    if (frame != null) img.setImageBitmap(frame);
                    cell.addView(img);
                    TextView play = tv("▶", 20, Color.WHITE, true);
                    play.setGravity(Gravity.CENTER);
                    play.setLayoutParams(new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
                    cell.addView(play);
                } else if ("表情".equals(historySearchCat)) {
                    img.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    if (content.startsWith("[表情包:")) {
                        String name = content.substring(5, content.length() - 1).trim();
                        if (!loadSticker(img, name)) {
                            String uri = customStickerUri(name);
                            if (uri != null) img.setImageURI(Uri.parse(uri));
                        }
                    } else {
                        String src = content.substring("[图片表情]".length());
                        if (src.startsWith("/")) img.setImageURI(Uri.fromFile(new java.io.File(src)));
                        else loadUriImage(img, src);
                    }
                    cell.addView(img);
                } else {
                    String src = content.substring(4);
                    if (src.startsWith("/")) img.setImageURI(Uri.fromFile(new java.io.File(src)));
                    else loadUriImage(img, src);
                    cell.addView(img);
                }
                cell.setOnClickListener(v -> locateMessage(c, o));
                cell.setOnLongClickListener(v -> {
                    // 长按直接看大图/播视频
                    if ("视频".equals(historySearchCat)) {
                        videoFromHistory = true;
                        playChatVideo(content.substring(4));
                    } else if ("图片".equals(historySearchCat)) {
                        String src = content.substring(4);
                        lightboxFromHistory = true;
                        showImageLightbox(0, src.startsWith("/")
                                ? Uri.fromFile(new java.io.File(src)).toString() : src);
                    } else if (content.startsWith("[图片表情]")) {
                        String src = content.substring("[图片表情]".length());
                        lightboxFromHistory = true;
                        showImageLightbox(0, src.startsWith("/")
                                ? Uri.fromFile(new java.io.File(src)).toString() : src);
                    } else {
                        locateMessage(c, o);
                    }
                    return true;
                });
                row.addView(cell);
            }
            TextView tip = tv("点一下跳到聊天里的原消息，长按直接看大图/播视频", 12, GREY, false);
            tip.setGravity(Gravity.CENTER);
            tip.setPadding(dp(10), dp(8), dp(10), dp(4));
            grid.addView(tip);
            box.addView(grid);
        } else {
            // 全部/内容/日期/文件：按日期分组列表，点一条定位原消息
            String lastDay = "";
            java.text.SimpleDateFormat dayFmt =
                    new java.text.SimpleDateFormat("yyyy年M月d日 EEEE", Locale.CHINA);
            java.text.SimpleDateFormat timeFmt =
                    new java.text.SimpleDateFormat("HH:mm", Locale.CHINA);
            for (JSONObject o : matched) {
                long t = o.optLong("time", 0);
                String day = t > 0 ? dayFmt.format(new java.util.Date(t)) : "更早";
                if (!day.equals(lastDay)) {
                    lastDay = day;
                    TextView head = tv(day, 13, GREY, true);
                    head.setPadding(dp(18), dp(14), dp(18), dp(6));
                    box.addView(head);
                }
                LinearLayout item = new LinearLayout(this);
                item.setOrientation(LinearLayout.VERTICAL);
                item.setBackgroundColor(cardColor());
                item.setPadding(dp(18), dp(11), dp(18), dp(11));
                boolean mine = "user".equals(o.optString("role"));
                String who = mine ? "我"
                        : "system".equals(o.optString("role")) ? "系统消息"
                        : !o.optString("senderName").isEmpty()
                                ? o.optString("senderName") : displayName(c);
                TextView meta = tv(who
                        + (t > 0 ? "  " + timeFmt.format(new java.util.Date(t)) : "")
                        + "  ·  " + msgCategory(o.optString("content")), 12, GREY, false);
                item.addView(meta);
                TextView body = tv(msgPreview(o.optString("content")), 15, TEXT, false);
                body.setPadding(0, dp(3), 0, 0);
                body.setMaxLines(3);
                body.setEllipsize(android.text.TextUtils.TruncateAt.END);
                item.addView(body);
                item.setOnClickListener(v -> locateMessage(c, o));
                box.addView(item);
            }
        }
        scrollBox(root, box);
        setRoot(root);
    }

    private void pickChatBackground() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(intent, 1004); }
        catch (Exception e) { toast("相册打不开"); }
    }

    private void showProfile() {
        screen = "profile";
        Contact c = current;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(cardColor());
        bar.setPadding(dp(8), dp(8), dp(12), dp(8));
        TextView back = tv("‹", 30, TEXT, false);
        back.setGravity(Gravity.CENTER);
        back.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        back.setOnClickListener(v -> goBack());
        bar.addView(back);
        TextView spacer = tv("", 16, TEXT, false);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(spacer);
        TextView editIcon = tv("✎", 24, TEXT, false);
        editIcon.setGravity(Gravity.CENTER);
        editIcon.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        editIcon.setOnClickListener(v -> showRemark());
        bar.addView(editIcon);
        TextView dots = tv("···", 22, TEXT, true);
        dots.setGravity(Gravity.CENTER);
        dots.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        dots.setOnClickListener(v -> showFriendSettings());
        bar.addView(dots);
        root.addView(bar);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setBackgroundColor(cardColor());
        head.setPadding(dp(20), dp(16), dp(20), dp(24));
        ImageView av = avatarView(c, 88);
        av.setLayoutParams(new LinearLayout.LayoutParams(dp(88), dp(88)));
        head.addView(av);
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(dp(18), 0, 0, 0);
        names.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        names.addView(tv(displayName(c), 20, TEXT, true));
        TextView nick = tv("昵称：" + c.name, 14, GREY, false);
        nick.setPadding(0, dp(8), 0, 0);
        names.addView(nick);
        TextView wxid = tv("微信号：niannian_" + c.id, 14, GREY, false);
        wxid.setPadding(0, dp(4), 0, 0);
        names.addView(wxid);
        head.addView(names);
        box.addView(head);

        box.addView(infoRow("换头像", "点头像看大图", v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try { startActivityForResult(intent, 1008); }
            catch (Exception e) { toast("相册打不开"); }
        }));
        box.addView(infoRow("朋友资料", "", v -> showRemark()));
        String tag = prefs.getString("tag_" + c.id, "");
        LinearLayout tagRow = new LinearLayout(this);
        tagRow.setOrientation(LinearLayout.HORIZONTAL);
        tagRow.setBackgroundColor(cardColor());
        tagRow.setPadding(dp(18), dp(17), dp(18), dp(17));
        TextView tagLabel = tv("标签", 16, TEXT, false);
        tagLabel.setLayoutParams(new LinearLayout.LayoutParams(dp(90), ViewGroup.LayoutParams.WRAP_CONTENT));
        tagRow.addView(tagLabel);
        tagRow.addView(tv(tag.isEmpty() ? "小猫朋友" : tag, 16, TEXT, false));
        box.addView(tagRow);
        box.addView(sectionGap());

        LinearLayout momentsRow = new LinearLayout(this);
        momentsRow.setOrientation(LinearLayout.HORIZONTAL);
        momentsRow.setGravity(Gravity.CENTER_VERTICAL);
        momentsRow.setBackgroundColor(cardColor());
        momentsRow.setPadding(dp(18), dp(16), dp(18), dp(16));
        TextView mt = tv("朋友圈", 16, TEXT, false);
        mt.setLayoutParams(new LinearLayout.LayoutParams(dp(90), ViewGroup.LayoutParams.WRAP_CONTENT));
        momentsRow.addView(mt);
        // 缩略图只用这只猫真实发过的朋友圈配图（网上真实图），没有就不放，不拿 AI 图凑
        int thumbCount = 0;
        for (String[] post : catPosts(c)) {
            if (thumbCount >= 3 || post[4].isEmpty()) continue;
            ImageView thumb = new ImageView(this);
            thumb.setImageURI(Uri.parse(post[4]));
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(56), dp(56));
            tp.rightMargin = dp(6);
            thumb.setLayoutParams(tp);
            momentsRow.addView(thumb);
            thumbCount++;
        }
        TextView arrow = tv("›", 18, GREY, false);
        arrow.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        arrow.setGravity(Gravity.END);
        momentsRow.addView(arrow);
        momentsRow.setOnClickListener(v -> {
            momentsFromNotices = false;
            // 从朋友圈进主页再看他的朋友圈时，保住回全部朋友圈的滚动位置不被消费
            int keepY = momentsRestoreY;
            momentsRestoreY = -1;
            showMomentsOf(c);
            if (profileFromMoments) momentsRestoreY = keepY;
        });
        box.addView(momentsRow);
        box.addView(sectionGap());

        TextView sendMsg = tv("💬  发消息", 17, Color.rgb(70, 90, 120), false);
        sendMsg.setGravity(Gravity.CENTER);
        sendMsg.setBackgroundColor(cardColor());
        sendMsg.setPadding(0, dp(17), 0, dp(17));
        sendMsg.setOnClickListener(v -> { profileFromMoments = false; openChat(c); });
        box.addView(sendMsg);
        TextView call = tv("📞  音视频通话", 17, Color.rgb(70, 90, 120), false);
        call.setGravity(Gravity.CENTER);
        call.setBackgroundColor(cardColor());
        call.setPadding(0, dp(17), 0, dp(17));
        call.setOnClickListener(v -> toast("小猫还不会打电话，先发消息嘛"));
        box.addView(call);
        scrollBox(root, box);
        setRoot(root);
    }

    private void showFriendSettings() {
        screen = "friendsettings";
        Contact c = current;
        LinearLayout root = infoPageRoot("朋友设置");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(infoRow("设置朋友资料", displayName(c), v -> showRemark()));
        box.addView(infoRow("朋友权限", "", v -> toast("小猫的朋友圈都对你公开")));
        box.addView(sectionGap());
        box.addView(infoRow("把他(她)推荐给朋友", "", v -> toast("小猫只陪你一个人")));
        box.addView(infoRow("添加到桌面", "", v -> toast("长按桌面添加念念小组件就好啦")));
        box.addView(sectionGap());
        box.addView(switchRow("设为星标朋友", "star_" + c.id, false));
        box.addView(sectionGap());
        box.addView(switchRow("加入黑名单", "blacklist_" + c.id, false));
        box.addView(infoRow("投诉", "", v -> toast("小猫很乖的，不用投诉啦")));
        box.addView(sectionGap());
        TextView delete = tv("删除", 16, Color.rgb(230, 60, 60), false);
        delete.setGravity(Gravity.CENTER);
        delete.setBackgroundColor(cardColor());
        delete.setPadding(0, dp(17), 0, dp(17));
        delete.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage("确定删除" + displayName(c) + "吗？可以在「我」里把小猫找回来。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (d, w) -> {
                    prefs.edit().putBoolean("deleted_" + c.id, true).apply();
                    toast("删掉啦");
                    showList();
                })
                .show());
        box.addView(delete);
        scrollBox(root, box);
        setRoot(root);
    }

    private void showRemark() {
        screen = "remark";
        Contact c = current;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackgroundWhite());
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(16), dp(12), dp(16), dp(12));
        TextView cancel = tv("取消", 16, TEXT, false);
        cancel.setOnClickListener(v -> goBack());
        bar.addView(cancel);
        TextView spacer = tv("", 16, TEXT, false);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(spacer);
        TextView done = tv("完成", 15, Color.WHITE, true);
        done.setGravity(Gravity.CENTER);
        done.setBackground(round(GREEN, 6));
        done.setLayoutParams(new LinearLayout.LayoutParams(dp(62), dp(36)));
        bar.addView(done);
        root.addView(bar);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), dp(20));
        TextView title = tv("设置备注", 26, TEXT, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(18), 0, dp(26));
        box.addView(title);

        box.addView(tv("备注名", 14, GREY, false));
        EditText remark = remarkField(displayName(c));
        box.addView(remark);
        TextView nick = tv(c.name + " ↖", 14, Color.rgb(70, 90, 120), false);
        nick.setPadding(dp(4), dp(8), 0, dp(18));
        box.addView(nick);

        box.addView(tv("电话", 14, GREY, false));
        EditText phone = remarkField(prefs.getString("phone_" + c.id, ""));
        phone.setHint("＋ 添加电话");
        box.addView(phone);
        TextView gap1 = tv("", 10, TEXT, false);
        gap1.setPadding(0, dp(8), 0, 0);
        box.addView(gap1);

        box.addView(tv("标签", 14, GREY, false));
        EditText tag = remarkField(prefs.getString("tag_" + c.id, ""));
        tag.setHint("添加标签");
        box.addView(tag);
        TextView gap2 = tv("", 10, TEXT, false);
        gap2.setPadding(0, dp(8), 0, 0);
        box.addView(gap2);

        box.addView(tv("备忘", 14, GREY, false));
        EditText note = remarkField(prefs.getString("note_" + c.id, ""));
        note.setHint("添加文字");
        box.addView(note);
        TextView gap3 = tv("", 10, TEXT, false);
        gap3.setPadding(0, dp(8), 0, 0);
        box.addView(gap3);

        box.addView(tv("照片", 14, GREY, false));
        String photoUri = prefs.getString("remark_photo_" + c.id, "");
        if (!photoUri.isEmpty()) {
            ImageView photo = new ImageView(this);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            photo.setImageURI(Uri.parse(photoUri));
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(120), dp(120));
            pp.topMargin = dp(10);
            photo.setLayoutParams(pp);
            box.addView(photo);
        }
        TextView addPhoto = tv("＋\n添加照片", 15, Color.rgb(70, 90, 120), false);
        addPhoto.setGravity(Gravity.CENTER);
        addPhoto.setBackground(round(Color.rgb(247, 247, 247), 10));
        LinearLayout.LayoutParams app = new LinearLayout.LayoutParams(dp(120), dp(120));
        app.topMargin = dp(10);
        addPhoto.setLayoutParams(app);
        addPhoto.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try { startActivityForResult(intent, 1005); }
            catch (Exception e) { toast("相册打不开"); }
        });
        box.addView(addPhoto);

        done.setOnClickListener(v -> {
            String r = remark.getText().toString().trim();
            prefs.edit()
                    .putString("remark_" + c.id, r.equals(c.name) ? "" : r)
                    .putString("phone_" + c.id, phone.getText().toString().trim())
                    .putString("tag_" + c.id, tag.getText().toString().trim())
                    .putString("note_" + c.id, note.getText().toString().trim())
                    .apply();
            toast("保存好啦");
            showProfile();
        });
        scrollBox(root, box);
        setRoot(root);
    }

    private EditText remarkField(String value) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setTextSize(16);
        e.setBackground(round(Color.rgb(247, 247, 247), 10));
        e.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(8);
        e.setLayoutParams(p);
        return e;
    }

    // ================= 发现-游戏 =================
    private int gameToken = 0;
    private boolean gameEntryAlt = false;
    private final android.os.Handler gameHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private final Random gameRnd = new Random();
    // 翻翻乐牌面：怡宝素材里裁的像素图标，不用联系人头像/朋友圈图片
    private static final int[] GAME_MEMORY_FACES = {
            R.drawable.game_px_heart, R.drawable.game_px_ghost, R.drawable.game_px_starface,
            R.drawable.game_px_candy, R.drawable.game_px_cake, R.drawable.game_px_moon,
            R.drawable.game_px_mushroom, R.drawable.game_px_planet, R.drawable.game_px_clover,
            R.drawable.game_px_gameboy};

    // ===== 特殊关（2026-12-27 新增 5 关，已并入各游戏关卡序列：翻翻乐10/11、2048·10、叠叠乐10、扫雷10，第9关后面往后加）=====
    private static final String[] WEEKLY_NAMES = {
            "翻翻乐 · 闪电偷看", "翻翻乐 · 连错洗牌", "2048 · 幸运四",
            "叠叠乐 · 窄塔挑战", "扫雷 · 无旗之夜"};
    private static final String[] WEEKLY_RULES = {
            "只偷看 0.45 秒，75 秒内配完 10 对",
            "连错两次，未配对的牌会被洗牌",
            "新数字永远是 4，合成 512 通关",
            "方块变窄开局，完美对齐长得更多，叠 14 层",
            "不能插旗，12 颗雷靠记忆挖完"};


    // 游戏厅定版色板（DESIGN-NOTES 第十一节）：灰蓝网感。怡宝不喜欢偏黄白的
    // 奶油底，弃暖奶白+豆沙粉；灰蓝底60/半透明浅蓝白毛玻璃卡30/淡蓝点缀10，
    // 灰全部带冷色温（蓝灰），点缀与底同色相，不再随手调 rgb
    private static int GAME_BG = Color.rgb(221, 231, 239);      // #DDE7EF 灰蓝底
    // #F8FBFD 75% 不透明：半透明浅蓝白，波点底纹隐约透出=毛玻璃感
    private static int GAME_GLASS = Color.argb(191, 248, 251, 253);
    private static int GAME_INK = Color.rgb(38, 49, 61);        // #26313D 蓝黑墨
    private static int GAME_MUTED = Color.rgb(82, 104, 124);    // #52687C
    private static int GAME_FAINT = Color.rgb(147, 166, 182);   // #93A6B6
    private static int GAME_ACCENT = Color.rgb(110, 147, 176);  // #6E93B0 淡蓝点缀
    private static int GAME_ACCENT_DEEP = Color.rgb(70, 106, 134); // #466A86
    private static int GAME_ACCENT_SOFT = Color.rgb(214, 228, 238); // #D6E4EE
    private static int GAME_GREY_SOFT = Color.rgb(232, 238, 243); // #E8EEF3
    private static int GAME_LINE = Color.rgb(195, 210, 222);    // #C3D2DE
    private static int GAME_TRACK = Color.rgb(74, 93, 110);     // #4A5D6E
    private static int GAME_ON_DARK = Color.rgb(201, 214, 225); // #C9D6E1 深卡次级字

    /** 灰蓝底 + 极淡蓝灰波点平铺背景（网感）。 */
    private Drawable gameBg() {
        if (glassTheme()) return pageBackground(); // 水纹/冰雪/雾紫/薄荷质感跟随主题
        int tile = dp(56);
        android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(
                tile, tile, android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas cv = new android.graphics.Canvas(bmp);
        cv.drawColor(GAME_BG);
        android.graphics.Paint pt = new android.graphics.Paint(
                android.graphics.Paint.ANTI_ALIAS_FLAG);
        // 只留一色极淡蓝灰波点，比底深一档（参考截图的灰蓝波点底）
        pt.setColor(GAME_LINE);
        cv.drawCircle(tile * 0.25f, tile * 0.25f, dp(2), pt);
        cv.drawCircle(tile * 0.75f, tile * 0.75f, dp(2), pt);
        android.graphics.drawable.BitmapDrawable d =
                new android.graphics.drawable.BitmapDrawable(getResources(), bmp);
        d.setTileModeXY(android.graphics.Shader.TileMode.REPEAT,
                android.graphics.Shader.TileMode.REPEAT);
        return d;
    }

    private ImageView gameSticker(int icon, int sizeDp, float rotate) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(icon);
        // 像素贴纸关平滑过滤，边缘才锐利不糊
        if (iv.getDrawable() != null) iv.getDrawable().setFilterBitmap(false);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setRotation(rotate);
        iv.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return iv;
    }

    /** 一排像素贴纸装饰，居中错落。 */
    private void gameDecoRow(LinearLayout parent, int... icons) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(10);
        row.setLayoutParams(rp);
        float[] rots = {-8, 6, -4, 8, -6, 5};
        for (int i = 0; i < icons.length; i++) {
            ImageView iv = gameSticker(icons[i], 30, rots[i % rots.length]);
            LinearLayout.LayoutParams ip = (LinearLayout.LayoutParams) iv.getLayoutParams();
            if (i > 0) ip.leftMargin = dp(14);
            row.addView(iv);
        }
        parent.addView(row);
    }

    private TextView gameMicro(String text) {
        TextView t = tv(text, 11, GAME_FAINT, true);
        t.setLetterSpacing(0.18f);
        return t;
    }

    private void gameVibrate(long ms) {
        try {
            android.os.Vibrator v = (android.os.Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v != null) v.vibrate(android.os.VibrationEffect.createOneShot(
                    ms, android.os.VibrationEffect.DEFAULT_AMPLITUDE));
        } catch (Exception ignored) {}
    }

    private void gamePop(View v) {
        if (v == null) return;
        v.setScaleX(0.82f); v.setScaleY(0.82f);
        v.animate().scaleX(1.07f).scaleY(1.07f).setDuration(110)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(90).start())
                .start();
    }

    private GradientDrawable gameCard(int color, float radius, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radius));
        if (strokeColor != 0) g.setStroke(dp(1), strokeColor);
        return g;
    }

    private TextView gameBtn(String text, boolean primary, View.OnClickListener click) {
        TextView b = tv(text, 15, primary ? Color.WHITE : GAME_INK, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(22), dp(12), dp(22), dp(12));
        b.setBackground(gameCard(primary ? GAME_INK : GAME_GLASS, 999,
                primary ? 0 : GAME_ACCENT));
        b.setElevation(dp(2));
        b.setOnClickListener(v -> { gamePop(v); click.onClick(v); });
        return b;
    }

    private LinearLayout gameStatPill(String label, String value) {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setGravity(Gravity.CENTER);
        p.setBackground(gameCard(GAME_GLASS, 14, GAME_LINE));
        p.setPadding(dp(6), dp(9), dp(6), dp(9));
        TextView l = tv(label, 11, GAME_MUTED, false);
        l.setGravity(Gravity.CENTER);
        TextView val = tv(value, 17, GAME_INK, true);
        val.setGravity(Gravity.CENTER);
        p.addView(l); p.addView(val);
        p.setTag(val);
        return p;
    }

    private void gameSetStat(LinearLayout pill, String value) {
        ((TextView) pill.getTag()).setText(value);
    }

    /** 小猫陪玩气泡，返回可更新文案的 TextView。 */
    private TextView gameCatBar(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(14);
        row.setLayoutParams(rp);
        row.addView(gameSticker(R.drawable.game_px_pxcat, 32, -3));
        TextView bubble = tv("念念陪你玩，输了不许哭鼻子哦", 14, GAME_INK, false);
        bubble.setBackground(gameCard(GAME_GLASS, 16, GAME_LINE));
        bubble.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        bp.leftMargin = dp(10);
        bubble.setLayoutParams(bp);
        row.addView(bubble);
        parent.addView(row);
        return bubble;
    }

    private void gameSay(TextView bubble, String[] pool) {
        if (bubble == null || pool.length == 0) return;
        bubble.setText(pool[gameRnd.nextInt(pool.length)]);
        gamePop(bubble);
    }

    private LinearLayout gameShell(String title) {
        screen = "game";
        gameToken++;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(gameBg());
        root.addView(topBar(title, true, null, ""));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(14), dp(18), dp(18));
        // 页头只留一句具体中文提示，左对齐；不放假英文和贴纸排
        String hint = "点卡片开始玩";
        if (title.contains("翻翻")) hint = "记住牌面，在步数内把它们配成对";
        else if (title.contains("2048")) hint = "滑动合并相同数字，步数内合到目标";
        else if (title.contains("叠叠")) hint = "点屏幕落下方块，叠得越高越好";
        else if (title.contains("扫雷")) hint = "长按插旗，限时内挖开所有空地";
        TextView hintTv = tv(hint, 13, GAME_MUTED, false);
        content.addView(hintTv);
        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(1, dp(14)));
        content.addView(spacer);
        content.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        root.addView(content);
        setRoot(root);
        return content;
    }

    private LinearLayout gameStatRow(LinearLayout parent, LinearLayout... pills) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < pills.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) p.leftMargin = dp(10);
            pills[i].setLayoutParams(p);
            row.addView(pills[i]);
        }
        parent.addView(row);
        return row;
    }

    private void gameChips(LinearLayout parent, String[] names, int selected,
                           java.util.function.IntConsumer onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(12);
        row.setLayoutParams(rp);
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            TextView chip = tv(names[i], 13, i == selected ? Color.WHITE : GAME_INK, i == selected);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(17), dp(8), dp(17), dp(8));
            chip.setBackground(gameCard(i == selected ? GAME_INK : GAME_GLASS,
                    999, i == selected ? 0 : GAME_LINE));
            chip.setElevation(dp(1));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) cp.leftMargin = dp(8);
            chip.setLayoutParams(cp);
            chip.setOnClickListener(v -> onPick.accept(idx));
            row.addView(chip);
        }
        parent.addView(row);
    }

    private void gameCelebrate(String title, String msg, Runnable again) {
        gameCelebrate(title, msg, "再来一局", again);
    }

    private void gameCelebrate(String title, String msg, String againLabel, Runnable again) {
        gameVibrate(60);
        gameHandler.postDelayed(() -> gameVibrate(60), 140);
        gameHandler.postDelayed(() -> gameVibrate(120), 300);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton(againLabel, (d, w) -> again.run())
                .setNegativeButton("回游戏列表", (d, w) -> showGames())
                .setCancelable(true)
                .show();
    }

    private int gameBoardDp() {
        int w = getResources().getDisplayMetrics().widthPixels;
        return Math.min(w - dp(36), dp(380));
    }

    // ===== 闯关进度 / 收集册（持久化）=====
    private static final int[] GAME_STICKERS = {
            R.drawable.game_px_heart, R.drawable.game_px_gameboy, R.drawable.game_px_ghost,
            R.drawable.game_px_pxcat, R.drawable.game_px_starface, R.drawable.game_px_bomb,
            R.drawable.game_px_moon, R.drawable.game_px_cake, R.drawable.game_px_candy,
            R.drawable.game_px_polkaheart, R.drawable.game_px_heartin, R.drawable.game_px_bow,
            R.drawable.game_px_clover, R.drawable.game_px_sparkle, R.drawable.game_px_bigheart,
            R.drawable.game_px_mushroom, R.drawable.game_px_trophy, R.drawable.game_px_planet,
            R.drawable.game_px_doubleheart, R.drawable.game_px_pxpolkaheart,
            R.drawable.game_px_polkastar, R.drawable.game_px_staroutline,
            R.drawable.game_px_music, R.drawable.game_px_headphone,
            R.drawable.game_px_diamond, R.drawable.game_px_lightning};
    private static final String[] GAME_STICKER_NAMES = {
            "像素爱心", "小游戏机", "小幽灵", "像素小猫", "星星脸", "小炸弹", "月亮", "蛋糕",
            "糖果", "波点爱心", "心中有心", "蝴蝶结", "四叶草", "闪光", "大爱心", "蘑菇",
            "奖杯", "小星球", "双线爱心", "波点像素心", "波点星星", "描边星星", "音符",
            "耳机", "钻石", "闪电"};

    private int progUnlocked(String game) {
        return Math.max(1, prefs.getInt("prog_" + game + "_unlocked", 1));
    }

    private int progStars(String game, int stage) {
        String[] parts = prefs.getString("prog_" + game + "_stars", "").split(",");
        if (stage - 1 < parts.length && !parts[stage - 1].isEmpty()) {
            try { return Integer.parseInt(parts[stage - 1]); } catch (Exception ignored) {}
        }
        return 0;
    }

    private int progTotalStars() {
        int total = 0;
        for (String g : new String[]{"memory", "stack", "mine", "merge"}) {
            for (String part : prefs.getString("prog_" + g + "_stars", "").split(",")) {
                if (!part.isEmpty()) {
                    try { total += Integer.parseInt(part); } catch (Exception ignored) {}
                }
            }
        }
        return total;
    }

    private java.util.Set<Integer> collectionSet() {
        java.util.Set<Integer> set = new java.util.HashSet<>();
        for (String part : prefs.getString("game_collection", "").split(",")) {
            if (!part.isEmpty()) {
                try { set.add(Integer.parseInt(part)); } catch (Exception ignored) {}
            }
        }
        return set;
    }

    /** 通关记录：星级、解锁下一关、首次通关该关掉一张新贴纸。返回新贴纸下标，-1 无。 */
    private int progClear(String game, int stage, int stars) {
        stars = Math.max(0, Math.min(3, stars));
        stage = Math.max(1, stage);
        int oldStars = progStars(game, stage);
        String[] parts = prefs.getString("prog_" + game + "_stars", "").split(",", -1);
        java.util.List<String> list = new java.util.ArrayList<>(java.util.Arrays.asList(parts));
        while (list.size() < stage) list.add("");
        list.set(stage - 1, String.valueOf(Math.max(oldStars, stars)));
        int newSticker = -1;
        java.util.Set<Integer> coll = collectionSet();
        if (oldStars == 0 && coll.size() < GAME_STICKERS.length) {
            for (int i = 0; i < GAME_STICKERS.length; i++) {
                if (!coll.contains(i)) { newSticker = i; coll.add(i); break; }
            }
        }
        StringBuilder collStr = new StringBuilder();
        for (int i : coll) { if (collStr.length() > 0) collStr.append(","); collStr.append(i); }
        prefs.edit()
                .putString("prog_" + game + "_stars", String.join(",", list))
                .putInt("prog_" + game + "_unlocked",
                        Math.max(progUnlocked(game), stage + 1))
                .putString("game_collection", collStr.toString())
                .apply();
        if (oldStars == 0) eventLog("game_clear", game + "_" + stage, stars + "星");
        return newSticker;
    }

    private String starText(int stars) {
        return stars >= 3 ? "★★★" : stars == 2 ? "★★☆" : stars == 1 ? "★☆☆" : "☆☆☆";
    }

    /** 关卡切换条：◀ 第 N 关 ★★☆ ▶（未解锁的下一关点不动） */
    private void gameStageBar(LinearLayout parent, String game, int stage,
                              java.util.function.IntConsumer onPick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(12);
        row.setLayoutParams(rp);
        TextView prev = gameBtn("◀", false, v -> { if (stage > 1) onPick.accept(stage - 1); });
        prev.setAlpha(stage > 1 ? 1f : 0.35f);
        row.addView(prev);
        TextView label = tv("第 " + stage + " 关  " + starText(progStars(game, stage)),
                15, GAME_INK, true);
        label.setGravity(Gravity.CENTER);
        label.setBackground(gameCard(GAME_ACCENT_SOFT, 999, 0));
        label.setPadding(dp(18), dp(9), dp(18), dp(9));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(10); lp.rightMargin = dp(10);
        label.setLayoutParams(lp);
        row.addView(label);
        boolean canNext = stage < progUnlocked(game);
        TextView next = gameBtn("▶", false, v -> {
            if (canNext) onPick.accept(stage + 1);
            else toast("先通关这一关才能去下一关哦");
        });
        next.setAlpha(canNext ? 1f : 0.35f);
        row.addView(next);
        parent.addView(row);
    }

    /** 收集册：像素贴纸 + 2048 数字里程碑。 */
    private void showCollection() {
        screen = "game";
        gameToken++;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(gameBg());
        root.addView(topBar("收集册", true, null, ""));
        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(18), dp(20), dp(24));
        java.util.Set<Integer> coll = collectionSet();
        TextView head = tv("贴纸收集册", 24, GAME_INK, true);
        box.addView(head);
        TextView sub = tv("已收集 " + coll.size() + " / " + GAME_STICKERS.length
                + " 张，每通关一个新关卡掉一张", 13, GAME_MUTED, false);
        sub.setPadding(0, dp(4), 0, dp(14));
        box.addView(sub);
        int cols = 4;
        for (int r = 0; r * cols < GAME_STICKERS.length; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            if (r > 0) {
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.topMargin = dp(10);
                row.setLayoutParams(rp);
            }
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                LinearLayout cellBox = new LinearLayout(this);
                cellBox.setOrientation(LinearLayout.VERTICAL);
                cellBox.setGravity(Gravity.CENTER);
                cellBox.setBackground(gameCard(GAME_GLASS, 16, GAME_LINE));
                cellBox.setPadding(dp(6), dp(10), dp(6), dp(8));
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                if (c > 0) cp.leftMargin = dp(10);
                cellBox.setLayoutParams(cp);
                if (idx < GAME_STICKERS.length) {
                    boolean got = coll.contains(idx);
                    ImageView iv = gameSticker(GAME_STICKERS[idx], 44, 0);
                    if (!got) { iv.setAlpha(0.16f); iv.setColorFilter(Color.rgb(120, 120, 120)); }
                    cellBox.addView(iv);
                    TextView nm = tv(got ? GAME_STICKER_NAMES[idx] : "还没拿到",
                            11, got ? GAME_INK : GAME_FAINT, got);
                    nm.setGravity(Gravity.CENTER);
                    nm.setPadding(0, dp(5), 0, 0);
                    cellBox.addView(nm);
                }
                row.addView(cellBox);
            }
            box.addView(row);
        }
        // 2048 数字里程碑收集
        TextView dexHead = tv("2048 数字里程碑", 18, GAME_INK, true);
        dexHead.setPadding(0, dp(22), 0, dp(4));
        box.addView(dexHead);
        int dexMax = prefs.getInt("prog_merge_dex", 0);
        TextView dexSub = tv("合成出过的数字都会记在这里，已收集 "
                + Math.min(12, Math.max(0, dexMax)) + " / 12 个", 13, GAME_MUTED, false);
        dexSub.setPadding(0, 0, 0, dp(10));
        box.addView(dexSub);
        LinearLayout dexCard = new LinearLayout(this);
        dexCard.setOrientation(LinearLayout.VERTICAL);
        dexCard.setBackground(gameCard(GAME_GLASS, 20, GAME_LINE));
        dexCard.setPadding(dp(16), dp(12), dp(16), dp(12));
        // 里程碑排成 4 列数字格，不用符号前缀的长列表
        for (int r = 0; r < 3; r++) {
            LinearLayout drow = new LinearLayout(this);
            drow.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 4; c++) {
                int lv = r * 4 + c + 1;
                boolean got = lv <= dexMax;
                TextView cell = tv(got ? String.valueOf(1 << lv) : "·",
                        15, got ? GAME_INK : GAME_FAINT, got);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(0, dp(7), 0, dp(7));
                cell.setLayoutParams(new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                drow.addView(cell);
            }
            dexCard.addView(drow);
        }
        box.addView(dexCard);
        scroll.addView(box);
        root.addView(scroll);
        setRoot(root);
    }

    private int progGameStars(String game) {
        int total = 0;
        for (String part : prefs.getString("prog_" + game + "_stars", "").split(",")) {
            if (!part.isEmpty()) {
                try { total += Integer.parseInt(part); } catch (Exception ignored) {}
            }
        }
        return total;
    }

    /** 胶囊标签：玩法/状态小标签，韩系排版的氛围件。 */
    private TextView gameCapsule(String text, int bg, int fg) {
        TextView t = tv(text, 11, fg, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), dp(4), dp(10), dp(4));
        t.setBackground(gameCard(bg, 999, 0));
        return t;
    }

    /** 细进度条：把星星/贴纸收集变成可视长度。 */
    private LinearLayout gameProgress(float frac, int track, int fill) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackground(gameCard(track, 999, 0));
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(6)));
        View f = new View(this);
        f.setBackground(gameCard(fill, 999, 0));
        float w = Math.max(0.02f, Math.min(1f, frac));
        f.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, w));
        View rest = new View(this);
        rest.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f - w));
        bar.addView(f); bar.addView(rest);
        return bar;
    }

    private void showGames() {
        screen = "games";
        gameToken++;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(gameBg());
        root.addView(topBar("游戏", true, null, ""));
        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(20), dp(20), dp(32));

        // 标题区：大标题 + 一句真实说明，不放假英文和徽章
        TextView title = tv("小猫游戏厅", 34, GAME_INK, true);
        box.addView(title);
        TextView titleSub = tv("四个小游戏，离线也能玩。点卡片开始，右边选关刷星。",
                13, GAME_MUTED, false);
        titleSub.setPadding(0, dp(6), 0, 0);
        titleSub.setLineSpacing(0, 1.5f);
        box.addView(titleSub);

        // 黑色主视觉卡：一屏一个锚点，放总星大数字 + 贴纸进度，点开收集册
        int totalStars = progTotalStars();
        int stickerGot = collectionSet().size();
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setBackground(gameCard(GAME_INK, 24, 0));
        hero.setPadding(dp(20), dp(18), dp(16), dp(18));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = dp(18);
        hero.setLayoutParams(hp);
        LinearLayout heroTexts = new LinearLayout(this);
        heroTexts.setOrientation(LinearLayout.VERTICAL);
        heroTexts.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView heroLabel = tv("闯关进度", 12, GAME_ON_DARK, false);
        heroTexts.addView(heroLabel);
        LinearLayout starRow = new LinearLayout(this);
        starRow.setOrientation(LinearLayout.HORIZONTAL);
        starRow.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams srp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srp.topMargin = dp(8);
        starRow.setLayoutParams(srp);
        starRow.addView(tv("★ " + totalStars, 38, Color.WHITE, true));
        TextView starUnit = tv("  颗星星", 13, GAME_ON_DARK, false);
        starUnit.setPadding(0, 0, 0, dp(8));
        starRow.addView(starUnit);
        heroTexts.addView(starRow);
        LinearLayout stickerBar = gameProgress(
                (float) stickerGot / GAME_STICKERS.length,
                GAME_TRACK, GAME_ACCENT);
        LinearLayout.LayoutParams sbp = (LinearLayout.LayoutParams)
                stickerBar.getLayoutParams();
        sbp.topMargin = dp(12);
        sbp.rightMargin = dp(14);
        heroTexts.addView(stickerBar);
        TextView stickerLine = tv("贴纸 " + stickerGot + " / "
                + GAME_STICKERS.length + " 张，点开看收集册", 12,
                GAME_ON_DARK, false);
        stickerLine.setPadding(0, dp(8), 0, 0);
        heroTexts.addView(stickerLine);
        hero.addView(heroTexts);
        // 右侧不放装饰窗，放真实结论：还差几张贴纸集齐
        LinearLayout heroSide = new LinearLayout(this);
        heroSide.setOrientation(LinearLayout.VERTICAL);
        heroSide.setGravity(Gravity.END | Gravity.BOTTOM);
        int stickerLeft = GAME_STICKERS.length - stickerGot;
        TextView sideBig = tv(stickerLeft > 0 ? String.valueOf(stickerLeft) : "齐了",
                30, Color.WHITE, true);
        sideBig.setGravity(Gravity.END);
        heroSide.addView(sideBig);
        TextView sideSmall = tv(stickerLeft > 0 ? "张贴纸待收集" : "贴纸全收集",
                11, GAME_ON_DARK, false);
        sideSmall.setGravity(Gravity.END);
        heroSide.addView(sideSmall);
        hero.addView(heroSide);
        hero.setOnClickListener(v -> { gamePop(hero); showCollection(); });
        box.addView(hero);

        // 区块标题行 + 细线
        LinearLayout secRow = new LinearLayout(this);
        secRow.setOrientation(LinearLayout.HORIZONTAL);
        secRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams secp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        secp.topMargin = dp(26);
        secp.bottomMargin = dp(14);
        secRow.setLayoutParams(secp);
        TextView secTitle = tv("全部游戏", 17, GAME_INK, true);
        secRow.addView(secTitle);
        View secLine = new View(this);
        secLine.setBackgroundColor(GAME_LINE);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, dp(1), 1);
        slp.leftMargin = dp(12); slp.rightMargin = dp(12);
        secLine.setLayoutParams(slp);
        secRow.addView(secLine);
        secRow.addView(tv("点右边选关", 13, GAME_MUTED, false));
        box.addView(secRow);

        box.addView(gameEntry(1, "memory", R.drawable.game_px_pxcat, "小猫翻翻乐",
                "翻牌配对", v -> showMemoryGame(progUnlocked("memory"))));
        box.addView(gameEntry(2, "merge", 0, "2048",
                "合并数字", v -> show2048Game(progUnlocked("merge"))));
        box.addView(gameEntry(3, "stack", 0, "叠叠乐",
                "叠方块", v -> showStackGame(progUnlocked("stack"))));
        box.addView(gameEntry(4, "mine", R.drawable.game_px_bomb, "小猫扫雷",
                "找地雷", v -> showMineGame(progUnlocked("mine"))));

        scroll.addView(box);
        root.addView(scroll);
        setRoot(root);
    }

    private LinearLayout gameEntry(int no, String game, int icon, String name, String desc,
                                   View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(gameCard(GAME_GLASS, 20, GAME_LINE));
        card.setPadding(dp(16), dp(16), dp(10), dp(16));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.bottomMargin = dp(12);
        card.setLayoutParams(cp);

        // 图标砖全统一：64dp、圆角16、同一浅粉底，不交替换色
        FrameLayout tile = new FrameLayout(this);
        tile.setBackground(gameCard(GAME_ACCENT_SOFT, 16, 0));
        tile.setLayoutParams(new LinearLayout.LayoutParams(dp(64), dp(64)));
        if ("merge".equals(game)) {
            TextView num = tv("2048", 18, GAME_INK, true);
            num.setGravity(Gravity.CENTER);
            num.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            tile.addView(num);
        } else if ("stack".equals(game)) {
            LinearLayout bars = new LinearLayout(this);
            bars.setOrientation(LinearLayout.VERTICAL);
            bars.setGravity(Gravity.CENTER);
            bars.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            int[] widths = {24, 34, 44};
            int[] colors = {GAME_ACCENT, GAME_FAINT, GAME_INK};
            for (int i = 0; i < 3; i++) {
                View bar = new View(this);
                bar.setBackground(gameCard(colors[i], 4, 0));
                LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(widths[i]), dp(11));
                if (i > 0) bp.topMargin = dp(5);
                bar.setLayoutParams(bp);
                bars.addView(bar);
            }
            tile.addView(bars);
        } else {
            ImageView tileIcon = new ImageView(this);
            tileIcon.setImageResource(icon);
            tileIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            tileIcon.setPadding(dp(12), dp(12), dp(12), dp(12));
            if (tileIcon.getDrawable() != null) tileIcon.getDrawable().setFilterBitmap(false);
            tileIcon.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            tile.addView(tileIcon);
        }
        card.addView(tile);

        int unlocked = progUnlocked(game);
        int stars = progGameStars(game);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        tp.leftMargin = dp(16);
        texts.setLayoutParams(tp);
        TextView nameTv = tv(name, 20, GAME_INK, true);
        texts.addView(nameTv);
        TextView sub = tv("第 " + unlocked + " 关 · " + gameStageRule(game, unlocked),
                12, GAME_MUTED, false);
        sub.setPadding(0, dp(3), 0, 0);
        texts.addView(sub);
        // 星星进度条 + 星数
        LinearLayout progRow = new LinearLayout(this);
        progRow.setOrientation(LinearLayout.HORIZONTAL);
        progRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams prp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        prp.topMargin = dp(9);
        progRow.setLayoutParams(prp);
        LinearLayout bar = gameProgress(
                (float) stars / Math.max(3, unlocked * 3),
                GAME_GREY_SOFT, GAME_ACCENT);
        LinearLayout.LayoutParams barp = (LinearLayout.LayoutParams) bar.getLayoutParams();
        barp.width = 0; barp.weight = 1;
        progRow.addView(bar);
        TextView starTv = tv("  ★ " + stars, 13, GAME_INK, true);
        progRow.addView(starTv);
        texts.addView(progRow);
        card.addView(texts);

        // 右边选关入口：直接写字，不用泛用闪光图标
        TextView stageBtn = tv("选关", 14, GAME_ACCENT_DEEP, true);
        stageBtn.setGravity(Gravity.CENTER);
        stageBtn.setPadding(dp(14), dp(9), dp(14), dp(9));
        stageBtn.setBackground(gameCard(GAME_ACCENT_SOFT, 999, 0));
        LinearLayout.LayoutParams sbp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sbp2.leftMargin = dp(10);
        stageBtn.setLayoutParams(sbp2);
        stageBtn.setOnClickListener(v -> { gamePop(stageBtn); showStageSelect(game); });
        card.addView(stageBtn);
        card.setOnClickListener(v -> { gamePop(card); click.onClick(v); });
        return card;
    }

    // ---------- 选关页：每关星星/最佳/限制，未解锁灰掉 ----------
    private String gameDisplayName(String game) {
        switch (game) {
            case "memory": return "小猫翻翻乐";
            case "merge": return "2048";
            case "stack": return "叠叠乐";
            default: return "小猫扫雷";
        }
    }

    private String gameStageRule(String game, int stage) {
        // 特殊关已并入序列，选关页直接标名字和规则
        if ("memory".equals(game) && stage == 10) return "闪电偷看 · " + WEEKLY_RULES[0];
        if ("memory".equals(game) && stage == 11) return "连错洗牌 · " + WEEKLY_RULES[1];
        if ("merge".equals(game) && stage == 10) return "幸运四 · " + WEEKLY_RULES[2];
        if ("stack".equals(game) && stage == 10) return "窄塔挑战 · " + WEEKLY_RULES[3];
        if ("mine".equals(game) && stage == 10) return "无旗之夜 · " + WEEKLY_RULES[4];
        switch (game) {
            case "memory": {
                int cols = stage == 1 ? 3 : 4;
                int rows = stage == 1 ? 4 : (stage == 2 ? 4 : 5);
                int pairs = cols * rows / 2;
                return pairs + " 对牌 · " + CatGames.memoryStepLimit(stage, pairs) + " 步内配完";
            }
            case "merge":
                return "合成 " + CatGames.mergeTargetTile(stage) + " · "
                        + CatGames.mergeMoveLimit(stage) + " 步内";
            case "stack":
                return "叠到 " + CatGames.stackTargetLayers(stage) + " 层 · 大失误最多 "
                        + CatGames.stackMistakeLimit(stage) + " 次";
            default:
                return CatGames.mineCount(stage) + " 颗雷 · "
                        + CatGames.mineTimeLimit(stage) + " 秒内挖完";
        }
    }

    private String gameStageBest(String game, int stage) {
        int v;
        switch (game) {
            case "memory":
                v = prefs.getInt("game_best_memory_stage_" + stage,
                        prefs.getInt("game_best_memory_" + Math.min(stage - 1, 2), 0));
                return v > 0 ? "最佳 " + v + " 秒" : "还没通关";
            case "merge":
                v = prefs.getInt("game_best_merge_stage_" + stage, 0);
                return v > 0 ? "最佳 " + v + " 分" : "还没通关";
            case "stack":
                v = prefs.getInt("game_best_stack_stage_" + stage, 0);
                return v > 0 ? "最高 " + v + " 层" : "还没通关";
            default:
                v = prefs.getInt("game_best_mine_stage_" + stage,
                        prefs.getInt("game_best_mine_0", 0));
                return v > 0 ? "最佳 " + v + " 秒" : "还没通关";
        }
    }

    private void startGameStage(String game, int stage) {
        switch (game) {
            case "memory": showMemoryGame(stage); break;
            case "merge": show2048Game(stage); break;
            case "stack": showStackGame(stage); break;
            default: showMineGame(stage); break;
        }
    }

    /** 选关页：已解锁关卡可点进去刷星，未解锁灰掉带锁。 */
    private void showStageSelect(String game) {
        screen = "game";
        gameToken++;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(gameBg());
        root.addView(topBar(gameDisplayName(game) + " · 选关", true, null, ""));
        // 微信式左右滑切套系：跟手拖动、松手按距离/速度落点，横滑锁方向不抢上下滚动
        final float[] swipeDown = new float[2];
        final float[] swipeLastX = {0};
        final long[] swipeDownT = {0};
        final boolean[] swipeLocked = {false};
        final View[] swipeBox = {null};
        final java.util.function.IntConsumer[] selectTabRef = {null};
        final int[] curTabRef = {3};
        ScrollView scroll = new ScrollView(this) {
            @Override public boolean onInterceptTouchEvent(MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    swipeDown[0] = e.getRawX(); swipeDown[1] = e.getRawY();
                    swipeLastX[0] = e.getRawX(); swipeDownT[0] = e.getEventTime();
                    swipeLocked[0] = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE && !swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    float dy = e.getRawY() - swipeDown[1];
                    // 阈值降到约10dp且横向占优就锁定，跟手不迟钝
                    if (Math.abs(dx) > dp(6) && Math.abs(dx) > Math.abs(dy) * 1.05f) {
                        swipeLocked[0] = true;
                        getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                }
                return super.onInterceptTouchEvent(e);
            }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (swipeLocked[0]) {
                    float dx = e.getRawX() - swipeDown[0];
                    if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        swipeLastX[0] = e.getRawX();
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(dx * 0.75f);
                        return true;
                    }
                    if (e.getAction() == MotionEvent.ACTION_UP
                            || e.getAction() == MotionEvent.ACTION_CANCEL) {
                        swipeLocked[0] = false;
                        long dt = Math.max(1, e.getEventTime() - swipeDownT[0]);
                        float vel = dx * 1000f / dt; // px/s，轻 flick 也能切
                        if (swipeBox[0] != null) swipeBox[0].setTranslationX(0);
                        if (selectTabRef[0] != null
                                && (Math.abs(dx) > dp(24) || Math.abs(vel) > dp(300)))
                            selectTabRef[0].accept(curTabRef[0] + (dx < 0 ? 1 : -1));
                        return true;
                    }
                    return true;
                }
                return super.onTouchEvent(e);
            }
        };
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        swipeBox[0] = box;
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(18), dp(20), dp(24));
        int unlocked = progUnlocked(game);
        int gameStars = 0;
        for (int st = 1; st <= unlocked; st++) gameStars += progStars(game, st);
        // 黑色进度头卡，与游戏厅主视觉对齐
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(gameCard(GAME_INK, 24, 0));
        hero.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.bottomMargin = dp(16);
        hero.setLayoutParams(hp);
        hero.addView(tv("选关刷星", 12, GAME_ON_DARK, false));
        TextView head = tv("★ " + gameStars + "  颗星星已收集", 24, Color.WHITE, true);
        head.setPadding(0, dp(8), 0, 0);
        hero.addView(head);
        LinearLayout bar = gameProgress(
                (float) gameStars / Math.max(3, unlocked * 3),
                GAME_TRACK, GAME_ACCENT);
        LinearLayout.LayoutParams bp = (LinearLayout.LayoutParams) bar.getLayoutParams();
        bp.topMargin = dp(10);
        hero.addView(bar);
        TextView sub = tv("已解锁到第 " + unlocked + " 关，点任意一关回打刷星",
                12, GAME_ON_DARK, false);
        sub.setPadding(0, dp(8), 0, 0);
        hero.addView(sub);
        box.addView(hero);
        int showUntil = unlocked + 5;
        for (int stage = 1; stage <= showUntil; stage++) {
            final int st = stage;
            boolean open = stage <= unlocked;
            int stars = progStars(game, stage);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(gameCard(open ? GAME_GLASS : GAME_GREY_SOFT, 20,
                    open ? GAME_LINE : 0));
            card.setPadding(dp(16), dp(13), dp(16), dp(13));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.bottomMargin = dp(10);
            card.setLayoutParams(cp);
            if (!open) card.setAlpha(0.55f);
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView title = tv("第 " + stage + " 关   " + starText(stars),
                    16, open ? GAME_INK : GAME_FAINT, true);
            texts.addView(title);
            TextView rule = tv(gameStageRule(game, stage) + " · "
                    + (open ? gameStageBest(game, stage) : "通关前一关后解锁"),
                    12, GAME_MUTED, false);
            rule.setPadding(0, dp(3), 0, 0);
            texts.addView(rule);
            card.addView(texts);
            TextView go = tv(open ? "去玩" : "未解锁", 13,
                    open ? GAME_ACCENT_DEEP : GAME_FAINT, true);
            card.addView(go);
            card.setOnClickListener(v -> {
                if (open) { gamePop(card); startGameStage(game, st); }
                else toast("这一关还没解锁，先通关第 " + unlocked + " 关哦");
            });
            box.addView(card);
        }
        TextView more = tv("后面的关卡通关后会继续出现，难度一关比一关高",
                12, GAME_FAINT, false);
        more.setGravity(Gravity.CENTER);
        more.setPadding(0, dp(6), 0, 0);
        box.addView(more);
        scroll.addView(box);
        root.addView(scroll);
        setRoot(root);
    }

    // ---------- 小猫翻翻乐 ----------
    private void showMemoryGame(int stage) { showMemoryGame(stage, stage == 10 ? 1 : stage == 11 ? 2 : 0); }

    private void showMemoryGame(int stage, final int weekly) {
        final int level = Math.max(1, stage);
        LinearLayout content = gameShell("小猫翻翻乐");
        final int token = gameToken;
        final int cols = weekly > 0 ? 4 : (level == 1 ? 3 : 4);
        final int rows = weekly == 1 ? 5 : weekly == 2 ? 4
                : (level == 1 ? 4 : (level == 2 ? 4 : 5));
        final int pairs = cols * rows / 2;
        final int[] deck = CatGames.memoryDeck(pairs, gameRnd);
        final boolean[] faceUp = new boolean[deck.length];
        final boolean[] matched = new boolean[deck.length];
        final int[] first = {-1};
        final int[] steps = {0}, combo = {0}, score = {0}, matchedPairs = {0};
        final long[] startAt = {0};
        final boolean[] locked = {true}, done = {false};

        final int stepLimit = weekly == 1 ? 26 : weekly == 2 ? 22
                : CatGames.memoryStepLimit(level, pairs);
        final int timeLimit = weekly == 1 ? 75 : 0;
        final int[] missStreak = {0};
        LinearLayout timePill = gameStatPill(timeLimit > 0 ? "剩余时间" : "时间",
                timeLimit > 0 ? timeLimit + " 秒" : "0 秒");
        LinearLayout stepPill = gameStatPill("步数上限", "0 / " + stepLimit);
        LinearLayout scorePill = gameStatPill("得分", "0");
        final String bestKey = "game_best_memory_stage_" + level;
        int best = prefs.getInt(bestKey, prefs.getInt("game_best_memory_" + Math.min(level - 1, 2), 0));
        LinearLayout bestPill = gameStatPill("本关最佳", best > 0 ? best + " 秒" : "—");
        gameStatRow(content, timePill, stepPill, scorePill, bestPill);
        gameStageBar(content, "memory", level, idx -> showMemoryGame(idx));

        int board = gameBoardDp();
        int cell = (board - dp(8) * (cols - 1)) / cols;
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.topMargin = dp(16);
        grid.setLayoutParams(gp);
        final FrameLayout[] cards = new FrameLayout[deck.length];
        final TextView[] backs = new TextView[deck.length];
        final ImageView[] fronts = new ImageView[deck.length];
        TextView say = gameCatBarPlaceholder(content);
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            if (r > 0) {
                LinearLayout.LayoutParams rp2 = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rp2.topMargin = dp(8);
                row.setLayoutParams(rp2);
            }
            for (int c = 0; c < cols; c++) {
                final int idx = r * cols + c;
                FrameLayout card = new FrameLayout(this);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(cell, cell);
                if (c > 0) cp.leftMargin = dp(8);
                card.setLayoutParams(cp);
                TextView back = tv("♡", 26, GAME_ACCENT, true);
                back.setGravity(Gravity.CENTER);
                GradientDrawable backBg = new GradientDrawable(
                        GradientDrawable.Orientation.TL_BR,
                        new int[]{mix(GAME_INK, GAME_ACCENT_DEEP, 0.4f), GAME_INK});
                backBg.setCornerRadius(dp(18));
                back.setBackground(backBg);
                back.setElevation(dp(2));
                back.setLayoutParams(new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                ImageView front = new ImageView(this);
                front.setImageResource(GAME_MEMORY_FACES[deck[idx] % GAME_MEMORY_FACES.length]);
                front.setScaleType(ImageView.ScaleType.FIT_CENTER);
                front.setBackground(gameCard(GAME_GLASS, 18, GAME_ACCENT));
                front.setElevation(dp(2));
                front.setPadding(dp(10), dp(10), dp(10), dp(10));
                front.setLayoutParams(new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                front.setVisibility(View.INVISIBLE);
                card.addView(back);
                card.addView(front);
                cards[idx] = card; backs[idx] = back; fronts[idx] = front;
                card.setOnClickListener(v -> {
                    if (locked[0] || done[0] || faceUp[idx] || matched[idx]) return;
                    faceUp[idx] = true;
                    flipCard(card, back, front, true);
                    gameVibrate(15);
                    if (first[0] < 0) { first[0] = idx; return; }
                    steps[0]++;
                    gameSetStat(stepPill, steps[0] + " / " + stepLimit);
                    final int a = first[0];
                    first[0] = -1;
                    if (deck[a] == deck[idx]) {
                        missStreak[0] = 0;
                        matched[a] = matched[idx] = true;
                        matchedPairs[0]++;
                        combo[0]++;
                        int gain = 100 + (combo[0] - 1) * 50;
                        score[0] += gain;
                        gameSetStat(scorePill, String.valueOf(score[0]));
                        // 第二张牌的翻牌动画与下面的 gamePop 共用同一个
                        // ViewPropertyAnimator，弹跳会覆盖翻牌的结束回调，
                        // 导致第二张牌面永远切不出来。先取消动画并把两张
                        // 牌面直接锁定为翻开状态，再做弹跳反馈。
                        cards[a].animate().cancel();
                        cards[idx].animate().cancel();
                        backs[a].setVisibility(View.INVISIBLE);
                        fronts[a].setVisibility(View.VISIBLE);
                        backs[idx].setVisibility(View.INVISIBLE);
                        fronts[idx].setVisibility(View.VISIBLE);
                        cards[a].setScaleX(1f); cards[a].setScaleY(1f);
                        cards[idx].setScaleX(1f); cards[idx].setScaleY(1f);
                        gamePop(cards[a]); gamePop(cards[idx]);
                        gameVibrate(35);
                        if (combo[0] >= 3)
                            say.setText(combo[0] + " 连击！怡宝记性开挂了吧");
                        else if (combo[0] == 2)
                            gameSay(say, new String[]{"两连对，手感来了！", "就是它俩，眼力不错嘛"});
                        else
                            gameSay(say, new String[]{"配对成功，厉害~", "找到一对啦，继续继续"});
                        if (matchedPairs[0] < pairs && steps[0] >= stepLimit) {
                            done[0] = true;
                            locked[0] = true;
                            gameVibrate(140);
                            gameHandler.postDelayed(() -> {
                                if (token != gameToken) return;
                                gameCelebrate("步数用完啦",
                                        "第 " + level + " 关上限 " + stepLimit + " 步，还差 "
                                                + (pairs - matchedPairs[0]) + " 对\n就差一点点，再试一次",
                                        "再试一次", () -> showMemoryGame(level, weekly));
                            }, 500);
                        } else if (matchedPairs[0] == pairs) {
                            done[0] = true;
                            int secs = (int) ((System.currentTimeMillis() - startAt[0]) / 1000);
                            int oldBest = prefs.getInt(bestKey, 0);
                            boolean record = oldBest == 0 || secs < oldBest;
                            if (record) prefs.edit().putInt(bestKey, secs).apply();
                            int starCount = steps[0] <= pairs + 4 ? 3
                                    : steps[0] <= stepLimit - 3 ? 2 : 1;
                            int sticker = progClear("memory", level, starCount);
                            gameHandler.postDelayed(() -> {
                                if (token != gameToken) return;
                                gameCelebrate(("第 " + level + " 关" + (weekly > 0 ? " · " + WEEKLY_NAMES[weekly - 1].split(" · ")[1] : "")) + "通关 " + starText(starCount),
                                        "用时 " + secs + " 秒 · " + steps[0] + " 步 · 得分 " + score[0]
                                                + (record ? "\n新纪录！念念都看呆了" : "")
                                                + (sticker >= 0 ? "\n掉落新贴纸「"
                                                        + GAME_STICKER_NAMES[sticker] + "」，已放进收集册" : ""),
                                        "下一关",
                                        () -> showMemoryGame(level + 1));
                            }, 450);
                        }
                    } else {
                        combo[0] = 0;
                        missStreak[0]++;
                        locked[0] = true;
                        gameSay(say, new String[]{"不是一对哦，我可都记着呢",
                                "嘿嘿，翻错啦", "这只刚才见过，在哪来着…"});
                        gameHandler.postDelayed(() -> {
                            if (token != gameToken) return;
                            faceUp[a] = faceUp[idx] = false;
                            flipCard(cards[a], backs[a], fronts[a], false);
                            flipCard(cards[idx], backs[idx], fronts[idx], false);
                            if (weekly == 2 && missStreak[0] >= 2
                                    && matchedPairs[0] < pairs) {
                                missStreak[0] = 0;
                                CatGames.shuffleUnmatched(deck, matched, gameRnd);
                                for (int i = 0; i < deck.length; i++)
                                    fronts[i].setImageResource(GAME_MEMORY_FACES[
                                            deck[i] % GAME_MEMORY_FACES.length]);
                                say.setText("连错两次，剩下的牌被洗牌啦，重新记位置！");
                                gameVibrate(60);
                            }
                            if (steps[0] >= stepLimit && matchedPairs[0] < pairs) {
                                done[0] = true;
                                locked[0] = true;
                                gameVibrate(140);
                                gameCelebrate("步数用完啦",
                                        "第 " + level + " 关上限 " + stepLimit + " 步，还差 "
                                                + (pairs - matchedPairs[0]) + " 对\n记住位置再试一次，念念陪你",
                                        "再试一次", () -> showMemoryGame(level, weekly));
                                return;
                            }
                            locked[0] = false;
                            if (stepLimit - steps[0] <= 3)
                                say.setText("只剩 " + (stepLimit - steps[0]) + " 步了，稳住稳住！");
                        }, 650);
                    }
                });
                row.addView(card);
            }
            grid.addView(row);
        }
        content.addView(grid);
        // 把陪玩气泡移到牌桌下面
        content.removeView((View) say.getParent());
        content.addView((View) say.getParent());
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams brp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brp.topMargin = dp(16);
        btnRow.setLayoutParams(brp);
        btnRow.addView(gameBtn("重新洗牌", true, v -> showMemoryGame(level, weekly)));
        content.addView(btnRow);

        // 开局偷看 1 秒
        say.setText(weekly > 0 ? WEEKLY_NAMES[weekly - 1] + "：" + WEEKLY_RULES[weekly - 1]
                : "第 " + level + " 关：" + stepLimit + " 步内配完，先偷看记好位置哦");
        for (int i = 0; i < deck.length; i++) {
            backs[i].setVisibility(View.INVISIBLE);
            fronts[i].setVisibility(View.VISIBLE);
        }
        gameHandler.postDelayed(() -> {
            if (token != gameToken) return;
            for (int i = 0; i < deck.length; i++) {
                backs[i].setVisibility(View.VISIBLE);
                fronts[i].setVisibility(View.INVISIBLE);
            }
            locked[0] = false;
            startAt[0] = System.currentTimeMillis();
            say.setText("开始！翻开两张一样的图标");
            Runnable tick = new Runnable() {
                @Override public void run() {
                    if (token != gameToken || done[0]) return;
                    int secs = (int) ((System.currentTimeMillis() - startAt[0]) / 1000);
                    if (timeLimit > 0) {
                        int remain = Math.max(0, timeLimit - secs);
                        gameSetStat(timePill, remain + " 秒");
                        if (remain == 15) say.setText("只剩 15 秒，闪电手速！");
                        if (remain <= 0) {
                            done[0] = true; locked[0] = true;
                            gameVibrate(140);
                            gameCelebrate("时间到啦",
                                    "闪电偷看限时 " + timeLimit + " 秒，还差 "
                                            + (pairs - matchedPairs[0]) + " 对\n记住位置再试一次",
                                    "再试一次", () -> showMemoryGame(level, weekly));
                            return;
                        }
                    } else {
                        gameSetStat(timePill, secs + " 秒");
                    }
                    gameHandler.postDelayed(this, 500);
                }
            };
            gameHandler.postDelayed(tick, 500);
        }, weekly == 1 ? 450 : weekly == 2 ? 900
                : Math.max(350, 1200 - level * 120));
    }

    private TextView gameCatBarPlaceholder(LinearLayout content) {
        return gameCatBar(content);
    }

    private void flipCard(View card, View back, View front, boolean showFront) {
        card.animate().scaleX(0f).setDuration(90).withEndAction(() -> {
            back.setVisibility(showFront ? View.INVISIBLE : View.VISIBLE);
            front.setVisibility(showFront ? View.VISIBLE : View.INVISIBLE);
            card.animate().scaleX(1f).setDuration(90).start();
        }).start();
    }

    // ---------- 2048（纯数字） ----------
    private void show2048Game(int stage) { show2048Game(stage, stage == 10 ? 3 : 0); }

    private void show2048Game(int stage, final int weekly) {
        final int mergeStage = Math.max(1, stage);
        LinearLayout content = gameShell("2048");
        final int token = gameToken;
        final int[][] board = new int[4][4];
        final int[][] prevBoard = new int[4][4];
        final int[] score = {0}, prevScore = {0}, moves = {0};
        final boolean[] canUndo = {false}, won = {false}, over = {false};
        if (weekly == 3) {
            CatGames.spawn2048Lucky(board, gameRnd);
            CatGames.spawn2048Lucky(board, gameRnd);
        } else {
            CatGames.spawn2048(board, gameRnd);
            CatGames.spawn2048(board, gameRnd);
        }

        final int targetTile = weekly == 3 ? 512 : CatGames.mergeTargetTile(mergeStage);
        final int moveLimit = weekly == 3 ? 260 : CatGames.mergeMoveLimit(mergeStage);
        final String bestKey = "game_best_merge_stage_" + mergeStage;
        LinearLayout scorePill = gameStatPill("得分", "0");
        int best = prefs.getInt(bestKey, 0);
        LinearLayout bestPill = gameStatPill("本关最佳", best > 0 ? String.valueOf(best) : "—");
        LinearLayout movePill = gameStatPill("步数上限", "0 / " + moveLimit);
        LinearLayout targetPill = gameStatPill("目标数字", String.valueOf(targetTile));
        gameStatRow(content, scorePill, movePill, targetPill, bestPill);
        gameStageBar(content, "merge", mergeStage, idx -> show2048Game(idx));

        int boardPx = gameBoardDp();
        int cell = (boardPx - dp(16) - dp(8) * 3) / 4;
        LinearLayout boardView = new LinearLayout(this);
        boardView.setOrientation(LinearLayout.VERTICAL);
        boardView.setBackground(gameCard(GAME_TRACK, 24, 0));
        boardView.setElevation(dp(3));
        boardView.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams bvp = new LinearLayout.LayoutParams(boardPx,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        bvp.topMargin = dp(16);
        bvp.gravity = Gravity.CENTER_HORIZONTAL;
        boardView.setLayoutParams(bvp);
        final TextView[][] cells = new TextView[4][4];
        for (int i = 0; i < 4; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            if (i > 0) {
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.topMargin = dp(8);
                row.setLayoutParams(rp);
            }
            for (int j = 0; j < 4; j++) {
                TextView t = tv("", 15, TEXT, true);
                t.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(cell, cell);
                if (j > 0) cp.leftMargin = dp(8);
                t.setLayoutParams(cp);
                cells[i][j] = t;
                row.addView(t);
            }
            boardView.addView(row);
        }
        content.addView(boardView);
        TextView say = gameCatBar(content);
        say.setText(weekly > 0 ? WEEKLY_NAMES[weekly - 1] + "：" + WEEKLY_RULES[weekly - 1]
                : "第 " + mergeStage + " 关：" + moveLimit + " 步内合成 " + targetTile + " 就通关！");

        final Runnable[] render = new Runnable[1];
        render[0] = () -> {
            int max = 0;
            for (int i = 0; i < 4; i++)
                for (int j = 0; j < 4; j++) {
                    int v = board[i][j];
                    max = Math.max(max, v);
                    TextView t = cells[i][j];
                    if (v == 0) {
                        t.setText("");
                        t.setBackground(gameCard(GAME_MUTED, 16, 0));
                    } else {
                        int lv = Integer.numberOfTrailingZeros(v); // 2->1 ... 2048->11
                        int[] tileColors = {0, mix(GAME_ACCENT_SOFT, Color.WHITE, 0.55f),
                                GAME_ACCENT_SOFT, mix(GAME_ACCENT_SOFT, GAME_ACCENT, 0.35f),
                                mix(GAME_ACCENT_SOFT, GAME_ACCENT, 0.6f), GAME_ACCENT,
                                mix(GAME_ACCENT, GAME_ACCENT_DEEP, 0.5f), GAME_ACCENT_DEEP,
                                GAME_ACCENT_DEEP, mix(GAME_ACCENT_DEEP, GAME_INK, 0.45f),
                                GAME_INK, GAME_INK};
                        int tc = tileColors[Math.min(lv, 12)];
                        t.setBackground(gameCard(tc, 16, 0));
                        t.setTextColor(lv >= 7 ? Color.WHITE : GAME_INK);
                        t.setText(String.valueOf(v));
                        t.setTextSize(v >= 1024 ? 22 : v >= 128 ? 26 : 30);
                    }
                }
            gameSetStat(scorePill, String.valueOf(score[0]));
            gameSetStat(movePill, moves[0] + " / " + moveLimit);
        };
        render[0].run();

        final java.util.function.IntConsumer doMove = dir -> {
            if (over[0]) return;
            int[][] before = new int[4][4];
            for (int i = 0; i < 4; i++) before[i] = board[i].clone();
            CatGames.MoveResult r = CatGames.move2048(board, dir);
            if (!r.changed) {
                gameSay(say, new String[]{"这边挤不动啦，换个方向", "贴墙了，滑别边试试"});
                return;
            }
            for (int i = 0; i < 4; i++) prevBoard[i] = before[i].clone();
            prevScore[0] = score[0];
            canUndo[0] = true;
            moves[0]++;
            score[0] += r.gained;
            if (weekly == 3) CatGames.spawn2048Lucky(board, gameRnd);
            else CatGames.spawn2048(board, gameRnd);
            render[0].run();
            int merges = 0;
            for (int i = 0; i < 4; i++)
                for (int j = 0; j < 4; j++)
                    if (board[i][j] > before[i][j] && board[i][j] >= 4) {
                        merges++;
                        gamePop(cells[i][j]);
                    }
            if (r.gained > 0) gameVibrate(merges >= 2 ? 45 : 20);
            if (score[0] > prefs.getInt("game_best_2048", 0))
                prefs.edit().putInt("game_best_2048", score[0]).apply();
            if (score[0] > prefs.getInt(bestKey, 0)) {
                prefs.edit().putInt(bestKey, score[0]).apply();
                gameSetStat(bestPill, String.valueOf(score[0]));
            }
            // 里程碑收集：出现过的数字都记下
            int maxNow = 0;
            for (int i = 0; i < 4; i++)
                for (int j = 0; j < 4; j++) maxNow = Math.max(maxNow, board[i][j]);
            if (maxNow > 0) {
                int dexLv = Math.min(Integer.numberOfTrailingZeros(maxNow), 12);
                if (dexLv > prefs.getInt("prog_merge_dex", 0))
                    prefs.edit().putInt("prog_merge_dex", dexLv).apply();
            }
            if (!won[0] && CatGames.hasTile(board, targetTile)) {
                won[0] = true;
                int starCount = moves[0] <= moveLimit * 0.55 ? 3
                        : moves[0] <= moveLimit * 0.8 ? 2 : 1;
                int sticker = progClear("merge", mergeStage, starCount);
                gameCelebrate(("第 " + mergeStage + " 关" + (weekly > 0 ? " · " + WEEKLY_NAMES[weekly - 1].split(" · ")[1] : "")) + "通关 " + starText(starCount),
                        "合成 " + targetTile + " 啦，用了 " + moves[0] + " / " + moveLimit
                                + " 步，得分 " + score[0]
                                + (sticker >= 0 ? "\n掉落新贴纸「"
                                        + GAME_STICKER_NAMES[sticker] + "」，已放进收集册" : ""),
                        "下一关",
                        () -> show2048Game(mergeStage + 1));
                return;
            }
            if (!won[0] && moves[0] >= moveLimit) {
                over[0] = true;
                final int maxFinal = maxNow;
                gameVibrate(140);
                gameHandler.postDelayed(() -> {
                    if (token != gameToken) return;
                    gameCelebrate("步数用完啦",
                            "第 " + mergeStage + " 关上限 " + moveLimit + " 步，最大数字 "
                                    + maxFinal + "，目标 " + targetTile + "\n得分 " + score[0]
                                    + "，调整策略再试一次",
                            "再试一次", () -> show2048Game(mergeStage, weekly));
                }, 400);
                return;
            }
            if (moveLimit - moves[0] == 20)
                say.setText("只剩 20 步了，冲目标数字！");
            else if (merges >= 2) say.setText(merges + " 处同时合体，这一步太帅了！");
            else if (CatGames.hasTile(board, 512) && r.gained >= 512)
                gameSay(say, new String[]{"2048 在招手了，稳住！", "大数字出没，棋盘要满啦"});
            else if (r.gained >= 128)
                gameSay(say, new String[]{"合并成功，数字翻倍啦", "这块有点分量了哦"});
            if (!CatGames.canMove2048(board)) {
                over[0] = true;
                gameHandler.postDelayed(() -> {
                    if (token != gameToken) return;
                    gameCelebrate("棋盘满啦",
                            "最终得分 " + score[0] + "，用了 " + moves[0] + " 步\n差一点点，再来一局？",
                            "再试一次", () -> show2048Game(mergeStage, weekly));
                }, 400);
            }
        };

        final float[] downXY = new float[2];
        boardView.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                downXY[0] = e.getX(); downXY[1] = e.getY();
                return true;
            }
            if (e.getAction() == MotionEvent.ACTION_UP) {
                float dx = e.getX() - downXY[0], dy = e.getY() - downXY[1];
                if (Math.max(Math.abs(dx), Math.abs(dy)) > dp(28)) {
                    if (Math.abs(dx) > Math.abs(dy))
                        doMove.accept(dx > 0 ? CatGames.DIR_RIGHT : CatGames.DIR_LEFT);
                    else
                        doMove.accept(dy > 0 ? CatGames.DIR_DOWN : CatGames.DIR_UP);
                }
                return true;
            }
            return true;
        });

        LinearLayout dirRow = new LinearLayout(this);
        dirRow.setOrientation(LinearLayout.HORIZONTAL);
        dirRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams drp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        drp.topMargin = dp(14);
        dirRow.setLayoutParams(drp);
        String[] arrows = {"◀", "▲", "▼", "▶"};
        int[] dirs = {CatGames.DIR_LEFT, CatGames.DIR_UP, CatGames.DIR_DOWN, CatGames.DIR_RIGHT};
        for (int i = 0; i < 4; i++) {
            final int d = dirs[i];
            TextView b = gameBtn(arrows[i], false, v -> doMove.accept(d));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) bp.leftMargin = dp(10);
            b.setLayoutParams(bp);
            dirRow.addView(b);
        }
        content.addView(dirRow);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams brp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brp.topMargin = dp(12);
        btnRow.setLayoutParams(brp);
        TextView undo = gameBtn("悔一步", false, v -> {
            if (!canUndo[0]) { toast("没有可以悔的步啦"); return; }
            for (int i = 0; i < 4; i++) board[i] = prevBoard[i].clone();
            score[0] = prevScore[0];
            canUndo[0] = false; over[0] = false;
            render[0].run();
            say.setText("悔棋成功，步数不退哦，念念假装没看见");
        });
        btnRow.addView(undo);
        TextView restart = gameBtn("重新开始", true, v -> show2048Game(mergeStage, weekly));
        LinearLayout.LayoutParams rsp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rsp.leftMargin = dp(12);
        restart.setLayoutParams(rsp);
        btnRow.addView(restart);
        content.addView(btnRow);
    }

    // ---------- 叠叠乐（热门玩法复刻：移动方块点按落下，悬空切掉） ----------
    private void showStackGame(int stage) { showStackGame(stage, stage == 10 ? 4 : 0); }

    private void showStackGame(int stage, final int weekly) {
        final int level = Math.max(1, stage);
        LinearLayout content = gameShell("叠叠乐");
        final int token = gameToken;
        final int target = weekly == 4 ? 14 : CatGames.stackTargetLayers(level);
        final int mistakeLimit = weekly == 4 ? 3 : CatGames.stackMistakeLimit(level);
        final String stageBestKey = "game_best_stack_stage_" + level;
        final int[] perfect = {0}, score = {0}, mistakes = {0};
        final boolean[] cleared = {false}, ended = {false}, paused = {false};

        LinearLayout layerPill = gameStatPill("层数", "0 / " + target);
        LinearLayout scorePill = gameStatPill("得分", "0");
        LinearLayout perfectPill = gameStatPill("大失误", "0 / " + mistakeLimit);
        int best = prefs.getInt("game_best_stack", 0);
        LinearLayout bestPill = gameStatPill("最高层", best > 0 ? String.valueOf(best) : "—");
        gameStatRow(content, layerPill, scorePill, perfectPill, bestPill);
        gameStageBar(content, "stack", level, idx -> showStackGame(idx));

        final StackView stack = new StackView(this);
        if (weekly == 4) { stack.startRatio = 0.42f; stack.perfectGrowDp = 10; }
        LinearLayout.LayoutParams svp = new LinearLayout.LayoutParams(
                gameBoardDp(), dp(348));
        svp.topMargin = dp(14);
        svp.gravity = Gravity.CENTER_HORIZONTAL;
        stack.setLayoutParams(svp);
        stack.setBackground(gameCard(GAME_GLASS, 24, GAME_LINE));
        stack.setElevation(dp(3));
        content.addView(stack);
        TextView say = gameCatBar(content);
        say.setText(weekly > 0 ? WEEKLY_NAMES[weekly - 1] + "：" + WEEKLY_RULES[weekly - 1]
                : "第 " + level + " 关：叠到 " + target + " 层，大失误最多 " + mistakeLimit + " 次");

        final Runnable[] doDrop = new Runnable[1];
        doDrop[0] = () -> {
            if (ended[0] || paused[0] || stack.getWidth() == 0) return;
            float widthBefore = stack.curW;
            int result = stack.dropBlock();
            int placed = stack.layers.size() - 1;
            if (result < 0) {
                ended[0] = true;
                gameVibrate(140);
                int oldBest = prefs.getInt("game_best_stack", 0);
                boolean record = placed > oldBest;
                if (record) prefs.edit().putInt("game_best_stack", placed).apply();
                int stageBest = prefs.getInt(stageBestKey, 0);
                if (placed > stageBest) prefs.edit()
                        .putInt(stageBestKey, placed).apply();
                gameHandler.postDelayed(() -> {
                    if (token != gameToken) return;
                    if (cleared[0]) {
                        gameCelebrate("叠到 " + placed + " 层啦",
                                "得分 " + score[0] + " · 完美对齐 " + perfect[0] + " 次"
                                        + (record ? "\n新纪录！塔尖的风景不错吧" : ""),
                                "下一关",
                                () -> showStackGame(level + 1));
                    } else {
                        gameCelebrate("塔倒啦",
                                "叠了 " + placed + " / " + target + " 层，得分 " + score[0]
                                        + "\n还差 " + (target - placed) + " 层，稳住手再来",
                                "再试一次", () -> showStackGame(level, weekly));
                    }
                }, 650);
                return;
            }
            boolean bigMistake = result == 0 && widthBefore > 0
                    && (widthBefore - stack.curW) / widthBefore > 0.25f;
            if (bigMistake) mistakes[0]++;
            if (result == 1) {
                perfect[0]++;
                score[0] += 25;
                gameVibrate(45);
                gameSay(say, new String[]{"完美对齐！严丝合缝",
                        "就是这个位置，手感绝了", "完美！方块还长大了一点"});
            } else {
                gameVibrate(bigMistake ? 70 : 18);
                if (bigMistake && mistakes[0] < mistakeLimit)
                    say.setText("切掉好大一块！大失误 " + mistakes[0] + " / " + mistakeLimit);
                else if (placed == target - 1) say.setText("最后一层，稳住稳住…");
                else if (placed > 0 && placed % 5 == 0)
                    say.setText("已经 " + placed + " 层了，塔有点晃但还没倒");
            }
            score[0] += 10;
            gameSetStat(layerPill, placed + " / " + target);
            gameSetStat(scorePill, String.valueOf(score[0]));
            gameSetStat(perfectPill, mistakes[0] + " / " + mistakeLimit);
            if (placed > prefs.getInt("game_best_stack", 0)) {
                prefs.edit().putInt("game_best_stack", placed).apply();
                gameSetStat(bestPill, String.valueOf(placed));
            }
            if (!cleared[0] && placed < target && mistakes[0] >= mistakeLimit) {
                ended[0] = true;
                int stageBest2 = prefs.getInt(stageBestKey, 0);
                if (placed > stageBest2) prefs.edit()
                        .putInt(stageBestKey, placed).apply();
                gameVibrate(140);
                gameHandler.postDelayed(() -> {
                    if (token != gameToken) return;
                    gameCelebrate("大失误太多啦",
                            "第 " + level + " 关最多 " + mistakeLimit + " 次大失误，叠了 "
                                    + placed + " / " + target + " 层\n下次落下前多等半拍，再试一次",
                            "再试一次", () -> showStackGame(level, weekly));
                }, 500);
                return;
            }
            if (!cleared[0] && placed >= target) {
                cleared[0] = true;
                paused[0] = true;
                float widthRatio = stack.startW > 0 ? stack.curW / stack.startW : 0;
                int starCount = (mistakes[0] == 0 && (perfect[0] >= 3 || widthRatio >= 0.75f)) ? 3
                        : (mistakes[0] <= 1 || perfect[0] >= 2 || widthRatio >= 0.5f) ? 2 : 1;
                int stageBest3 = prefs.getInt(stageBestKey, 0);
                if (placed > stageBest3) prefs.edit()
                        .putInt(stageBestKey, placed).apply();
                int sticker = progClear("stack", level, starCount);
                gameVibrate(60);
                gameHandler.postDelayed(() -> gameVibrate(60), 140);
                gameHandler.postDelayed(() -> gameVibrate(120), 300);
                new android.app.AlertDialog.Builder(this)
                        .setTitle(("第 " + level + " 关" + (weekly > 0 ? " · " + WEEKLY_NAMES[weekly - 1].split(" · ")[1] : "")) + "通关 " + starText(starCount))
                        .setMessage("叠满 " + target + " 层 · 得分 " + score[0]
                                + " · 完美 " + perfect[0] + " 次 · 大失误 " + mistakes[0] + " 次"
                                + (sticker >= 0 ? "\n掉落新贴纸「"
                                        + GAME_STICKER_NAMES[sticker] + "」，已放进收集册" : "")
                                + "\n还可以继续往上叠，看看极限在哪")
                        .setPositiveButton("下一关",
                                (d, w) -> showStackGame(level + 1))
                        .setNeutralButton("继续叠高", (d, w) -> {
                            paused[0] = false;
                            say.setText("继续！塔尖见，叠多高算多高");
                        })
                        .setNegativeButton("回游戏列表", (d, w) -> showGames())
                        .setCancelable(false)
                        .show();
            }
        };
        stack.onTap = doDrop[0];

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams brp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brp.topMargin = dp(14);
        btnRow.setLayoutParams(brp);
        TextView dropBtn = gameBtn("落下", true, v -> doDrop[0].run());
        dropBtn.setPadding(dp(34), dp(12), dp(34), dp(12));
        btnRow.addView(dropBtn);
        TextView restart = gameBtn("重新开始", false, v -> showStackGame(level, weekly));
        LinearLayout.LayoutParams rsp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rsp.leftMargin = dp(12);
        restart.setLayoutParams(rsp);
        btnRow.addView(restart);
        content.addView(btnRow);

        final long[] lastMs = {System.currentTimeMillis()};
        Runnable loop = new Runnable() {
            @Override public void run() {
                if (token != gameToken) return;
                long now = System.currentTimeMillis();
                float dt = Math.min(0.05f, (now - lastMs[0]) / 1000f);
                lastMs[0] = now;
                if (!paused[0] && !ended[0]) {
                    float speedPx = dp(Math.round(CatGames.stackSpeedDp(
                            level, Math.max(0, stack.layers.size() - 1))));
                    stack.step(dt, speedPx);
                } else {
                    stack.stepFall(dt);
                }
                gameHandler.postDelayed(this, 16);
            }
        };
        gameHandler.post(loop);
    }

    /** 叠叠乐画布：方块左右移动，落下后悬空部分切掉掉落，完美对齐方块微长。 */
    private class StackView extends View {
        final java.util.List<float[]> layers = new java.util.ArrayList<>(); // {x, w}
        float curX = 0, curW = 0, startW = 0;
        float startRatio = 0.62f;
        int perfectGrowDp = 5;
        int dir = 1;
        Runnable onTap;
        private float fallX, fallY, fallW, fallVy;
        private boolean falling = false;
        private int perfectFlash = 0;
        private final android.graphics.Paint paint =
                new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final int[] palette = {
                mix(GAME_ACCENT_SOFT, GAME_ACCENT, 0.35f), mix(GAME_ACCENT_SOFT, Color.WHITE, 0.55f),
                mix(GAME_ACCENT_SOFT, GAME_ACCENT, 0.6f), GAME_ACCENT_SOFT,
                GAME_ACCENT, mix(GAME_ACCENT, GAME_ACCENT_DEEP, 0.5f)};

        StackView(android.content.Context ctx) { super(ctx); }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            if (layers.isEmpty() && w > 0) {
                startW = w * startRatio;
                curW = startW;
                layers.add(new float[]{(w - startW) / 2f, startW});
                curX = 0;
                dir = 1;
            }
        }

        void step(float dt, float speedPx) {
            if (getWidth() == 0 || layers.isEmpty()) return;
            curX += dir * speedPx * dt;
            float maxX = getWidth() - curW;
            if (curX > maxX) { curX = maxX; dir = -1; }
            if (curX < 0) { curX = 0; dir = 1; }
            stepFall(dt);
            invalidate();
        }

        void stepFall(float dt) {
            if (falling) {
                fallVy += dp(900) * dt;
                fallY += fallVy * dt;
                if (fallY > getHeight() + dp(40)) falling = false;
            }
            if (perfectFlash > 0) perfectFlash--;
            invalidate();
        }

        /** 落下当前方块。返回 1 完美 / 0 普通落稳 / -1 完全错开塔倒。 */
        int dropBlock() {
            if (layers.isEmpty()) return -1;
            float[] prev = layers.get(layers.size() - 1);
            float[] overlap = CatGames.stackOverlap(curX, curW, prev[0], prev[1]);
            float layerTopY = layerY(layers.size());
            if (overlap == null) {
                startFall(curX, layerTopY, curW);
                curW = 0;
                return -1;
            }
            boolean perfect = Math.abs(curX - prev[0]) <= dp(6);
            float newX, newW;
            if (perfect) {
                newW = Math.min(startW, prev[1] + dp(perfectGrowDp));
                newX = Math.max(0, Math.min(getWidth() - newW,
                        prev[0] - (newW - prev[1]) / 2f));
                perfectFlash = 26;
            } else {
                newX = overlap[0];
                newW = overlap[1];
                if (curX < prev[0]) startFall(curX, layerTopY, prev[0] - curX);
                else if (curX + curW > prev[0] + prev[1])
                    startFall(prev[0] + prev[1], layerTopY,
                            curX + curW - prev[0] - prev[1]);
            }
            layers.add(new float[]{newX, newW});
            curW = newW;
            dir = -dir;
            curX = dir > 0 ? 0 : Math.max(0, getWidth() - curW);
            invalidate();
            return perfect ? 1 : 0;
        }

        private void startFall(float x, float y, float w) {
            if (w <= 0) return;
            fallX = x; fallY = y; fallW = w; fallVy = 0;
            falling = true;
        }

        private float layerStep() { return dp(22) + dp(3); }

        private float cameraY() {
            int visible = Math.max(4, (getHeight() - dp(46)) / (int) layerStep());
            int extra = layers.size() + 1 - visible;
            return extra > 0 ? extra * layerStep() : 0;
        }

        private float layerY(int index) {
            return getHeight() - dp(30) - (index + 1) * layerStep() + dp(3) + cameraY();
        }

        @Override protected void onDraw(android.graphics.Canvas cv) {
            super.onDraw(cv);
            if (layers.isEmpty()) return;
            float lh = dp(22);
            // 地面
            paint.setColor(GAME_TRACK);
            cv.drawRoundRect(dp(14), getHeight() - dp(26),
                    getWidth() - dp(14), getHeight() - dp(16), dp(5), dp(5), paint);
            // 已叠层
            for (int i = 0; i < layers.size(); i++) {
                float y = layerY(i);
                if (y > getHeight() || y + lh < 0) continue;
                paint.setColor(palette[i % palette.length]);
                cv.drawRoundRect(layers.get(i)[0], y,
                        layers.get(i)[0] + layers.get(i)[1], y + lh, dp(7), dp(7), paint);
                paint.setColor(Color.argb(46, Color.red(GAME_INK), Color.green(GAME_INK), Color.blue(GAME_INK)));
                cv.drawRoundRect(layers.get(i)[0], y + lh - dp(5),
                        layers.get(i)[0] + layers.get(i)[1], y + lh, dp(3), dp(3), paint);
            }
            // 切掉的悬空部分
            if (falling) {
                paint.setColor(GAME_ACCENT_SOFT);
                cv.drawRoundRect(fallX, fallY, fallX + fallW, fallY + lh,
                        dp(7), dp(7), paint);
            }
            // 移动中的方块
            if (curW > 0) {
                float y = layerY(layers.size());
                paint.setColor(GAME_INK);
                cv.drawRoundRect(curX, y, curX + curW, y + lh, dp(7), dp(7), paint);
                paint.setColor(GAME_ACCENT);
                float heartR = dp(4);
                cv.drawCircle(curX + curW / 2f, y + lh / 2f, heartR, paint);
            }
            if (perfectFlash > 0) {
                paint.setColor(GAME_ACCENT);
                paint.setTextSize(dp(20));
                paint.setTextAlign(android.graphics.Paint.Align.CENTER);
                paint.setFakeBoldText(true);
                cv.drawText("♡ PERFECT ♡", getWidth() / 2f, dp(36), paint);
            }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                if (onTap != null) onTap.run();
                return true;
            }
            return super.onTouchEvent(e);
        }
    }

    // ---------- 小猫扫雷 ----------
    private void showMineGame(int stage) { showMineGame(stage, stage == 10 ? 5 : 0); }

    private void showMineGame(int stage, final int weekly) {
        final int level = Math.max(1, stage);
        LinearLayout content = gameShell("小猫扫雷");
        final int token = gameToken;
        final int rows = 9, cols = 9;
        final int mineCount = weekly == 5 ? 12 : CatGames.mineCount(level);
        final int timeLimit = weekly == 5 ? 240 : CatGames.mineTimeLimit(level);
        final String bestKey = "game_best_mine_stage_" + level;
        final boolean[][] mine = new boolean[1][];
        final boolean[] revealed = new boolean[rows * cols];
        final boolean[] flagged = new boolean[rows * cols];
        final boolean[] started = {false}, done = {false}, flagMode = {false};
        final int[] revealedCount = {0}, flagCount = {0};
        final long[] startAt = {0};

        LinearLayout timePill = gameStatPill("剩余时间", timeLimit + " 秒");
        LinearLayout minePill = gameStatPill("剩余雷", String.valueOf(mineCount));
        int best = prefs.getInt(bestKey, prefs.getInt("game_best_mine_0", 0));
        LinearLayout bestPill = gameStatPill("本关最佳", best > 0 ? best + " 秒" : "—");
        gameStatRow(content, timePill, minePill, bestPill);
        gameStageBar(content, "mine", level, idx -> showMineGame(idx));

        int boardPx = gameBoardDp();
        int cell = (boardPx - dp(4) * (cols - 1)) / cols;
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        grid.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gp.topMargin = dp(16);
        grid.setLayoutParams(gp);
        final TextView[] cells = new TextView[rows * cols];
        TextView say = gameCatBarPlaceholder(content);
        final Runnable[] renderCell = new Runnable[1];
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);
            if (r > 0) {
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.topMargin = dp(4);
                row.setLayoutParams(rp);
            }
            for (int c = 0; c < cols; c++) {
                final int idx = r * cols + c;
                TextView t = tv("", 15, TEXT, true);
                t.setGravity(Gravity.CENTER);
                t.setBackground(gameCard(GAME_TRACK, 10, 0));
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(cell, cell);
                if (c > 0) cp.leftMargin = dp(4);
                t.setLayoutParams(cp);
                cells[idx] = t;
                t.setOnClickListener(v -> {
                    if (done[0] || revealed[idx]) return;
                    if (flagMode[0]) { toggleFlag(idx, flagged, flagCount, cells, minePill, mineCount); return; }
                    if (flagged[idx]) return;
                    if (!started[0]) {
                        started[0] = true;
                        mine[0] = CatGames.placeMines(rows, cols, mineCount, idx, gameRnd);
                        startAt[0] = System.currentTimeMillis();
                        Runnable tick = new Runnable() {
                            @Override public void run() {
                                if (token != gameToken || done[0]) return;
                                int secs = (int) ((System.currentTimeMillis() - startAt[0]) / 1000);
                                int remain = Math.max(0, timeLimit - secs);
                                gameSetStat(timePill, remain + " 秒");
                                if (remain == 30) say.setText("只剩 30 秒了，加快但别乱点！");
                                if (remain <= 0) {
                                    done[0] = true;
                                    gameVibrate(140);
                                    gameCelebrate("时间到啦",
                                            "第 " + level + " 关限时 " + timeLimit + " 秒，挖开 "
                                                    + revealedCount[0] + " 格\n念念陪你再试一次，插旗能省时间哦",
                                            "再试一次", () -> showMineGame(level, weekly));
                                    return;
                                }
                                gameHandler.postDelayed(this, 500);
                            }
                        };
                        gameHandler.postDelayed(tick, 500);
                        say.setText("第一铲绝对安全，放心挖");
                    }
                    if (mine[0][idx]) {
                        done[0] = true;
                        gameVibrate(160);
                        for (int i = 0; i < rows * cols; i++)
                            if (mine[0][i]) {
                                cells[i].setText(i == idx ? "✹" : "●");
                                cells[i].setTextColor(i == idx
                                        ? Color.rgb(180, 50, 50) : TEXT);
                                cells[i].setBackground(gameCard(
                                        i == idx ? GAME_ACCENT_SOFT
                                                : GAME_GREY_SOFT, 10, GAME_LINE));
                                if (i == idx) gamePop(cells[i]);
                            }
                        int secs = (int) ((System.currentTimeMillis() - startAt[0]) / 1000);
                        gameHandler.postDelayed(() -> {
                            if (token != gameToken) return;
                            gameCelebrate("踩到雷啦",
                                    "坚持了 " + secs + " 秒，挖开 " + revealedCount[0] + " 格\n念念给你揉揉手，再来一局？",
                                    () -> showMineGame(level, weekly));
                        }, 700);
                        return;
                    }
                    int before = revealedCount[0];
                    revealMineArea(idx, mine[0], revealed, flagged, cells,
                            rows, cols, revealedCount);
                    gameVibrate(15);
                    int opened = revealedCount[0] - before;
                    if (opened >= 12) say.setText("哗啦挖开 " + opened + " 格，太解压了！");
                    else if (opened >= 5)
                        gameSay(say, new String[]{"一片空地，运气不错", "稳扎稳打，继续"});
                    if (revealedCount[0] == rows * cols - mineCount) {
                        done[0] = true;
                        int secs = (int) ((System.currentTimeMillis() - startAt[0]) / 1000);
                            int oldBest = prefs.getInt(bestKey, 0);
                        boolean record = oldBest == 0 || secs < oldBest;
                        if (record) prefs.edit().putInt(bestKey, secs).apply();
                        int starCount = secs <= timeLimit * 0.4 ? 3 : secs <= timeLimit * 0.7 ? 2 : 1;
                        int sticker = progClear("mine", level, starCount);
                        gameHandler.postDelayed(() -> {
                            if (token != gameToken) return;
                            gameCelebrate(("第 " + level + " 关" + (weekly > 0 ? " · " + WEEKLY_NAMES[weekly - 1].split(" · ")[1] : "")) + "通关 " + starText(starCount),
                                    "用时 " + secs + " 秒，一颗雷都没踩"
                                            + (record ? "\n新纪录！逻辑大师怡宝" : "")
                                            + (sticker >= 0 ? "\n掉落新贴纸「"
                                                    + GAME_STICKER_NAMES[sticker] + "」，已放进收集册" : ""),
                                    "下一关",
                                    () -> showMineGame(level + 1));
                        }, 450);
                    }
                });
                t.setOnLongClickListener(v -> {
                    if (done[0] || revealed[idx]) return true;
                    if (weekly == 5) { toast("无旗之夜不能插旗，靠记忆挖哦"); return true; }
                    toggleFlag(idx, flagged, flagCount, cells, minePill, mineCount);
                    return true;
                });
                row.addView(t);
            }
            grid.addView(row);
        }
        content.addView(grid);
        content.removeView((View) say.getParent());
        content.addView((View) say.getParent());
        say.setText(weekly > 0 ? WEEKLY_NAMES[weekly - 1] + "：" + WEEKLY_RULES[weekly - 1]
                : "第 " + level + " 关：" + mineCount + " 颗雷，" + timeLimit + " 秒内挖完。长按插旗哦");

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams brp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brp.topMargin = dp(16);
        btnRow.setLayoutParams(brp);
        final TextView[] modeBtn = new TextView[1];
        modeBtn[0] = gameBtn(weekly == 5 ? "无旗模式" : "⛏ 挖掘模式", false, v -> {
            if (weekly == 5) { toast("无旗之夜不能插旗，靠记忆挖哦"); return; }
            flagMode[0] = !flagMode[0];
            modeBtn[0].setText(flagMode[0] ? "⚑ 插旗模式" : "⛏ 挖掘模式");
            say.setText(flagMode[0] ? "现在点格子是插旗" : "现在点格子是挖掘");
        });
        btnRow.addView(modeBtn[0]);
        TextView restart = gameBtn("重新开始", true, v -> showMineGame(level, weekly));
        LinearLayout.LayoutParams rsp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rsp.leftMargin = dp(12);
        restart.setLayoutParams(rsp);
        btnRow.addView(restart);
        content.addView(btnRow);
    }

    private void toggleFlag(int idx, boolean[] flagged, int[] flagCount,
                            TextView[] cells, LinearLayout minePill, int mineCount) {
        flagged[idx] = !flagged[idx];
        flagCount[0] += flagged[idx] ? 1 : -1;
        cells[idx].setText(flagged[idx] ? "⚑" : "");
        cells[idx].setTextColor(Color.WHITE);
        gamePop(cells[idx]);
        gameVibrate(20);
        gameSetStat(minePill, String.valueOf(mineCount - flagCount[0]));
    }

    private void revealMineArea(int start, boolean[] mine, boolean[] revealed,
                                boolean[] flagged, TextView[] cells,
                                int rows, int cols, int[] revealedCount) {
        java.util.ArrayDeque<Integer> stack = new java.util.ArrayDeque<>();
        stack.push(start);
        while (!stack.isEmpty()) {
            int idx = stack.pop();
            if (revealed[idx] || flagged[idx] || mine[idx]) continue;
            revealed[idx] = true;
            revealedCount[0]++;
            int n = CatGames.neighborMines(mine, rows, cols, idx);
            TextView t = cells[idx];
            t.setBackground(gameCard(GAME_GLASS, 10, GAME_LINE));
            if (n > 0) {
                t.setText(String.valueOf(n));
                int[] numColors = {0, GAME_ACCENT_DEEP,
                        GAME_MUTED, GAME_ACCENT,
                        GAME_ACCENT_DEEP, mix(GAME_ACCENT_DEEP, GAME_INK, 0.45f),
                        mix(GAME_INK, GAME_ACCENT_DEEP, 0.4f), GAME_INK, GAME_INK};
                t.setTextColor(numColors[Math.min(n, 8)]);
            } else {
                t.setText("");
                int r = idx / cols, c = idx % cols;
                for (int dr = -1; dr <= 1; dr++)
                    for (int dc = -1; dc <= 1; dc++) {
                        int nr = r + dr, nc = c + dc;
                        if (nr >= 0 && nr < rows && nc >= 0 && nc < cols)
                            stack.push(nr * cols + nc);
                    }
            }
        }
    }


}

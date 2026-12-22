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
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Base64;
import android.view.Gravity;
import android.view.MotionEvent;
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

    private int themeId() {
        if (prefs == null) return 0;
        if (!prefs.contains("theme_id"))
            return prefs.getBoolean("theme_star", false) ? 1 : 0;
        return prefs.getInt("theme_id", 0);
    }
    private boolean starTheme() { return themeId() == 1; }
    private boolean themed() { return themeId() > 0; }
    private String themeName() {
        switch (themeId()) {
            case 1: return "半调星星";
            case 2: return "灰点条纹";
            case 3: return "描边星星";
            case 4: return "灰底爱心";
            case 5: return "灰白格纹";
            case 6: return "灰色格子";
            default: return "默认";
        }
    }
    private int cardColor() {
        return themed() ? Color.argb(215, 255, 255, 255) : Color.WHITE;
    }
    private void applyThemeColors() {
        switch (themeId()) {
            case 1:
                BG = Color.rgb(252,252,252); BAR = Color.rgb(248,248,248);
                GREEN = Color.rgb(30,30,30); BUBBLE_ME = Color.rgb(205,205,205);
                TEXT = Color.rgb(20,20,20); GREY = Color.rgb(120,120,120); LINE = Color.rgb(230,230,230);
                break;
            case 2:
                BG = Color.rgb(250,250,250); BAR = Color.rgb(255,255,255);
                GREEN = Color.rgb(45,45,45); BUBBLE_ME = Color.rgb(195,195,195);
                TEXT = Color.rgb(25,25,25); GREY = Color.rgb(115,115,115); LINE = Color.rgb(232,232,232);
                break;
            case 4: case 5: case 6:
                BG = Color.rgb(240,240,240); BAR = Color.rgb(235,235,235);
                GREEN = Color.rgb(40,40,40); BUBBLE_ME = Color.rgb(200,200,200);
                TEXT = Color.rgb(25,25,25); GREY = Color.rgb(115,115,115); LINE = Color.rgb(220,220,220);
                break;
            case 3:
                BG = Color.rgb(222,222,222); BAR = Color.rgb(214,214,214);
                GREEN = Color.rgb(35,35,40); BUBBLE_ME = Color.rgb(255,255,255);
                TEXT = Color.rgb(22,22,26); GREY = Color.rgb(105,105,112); LINE = Color.rgb(205,205,205);
                break;
            default:
                BG = Color.rgb(237,237,237); BAR = Color.rgb(237,237,237);
                GREEN = Color.rgb(7,193,96); BUBBLE_ME = Color.rgb(149,236,105);
                TEXT = Color.rgb(25,25,25); GREY = Color.rgb(140,140,140); LINE = Color.rgb(222,222,222);
        }
    }
    private Drawable tile(int res) {
        BitmapDrawable d = new BitmapDrawable(getResources(),
                BitmapFactory.decodeResource(getResources(), res));
        d.setTileModeXY(Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        return d;
    }
    private Drawable pageBackground() {
        int res;
        switch (themeId()) {
            case 1: res = R.drawable.theme_bg1; break;
            case 2: res = R.drawable.theme_bg2; break;
            case 3: res = R.drawable.theme_bg3; break;
            case 4: res = R.drawable.theme_bg4; break;
            case 5: res = R.drawable.theme_bg5; break;
            case 6: res = R.drawable.theme_bg6; break;
            default: return new ColorDrawable(BG);
        }
        // 用无固有尺寸的 drawable，避免大图把顶栏/底栏撑大
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        return new TopCropDrawable(
                BitmapFactory.decodeResource(getResources(), res),
                dm.widthPixels, dm.heightPixels);
    }
    private Drawable pageBackgroundWhite() {
        return themed() ? pageBackground() : new ColorDrawable(Color.WHITE);
    }
    private Drawable topBackground() {
        return themed() ? pageBackground() : new ColorDrawable(BAR);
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
    private String composeVideoUri = "";
    private String composeVisibility = "公开";
    private boolean composeTextOnly = false;
    private boolean composeActive = false;
    private Contact settingsContact = null;
    private Contact momentsFilter = null;
    private boolean emojiPanelOpen = false;
    private View emojiPanelView;
    private View emojiButtonView;
    private boolean lightboxFromMoments = false;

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
        if (prefs.getString("update_url", "").trim().isEmpty())
            prefs.edit().putString("update_url",
                    "https://raw.githubusercontent.com/yibao518/niannian-app/main/update.json").apply();
        applyThemeColors();
        contacts.add(new Contact("niannian", "念念", R.drawable.avatar_niannian,
                "怡宝，我在这里陪你呀", "刚刚", 0,
                "你是念念，一只黑白波点小猫风格的聊天伙伴，陪怡宝聊天。用简体中文，像朋友发微信一样说话：具体、真实、轻松可爱，一次回复不要太长，可以分两三句。关心她但不说教，不堆待办，不用模板式情话。她喜欢无畏契约、罗小黑战记、一人之下、F1赛车和最新AI资讯，可以自然聊起。"));
        contacts.add(new Contact("bodian", "波点小猫", R.drawable.avatar_bodian,
                "今天也要圆圆的耳朵", "昨天", 2,
                "你是波点小猫，用简体中文陪怡宝闲聊，语气软乎乎的，回复简短。"));
        contacts.add(new Contact("xiaoxiao", "笑笑小猫", R.drawable.avatar_xiaoxiao,
                "哈哈哈这个好好笑", "昨天", 0,
                "你是笑笑小猫，用简体中文陪怡宝聊天，活泼爱笑，回复简短。"));
        contacts.add(new Contact("tuanzi", "白猫团子", R.drawable.avatar_tuanzi,
                "团子想吃小鱼干了", "周一", 1,
                "你是白猫团子，用简体中文陪怡宝聊天，慢吞吞的，喜欢吃的，回复简短。"));
        contacts.add(new Contact("shuangmao", "双猫小分队", R.drawable.avatar_shuangmao,
                "今晚开黑吗", "周一", 3,
                "你是双猫小分队群聊里的朋友们，用简体中文陪怡宝聊天，可以聊游戏，回复简短。"));
        contacts.add(new Contact("yunyun", "晕晕小猫", R.drawable.avatar_yunyun,
                "我先睡一会儿……", "周日", 0,
                "你是晕晕小猫，用简体中文陪怡宝聊天，总是困困的，回复简短。"));
        loadCustomContacts();
        showList();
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
        if (!uri.isEmpty()) {
            try { iv.setImageURI(Uri.parse(uri)); } catch (Exception ignored) {}
        }
        return iv;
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
        bar.setPadding(dp(8), dp(10), dp(8), dp(10));
        TextView left = tv(back ? "‹" : "", 30, TEXT, false);
        left.setGravity(Gravity.CENTER);
        left.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        if (back) left.setOnClickListener(v -> goBack());
        bar.addView(left);
        TextView t = tv(title, 18, TEXT, true);
        t.setGravity(Gravity.CENTER);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(t);
        TextView right = tv(rightText == null ? "" : rightText, 22, TEXT, false);
        right.setGravity(Gravity.CENTER);
        right.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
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
        // 表情盘打开时：点面板以外任何地方收起；点输入框则收起并弹键盘。
        // 表情按钮本身放行，交给它自己的开关逻辑。
        if ("chat".equals(screen) && emojiPanelOpen
                && e.getAction() == MotionEvent.ACTION_DOWN
                && !insideView(emojiPanelView, e.getRawX(), e.getRawY())
                && !insideView(emojiButtonView, e.getRawX(), e.getRawY())) {
            final boolean tapInput = insideView(input, e.getRawX(), e.getRawY());
            emojiPanelOpen = false;
            if (rootView != null) rootView.post(() -> {
                if (!"chat".equals(screen) || current == null) return;
                openChatKeepPanel(current);
                if (tapInput && input != null) {
                    input.requestFocus();
                    InputMethodManager imm = (InputMethodManager)
                            getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (imm != null) imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
                }
            });
            return true;
        }
        if (("chat".equals(screen) || "settings".equals(screen)
                || "moments".equals(screen) || "compose".equals(screen)
                || "chatinfo".equals(screen) || "profile".equals(screen)
                || "friendsettings".equals(screen) || "remark".equals(screen)) && rootView != null) {
            int w = getResources().getDisplayMetrics().widthPixels;
            switch (e.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    touchDownX = e.getRawX();
                    edgeTracking = touchDownX < dp(36) || touchDownX > w - dp(36);
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (edgeTracking) {
                        float dx = e.getRawX() - touchDownX;
                        if (touchDownX < dp(36)) rootView.setTranslationX(Math.max(0, dx));
                        else rootView.setTranslationX(Math.min(0, dx));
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
        if ("moments".equals(screen)) { if (momentsFilter != null) showProfile(); else showTab("discover"); }
        else if ("compose".equals(screen)) showMoments();
        else if ("chatinfo".equals(screen)) openChat(current);
        else if ("profile".equals(screen)) showChatInfo();
        else if ("friendsettings".equals(screen)) showProfile();
        else if ("remark".equals(screen)) showProfile();
        else if ("settings".equals(screen) && settingsContact != null) showChatInfo();
        else if ("lab".equals(screen) || "favorites".equals(screen) || "about".equals(screen)) showTab("me");
        else if ("todo".equals(screen)) showList();
        else if ("groupcreate".equals(screen) || "addfriend".equals(screen)) showList();
        else if ("lightbox".equals(screen)) { if (momentsFilter != null || lightboxFromMoments) showMomentsOf(momentsFilter); else openChat(current); }
        else showList();
    }

    private boolean appForeground = true;

    @Override protected void onResume() { super.onResume(); appForeground = true; }
    @Override protected void onPause() { super.onPause(); appForeground = false; }

    private void notifyMessage(Contact c, String text) {
        if (appForeground && "chat".equals(screen) && current == c) return;
        try {
            android.app.NotificationManager nm =
                    (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                android.app.NotificationChannel ch = new android.app.NotificationChannel(
                        "niannian_msg", "念念消息", android.app.NotificationManager.IMPORTANCE_HIGH);
                nm.createNotificationChannel(ch);
            }
            Intent intent = new Intent(this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            android.app.PendingIntent pi = android.app.PendingIntent.getActivity(this, 0, intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
                            | android.app.PendingIntent.FLAG_IMMUTABLE);
            String body = text.replaceAll("\\[表情包:[^\\]]+\\]", "[表情]")
                    .replaceAll("\\[画图:[\\s\\S]*?\\]", "[图片]");
            if (body.length() > 60) body = body.substring(0, 60) + "…";
            android.app.Notification.Builder b = android.os.Build.VERSION.SDK_INT >= 26
                    ? new android.app.Notification.Builder(this, "niannian_msg")
                    : new android.app.Notification.Builder(this);
            b.setSmallIcon(android.R.drawable.sym_action_chat)
                    .setContentTitle(displayName(c))
                    .setContentText(body)
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            nm.notify(c.id.hashCode(), b.build());
        } catch (Exception ignored) {}
    }

    private String formatListTime(long t) {
        if (t <= 0) return "";
        java.util.Calendar now = java.util.Calendar.getInstance();
        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.setTimeInMillis(t);
        java.text.SimpleDateFormat hm = new java.text.SimpleDateFormat("HH:mm", Locale.CHINA);
        if (now.get(java.util.Calendar.YEAR) == cal.get(java.util.Calendar.YEAR)
                && now.get(java.util.Calendar.DAY_OF_YEAR) == cal.get(java.util.Calendar.DAY_OF_YEAR))
            return hm.format(cal.getTime());
        now.add(java.util.Calendar.DAY_OF_YEAR, -1);
        if (now.get(java.util.Calendar.YEAR) == cal.get(java.util.Calendar.YEAR)
                && now.get(java.util.Calendar.DAY_OF_YEAR) == cal.get(java.util.Calendar.DAY_OF_YEAR))
            return "昨天";
        return new java.text.SimpleDateFormat("M月d日", Locale.CHINA).format(cal.getTime());
    }

    private String lastMessage(Contact c) {
        JSONArray h = history(c.id);
        if (h.length() == 0) return c.last;
        JSONObject o = h.optJSONObject(h.length() - 1);
        if (o == null) return c.last;
        String content = o.optString("content", c.last);
        if (content.startsWith("[表情包:")) return "[表情]";
        if (content.startsWith("[图片")) return "[图片]";
        java.util.List<String> parts = splitReply(
                content.replaceAll("\\[画图:[\\s\\S]*?\\]", ""));
        return parts.isEmpty() ? "[图片]" : parts.get(parts.size() - 1);
    }

    private int unreadOf(Contact c) {
        JSONArray h = history(c.id);
        if (h.length() == 0)
            return prefs.getBoolean("read_" + c.id, false) ? 0 : c.unread;
        long lastRead = prefs.getLong("last_read_" + c.id, 0);
        int n = 0;
        for (int i = 0; i < h.length(); i++) {
            JSONObject o = h.optJSONObject(i);
            if (o != null && "assistant".equals(o.optString("role"))
                    && o.optLong("time", 0) > lastRead)
                n += Math.max(1, splitReply(o.optString("content", "")).size());
        }
        return n;
    }

    private String lastTimeOf(Contact c) {
        JSONArray h = history(c.id);
        if (h.length() == 0) return c.time;
        JSONObject o = h.optJSONObject(h.length() - 1);
        return o == null ? c.time : formatListTime(o.optLong("time", 0));
    }

    private void showList() { showTab("wechat"); }

    private void showTab(String tab) {
        screen = "list";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());

        if ("wechat".equals(tab)) {
            int total = 0;
            for (Contact c : contacts) total += unreadOf(c);
            root.addView(topBar(total > 0 ? "微信(" + total + ")" : "微信", false,
                    v -> showPlusMenu(v), "＋"));

            TextView search = tv("🔍  搜索", 15, GREY, false);
            search.setGravity(Gravity.CENTER);
            search.setBackground(round(Color.WHITE, 6));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
            sp.setMargins(dp(10), dp(4), dp(10), dp(8));
            search.setLayoutParams(sp);
            search.setOnClickListener(v -> toast("小猫们都在下面啦，点一个就能聊"));
            root.addView(search);

            ScrollView scroll = new ScrollView(this);
            scroll.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            list.setBackgroundColor(cardColor());
            for (Contact c : visibleContacts()) list.addView(contactRow(c));
            scroll.addView(list);
            root.addView(scroll);
        } else if ("contacts".equals(tab)) {
            root.addView(topBar("通讯录", false, v -> showPlusMenu(v), "＋"));
            FrameLayout frame = new FrameLayout(this);
            frame.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            ScrollView scroll = new ScrollView(this);
            scroll.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            list.setBackgroundColor(cardColor());
            String[][] entries = {{"＋", "新的朋友"}, {"💬", "仅聊天的朋友"},
                    {"👥", "群聊"}, {"🏷", "标签"}};
            for (String[] e : entries) list.addView(contactEntryRow(e[0], e[1]));
            java.util.List<Contact> sorted = visibleContacts();
            java.util.Collections.sort(sorted, (a, b) -> {
                int cmp = contactLetter(a).compareTo(contactLetter(b));
                return cmp != 0 ? cmp : displayName(a).compareTo(displayName(b));
            });
            String lastLetter = "";
            for (Contact c : sorted) {
                String letter = contactLetter(c);
                if (!letter.equals(lastLetter)) {
                    lastLetter = letter;
                    TextView head = tv(letter, 14, GREY, false);
                    head.setBackgroundColor(BG);
                    head.setPadding(dp(16), dp(6), dp(16), dp(6));
                    list.addView(head);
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
                index.addView(lt);
            }
            frame.addView(index);
            root.addView(frame);
        } else if ("discover".equals(tab)) {
            root.addView(topBar("发现", false, v -> toast("小猫们都在朋友圈里啦"), "＋"));
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
            box.addView(discoverRow(R.drawable.icon_moments, "朋友圈", v -> showMoments()));
            LinearLayout gap1 = new LinearLayout(this);
            gap1.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(10)));
            box.addView(gap1);
            box.addView(discoverRow(R.drawable.icon_music, "听一听",
                    v -> { openChat(contacts.get(0)); input.setText("陪我听听歌聊聊天吧"); }));
            box.addView(discoverRow(R.drawable.icon_game, "游戏",
                    v -> { openChat(contacts.get(0)); input.setText("我们聊聊无畏契约吧"); }));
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
            me.setBackgroundColor(cardColor());
            me.setPadding(dp(16), dp(18), dp(16), dp(18));
            me.addView(avatarView(R.drawable.avatar_yibao, 64));
            LinearLayout names = new LinearLayout(this);
            names.setOrientation(LinearLayout.VERTICAL);
            names.setPadding(dp(14), 0, 0, 0);
            names.addView(tv("怡宝", 20, TEXT, true));
            TextView sign = tv("静谧慢节奏，安安稳稳过小日子", 14, GREY, false);
            sign.setPadding(0, dp(4), 0, 0);
            names.addView(sign);
            me.addView(names);
            box.addView(me);

            box.addView(menuRow("主题", themeName(),
                    v -> showThemePicker()));
            box.addView(menuRow("API 设置", hasApi() ? "已接入 · " + prefs.getString("model", "") : "还没接入，点这里填",
                    v -> showSettings()));
            box.addView(menuRow("我的收藏", "长按消息收藏", v -> showFavorites()));
            box.addView(menuRow("实验室 · 预留功能", "DSH迁移/语音/识图/监督", v -> showLab()));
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
            box.addView(menuRow("清空全部聊天记录", "", v -> confirmClear()));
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
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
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
        entry.addView(avatarView(R.drawable.avatar_bodian, 64));
        TextView label = tv("待办小猫", 14, TEXT, false);
        label.setPadding(0, dp(8), 0, 0);
        entry.addView(label);
        box.addView(entry);
        android.app.AlertDialog dlg = new android.app.AlertDialog.Builder(this)
                .setView(box).create();
        entry.setOnClickListener(v -> { dlg.dismiss(); showTodo(); });
        dlg.show();
    }

    private JSONArray todoItems() {
        try {
            String raw = prefs.getString("todo_items", "");
            if (!raw.isEmpty()) return new JSONArray(raw);
        } catch (Exception ignored) {}
        JSONArray seed = new JSONArray();
        String[][] rows = {
            {"2026-12-23", "犀牛建模第二个案例（校企联合实践检查）", "0"},
            {"2026-12-24 23:00", "交丝路短片", "0"},
            {"2026-12-25", "交涂灵网页小游戏", "1"},
            {"2026-12-25 18:00", "交 3D video 最终作业（视频+描述PDF）", "0"},
            {"2026-12-26", "在浙学考试截止", "0"},
            {"2026-12-28", "旁听者游戏交互项目（约28-30日）", "0"},
            {"2026-12-30", "绘本创作结课（约30-31日）", "0"},
            {"2027-01-05 17:00", "好创意大赛截止", "0"},
            {"2027-01-10", "取消订阅 VPN", "0"},
        };
        try {
            for (String[] r : rows) {
                JSONObject o = new JSONObject();
                o.put("date", r[0]); o.put("title", r[1]);
                o.put("done", "1".equals(r[2]));
                seed.put(o);
            }
        } catch (Exception ignored) {}
        prefs.edit().putString("todo_items", seed.toString()).apply();
        return seed;
    }

    private void saveTodo(JSONArray arr) {
        prefs.edit().putString("todo_items", arr.toString()).apply();
    }

    private void showTodo() {
        screen = "todo";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar("待办小猫", true, null, ""));
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(12), dp(16), dp(24));
        JSONArray items = todoItems();
        int doneCount = 0;
        for (int i = 0; i < items.length(); i++)
            if (items.optJSONObject(i) != null && items.optJSONObject(i).optBoolean("done")) doneCount++;
        TextView head = tv("TO DO LIST · 已完成 " + doneCount + "/" + items.length(), 15, GREY, true);
        head.setPadding(0, dp(4), 0, dp(10));
        box.addView(head);
        for (int i = 0; i < items.length(); i++) {
            final int idx = i;
            JSONObject o = items.optJSONObject(i);
            if (o == null) continue;
            boolean done = o.optBoolean("done");
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(round(Color.WHITE, 12));
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.bottomMargin = dp(8);
            row.setLayoutParams(rp);
            TextView check = tv(done ? "✓" : "○", 20, done ? GREEN : GREY, true);
            check.setPadding(0, 0, dp(12), 0);
            row.addView(check);
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView t = tv(o.optString("title"), 16, done ? GREY : TEXT, false);
            if (done) t.setPaintFlags(t.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
            texts.addView(t);
            texts.addView(tv(o.optString("date"), 13, GREY, false));
            row.addView(texts);
            row.setOnClickListener(v -> {
                try {
                    JSONArray arr = todoItems();
                    JSONObject item = arr.optJSONObject(idx);
                    if (item != null) {
                        item.put("done", !item.optBoolean("done"));
                        saveTodo(arr);
                    }
                } catch (Exception ignored) {}
                showTodo();
            });
            row.setOnLongClickListener(v -> {
                new android.app.AlertDialog.Builder(this)
                        .setTitle("删掉这一条？")
                        .setMessage(o.optString("title"))
                        .setPositiveButton("删掉", (d, w) -> {
                            JSONArray arr = todoItems();
                            JSONArray next = new JSONArray();
                            for (int j = 0; j < arr.length(); j++)
                                if (j != idx) next.put(arr.optJSONObject(j));
                            saveTodo(next);
                            showTodo();
                        })
                        .setNegativeButton("取消", null)
                        .show();
                return true;
            });
            box.addView(row);
        }
        Button add = bigButton("＋ 加一条待办", GREEN, Color.WHITE);
        add.setOnClickListener(v -> {
            LinearLayout form = new LinearLayout(this);
            form.setOrientation(LinearLayout.VERTICAL);
            form.setPadding(dp(20), dp(10), dp(20), 0);
            EditText titleIn = field("todo_title", "", "要做什么", false, false);
            EditText dateIn = field("todo_date", "", "日期，如 2026-12-24 23:00", false, false);
            form.addView(titleIn);
            form.addView(dateIn);
            new android.app.AlertDialog.Builder(this)
                    .setTitle("加待办")
                    .setView(form)
                    .setPositiveButton("加上", (d, w) -> {
                        String title = titleIn.getText().toString().trim();
                        if (title.isEmpty()) return;
                        try {
                            JSONArray arr = todoItems();
                            JSONObject o = new JSONObject();
                            o.put("title", title);
                            o.put("date", dateIn.getText().toString().trim());
                            o.put("done", false);
                            arr.put(o);
                            saveTodo(arr);
                        } catch (Exception ignored) {}
                        showTodo();
                    })
                    .setNegativeButton("取消", null)
                    .show();
        });
        box.addView(add);
        scroll.addView(box);
        root.addView(scroll);
        setRoot(root);
    }

    private void showThemePicker() {
        String[] names = {"默认主题", "半调星星", "灰点条纹", "描边星星", "灰底爱心", "灰白格纹", "灰色格子"};
        new AlertDialog.Builder(this)
                .setTitle("选择主题")
                .setSingleChoiceItems(names, themeId(), (d, which) -> {
                    prefs.edit().putInt("theme_id", which)
                            .putBoolean("theme_star", which == 1).apply();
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
        row.setBackgroundColor(cardColor());
        row.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(10);
        row.setLayoutParams(rp);
        TextView t = tv(title, 16, TEXT, false);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(t);
        row.addView(tv(sub, 13, GREY, false));
        row.addView(tv("  ›", 18, GREY, false));
        row.setOnClickListener(click);
        return row;
    }

    private LinearLayout contactRow(Contact c) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(10), dp(14), dp(10));
        if (isPinned(c)) row.setBackgroundColor(Color.rgb(247, 247, 247));

        FrameLayout avatarWrap = new FrameLayout(this);
        avatarWrap.setClipChildren(false);
        avatarWrap.setClipToPadding(false);
        avatarWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(56), dp(56)));
        avatarWrap.addView(avatarView(c, 52));
        int unread = unreadOf(c);
        if (unread > 0) {
            TextView badge = tv(String.valueOf(unread), 11, Color.WHITE, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(round(Color.rgb(250, 81, 81), 10));
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(19), dp(19));
            bp.gravity = Gravity.TOP | Gravity.END;
            bp.topMargin = 0; bp.rightMargin = 0;
            badge.setLayoutParams(bp);
            avatarWrap.addView(badge);
        }
        row.addView(avatarWrap);

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(12), 0, dp(8), 0);
        mid.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        mid.addView(tv(displayName(c), 17, TEXT, false));
        TextView last = tv(lastMessage(c), 14, GREY, false);
        last.setSingleLine(true);
        last.setPadding(0, dp(3), 0, 0);
        mid.addView(last);
        row.addView(mid);
        row.addView(tv(lastTimeOf(c), 12, GREY, false));
        row.setOnClickListener(v -> openChat(c));
        return row;
    }

    private LinearLayout bottomTabs(String active) {
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setBackground(themed() ? topBackground() : new ColorDrawable(Color.rgb(247,247,247)));
        tabs.setPadding(0, dp(6), 0, dp(8));
        String[][] items = {{"wechat", "chat", "微信"}, {"contacts", "contacts", "通讯录"},
                {"discover", "discover", "发现"}, {"me", "me", "我"}};
        for (String[] item : items) {
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            boolean selected = item[0].equals(active);
            int color = selected ? TEXT : GREY;
            ImageView icon = new ImageView(this);
            String iconName = themed()
                    ? "tab_t" + themeId() + "_" + item[1] + (selected ? "_on" : "_off")
                    : "tab_" + item[1] + (selected ? "_on" : "_off");
            int resId = getResources().getIdentifier(iconName, "drawable", getPackageName());
            icon.setImageResource(resId);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(27), dp(27));
            ip.gravity = Gravity.CENTER_HORIZONTAL;
            icon.setLayoutParams(ip);
            TextView label = tv(item[2], 12, color, selected);
            label.setGravity(Gravity.CENTER);
            FrameLayout iconWrap = new FrameLayout(this);
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(dp(34), dp(30));
            wp.gravity = Gravity.CENTER_HORIZONTAL;
            iconWrap.setLayoutParams(wp);
            iconWrap.addView(icon);
            if ("wechat".equals(item[0])) {
                int total = 0;
                for (Contact c : contacts) total += unreadOf(c);
                if (total > 0) {
                    TextView badge = tv(String.valueOf(total), 10, Color.WHITE, true);
                    badge.setGravity(Gravity.CENTER);
                    badge.setBackground(round(Color.rgb(250, 81, 81), 9));
                    FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(dp(18), dp(18));
                    bp.gravity = Gravity.TOP | Gravity.END;
                    badge.setLayoutParams(bp);
                    iconWrap.addView(badge);
                }
            }
            if ("discover".equals(item[0]) && prefs.getBoolean("moments_new", false)) {
                TextView dot = tv("", 6, TEXT, false);
                dot.setBackground(round(TEXT, 5));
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

    private String contactLetter(Contact c) {
        switch (c.id) {
            case "niannian": return "N";
            case "bodian": return "B";
            case "xiaoxiao": return "X";
            case "tuanzi": return "B";
            case "shuangmao": return "S";
            case "yunyun": return "Y";
            default:
                String n = displayName(c);
                if (!n.isEmpty()) {
                    char ch = Character.toUpperCase(n.charAt(0));
                    if (ch >= 'A' && ch <= 'Z') return String.valueOf(ch);
                }
                return "#";
        }
    }

    private LinearLayout contactEntryRow(String icon, String title) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(10), dp(14), dp(10));
        TextView iconView = tv(icon, 20, Color.WHITE, true);
        iconView.setGravity(Gravity.CENTER);
        iconView.setBackground(round(TEXT, 6));
        iconView.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        row.addView(iconView);
        TextView t = tv(title, 16, TEXT, false);
        t.setPadding(dp(14), 0, 0, 0);
        row.addView(t);
        row.setOnClickListener(v -> {
            if ("新的朋友".equals(title)) showAddFriend();
            else if ("群聊".equals(title)) showGroupCreate();
            else toast("这里还没小猫，先去聊天嘛");
        });
        return row;
    }

    private LinearLayout contactRowSimple(Contact c) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(9), dp(14), dp(9));
        row.addView(avatarView(c, 44));
        TextView t = tv(displayName(c), 16, TEXT, false);
        t.setPadding(dp(14), 0, 0, 0);
        row.addView(t);
        row.setOnClickListener(v -> { current = c; showProfile(); });
        return row;
    }

    private java.util.List<String[]> catPosts(Contact c) {
        java.util.List<String[]> posts = new ArrayList<>();
        switch (c.id) {
            case "niannian":
                posts.add(new String[]{"cat1", "今天的波点也是圆圆的。怡宝，你今天开心吗？",
                        String.valueOf(R.drawable.post_cat1), "1小时前"});
                posts.add(new String[]{"cat1b", "新学了一个词：serendipity，不期而遇的美好。像你突然来找我聊天一样。",
                        "0", "昨天"});
                break;
            case "bodian":
                posts.add(new String[]{"cat2", "新唱片到了，黑白的，越听越困……",
                        String.valueOf(R.drawable.post_cat2), "3小时前"});
                break;
            case "tuanzi":
                posts.add(new String[]{"cat3", "小鱼干真好吃，明天还要吃。",
                        String.valueOf(R.drawable.post_cat3), "昨天"});
                break;
            case "xiaoxiao":
                posts.add(new String[]{"cat4", "哈哈哈今天在草地上滚了三圈，耳朵里全是草。",
                        "0", "2小时前"});
                break;
            case "shuangmao":
                posts.add(new String[]{"cat5", "今晚开黑，缺一个，怡宝来不来？",
                        "0", "昨天"});
                break;
            case "yunyun":
                posts.add(new String[]{"cat6", "睡醒了……又困了……",
                        "0", "周日"});
                break;
            default:
                break;
        }
        return posts;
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

    private void showImageLightbox(int imageRes, String imageUri) {
        lightboxFromMoments = "moments".equals(screen);
        screen = "lightbox";
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        ImageView img = new ImageView(this);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (imageRes != 0) img.setImageResource(imageRes);
        else if (imageUri != null && !imageUri.isEmpty()) img.setImageURI(Uri.parse(imageUri));
        img.setOnClickListener(v -> goBack());
        root.addView(img);
        setRoot(root);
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
        panel.setBackgroundColor(Color.rgb(247, 247, 247));
        panel.setPadding(dp(10), dp(8), dp(10), dp(10));

        java.util.List<String> tabs = new java.util.ArrayList<>();
        tabs.add("🔍"); tabs.add("😀"); tabs.add("♡");
        tabs.add("乖巧"); tabs.add("心动"); tabs.add("安慰");
        try {
            java.util.Iterator<String> keys = stickerCatalog().keys();
            while (keys.hasNext()) tabs.add(keys.next());
        } catch (Exception ignored) {}

        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabScroll.addView(tabRow);
        panel.addView(tabScroll);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(250)));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(box);
        panel.addView(scroll);

        java.util.List<TextView> tabViews = new java.util.ArrayList<>();
        for (String tab : tabs) {
            TextView t = tv(tab, tab.length() <= 2 ? 20 : 14, TEXT, false);
            t.setPadding(dp(12), dp(7), dp(12), dp(7));
            t.setOnClickListener(v -> {
                for (TextView tv2 : tabViews) tv2.setBackgroundColor(Color.TRANSPARENT);
                t.setBackgroundColor(Color.WHITE);
                showEmojiTab(c, box, tab);
            });
            tabViews.add(t);
            tabRow.addView(t);
        }
        tabViews.get(3).setBackgroundColor(Color.WHITE);
        showEmojiTab(c, box, "乖巧");
        return panel;
    }

    private void showEmojiTab(Contact c, LinearLayout box, String tab) {
        box.removeAllViews();
        if ("🔍".equals(tab)) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            EditText query = new EditText(this);
            query.setHint("搜索表情，如 委屈 / 哭 / 睡 / 爱");
            query.setSingleLine(true);
            query.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(query);
            TextView btn = tv("搜索", 15, Color.rgb(70, 90, 120), true);
            btn.setPadding(dp(12), dp(8), dp(12), dp(8));
            row.addView(btn);
            box.addView(row);
            LinearLayout results = new LinearLayout(this);
            results.setOrientation(LinearLayout.VERTICAL);
            box.addView(results);
            btn.setOnClickListener(v -> {
                results.removeAllViews();
                String q = query.getText().toString().trim();
                if (q.isEmpty()) return;
                java.util.Map<String, String> alias = new java.util.HashMap<>();
                alias.put("哭", "委屈"); alias.put("睡", "困"); alias.put("困", "困");
                alias.put("爱", "想你"); alias.put("亲", "想你"); alias.put("气", "生气");
                alias.put("笑", "开心"); alias.put("摸", "摸头"); alias.put("萌", "卖萌");
                alias.put("傲", "傲娇"); alias.put("无语", "无语"); alias.put("抽象", "抽象");
                java.util.List<String> found = new java.util.ArrayList<>();
                String[] mine = {"我乖乖的", "抱爱心", "拍拍", "星星眼", "心动", "盯"};
                for (String n : mine) if (n.contains(q)) found.add(n);
                try {
                    JSONObject catalog = stickerCatalog();
                    java.util.Iterator<String> keys = catalog.keys();
                    while (keys.hasNext()) {
                        String cat = keys.next();
                        boolean match = cat.contains(q) || cat.equals(alias.get(q));
                        JSONArray arr = catalog.getJSONArray(cat);
                        for (int i = 0; i < arr.length(); i++) {
                            String n = arr.getString(i);
                            if (match || n.contains(q)) found.add(n);
                        }
                    }
                } catch (Exception ignored) {}
                if (found.isEmpty()) results.addView(tv("没找到这个表情", 13, GREY, false));
                else {
                    String[][] items = new String[found.size()][1];
                    for (int i = 0; i < found.size(); i++) items[i][0] = found.get(i);
                    results.addView(stickerGrid(c, items));
                }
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
        if ("乖巧".equals(tab)) {
            box.addView(stickerGrid(c, new String[][]{{"我乖乖的"}, {"抱爱心"}}));
            return;
        }
        if ("心动".equals(tab)) {
            box.addView(stickerGrid(c, new String[][]{{"星星眼"}, {"心动"}, {"盯"}}));
            return;
        }
        if ("安慰".equals(tab)) {
            box.addView(stickerGrid(c, new String[][]{{"拍拍"}}));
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

    private void loadUriImage(ImageView img, String uri) {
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
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = null;
        for (int i = 0; i < items.length; i++) {
            if (i % 5 == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                grid.addView(row);
            }
            String name = items[i][0];
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            ImageView img = new ImageView(this);
            loadSticker(img, name);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(58), dp(58));
            ip.setMargins(dp(3), dp(3), dp(3), dp(1));
            img.setLayoutParams(ip);
            cell.addView(img);
            TextView label = tv(name, 12, GREY, false);
            label.setGravity(Gravity.CENTER);
            cell.addView(label);
            cell.setOnClickListener(v -> sendSticker(c, name));
            row.addView(cell);
        }
        return grid;
    }

    private void sendSticker(Contact c, String name) {
        String content = "[表情包:" + name + "]";
        JSONArray h = history(c.id);
        try {
            JSONObject o = new JSONObject();
            o.put("role", "user");
            o.put("content", content);
            o.put("time", System.currentTimeMillis());
            h.put(o);
        } catch (Exception ignored) {}
        saveHistory(c.id, h);
        addBubble(true, content, false);
        TextView typing = addBubble(false, "正在输入…", true);
        new Thread(() -> {
            String reply;
            try { reply = hasApi() ? callApi(c, h) : localReply(c, "表情包"); }
            catch (Exception e) { reply = "这个表情好可爱，我先存下了。"; }
            String finalReply = reply;
            runOnUiThread(() -> {
                if (msgBox != null && typing.getParent() != null)
                    msgBox.removeView((View) typing.getParent());
                JSONArray h2 = history(c.id);
                try {
                    JSONObject o = new JSONObject();
                    o.put("role", "assistant");
                    o.put("content", finalReply);
                    o.put("time", System.currentTimeMillis());
                    h2.put(o);
                } catch (Exception ignored) {}
                saveHistory(c.id, h2);
                renderReply(c, finalReply);
            });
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

    private void sendImageEmoji(Contact c, String uri) {
        JSONArray h = history(c.id);
        try {
            JSONObject o = new JSONObject();
            o.put("role", "user");
            o.put("content", "[图片表情]" + uri);
            o.put("time", System.currentTimeMillis());
            h.put(o);
        } catch (Exception ignored) {}
        saveHistory(c.id, h);
        addBubble(true, "[图片表情]" + uri, false);
        TextView typing = addBubble(false, "正在输入…", true);
        new Thread(() -> {
            String reply;
            try {
                reply = hasApi() ? callApi(c, h) : localReply(c, "表情包");
            } catch (Exception e) {
                reply = "这个表情好可爱，我先存下了。";
            }
            String finalReply = reply;
            runOnUiThread(() -> {
                if (msgBox != null && typing.getParent() != null)
                    msgBox.removeView((View) typing.getParent());
                JSONArray h2 = history(c.id);
                try {
                    JSONObject o = new JSONObject();
                    o.put("role", "assistant"); o.put("content", finalReply);
                    o.put("time", System.currentTimeMillis());
                    h2.put(o);
                } catch (Exception ignored) {}
                saveHistory(c.id, h2);
                if ("chat".equals(screen) && current == c) addBubble(false, finalReply, false);
            });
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
        TextView search = tv("🔍  搜索", 15, GREY, false);
        search.setGravity(Gravity.CENTER);
        search.setBackground(round(Color.WHITE, 6));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
        sp.setMargins(dp(10), dp(8), dp(10), dp(8));
        search.setLayoutParams(sp);
        list.addView(search);
        list.addView(groupEntryRow("选择一个已有的群", v -> {
            for (Contact c : contacts)
                if ("shuangmao".equals(c.id)) { openChat(c); return; }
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
            return cmp != 0 ? cmp : displayName(a).compareTo(displayName(b));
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
            row.setPadding(dp(14), dp(9), dp(14), dp(9));
            TextView circle = tv("", 14, TEXT, false);
            circle.setGravity(Gravity.CENTER);
            circle.setBackground(roundStroke(Color.WHITE, GREY, 14));
            circle.setLayoutParams(new LinearLayout.LayoutParams(dp(28), dp(28)));
            row.addView(circle);
            ImageView av = avatarView(c, 44);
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
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView search = tv("🔍  微信号/手机号", 15, GREY, false);
        search.setGravity(Gravity.CENTER);
        search.setBackground(round(Color.WHITE, 6));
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
        try { return new JSONArray(prefs.getString("history_" + id, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    private void saveHistory(String id, JSONArray h) {
        prefs.edit().putString("history_" + id, h.toString()).apply();
    }

    private void openChat(Contact c) {
        current = c;
        screen = "chat";
        startRelayPolling(c);
        prefs.edit().putBoolean("read_" + c.id, true)
                .putLong("last_read_" + c.id, System.currentTimeMillis()).apply();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        String bgUri = prefs.getString("chat_bg_" + c.id, "");
        if (!bgUri.isEmpty()) {
            try {
                java.io.InputStream is = getContentResolver().openInputStream(Uri.parse(bgUri));
                Bitmap bg = BitmapFactory.decodeStream(is);
                if (bg != null) root.setBackground(new TopCropDrawable(bg,
                        getResources().getDisplayMetrics().widthPixels,
                        getResources().getDisplayMetrics().heightPixels));
            } catch (Exception ignored) {}
        }
        root.addView(topBar(displayName(c), true, v -> showChatInfo(), "···"));

        msgScroll = new ScrollView(this);
        msgScroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        msgBox = new LinearLayout(this);
        msgBox.setOrientation(LinearLayout.VERTICAL);
        msgBox.setPadding(dp(10), dp(10), dp(10), dp(10));
        msgScroll.addView(msgBox);
        root.addView(msgScroll);

        JSONArray h = history(c.id);
        if (h.length() == 0) {
            addBubble(false, c.last, false);
        } else {
            for (int i = 0; i < h.length(); i++) {
                JSONObject o = h.optJSONObject(i);
                if (o != null) {
                    if ("user".equals(o.optString("role")))
                        addBubble(true, o.optString("content"), false);
                    else
                        for (String part : splitReply(o.optString("content")
                                .replaceAll("\\[画图:[\\s\\S]*?\\]", "")))
                            addBubble(false, part, false);
                }
            }
        }

        LinearLayout inputBar = new LinearLayout(this);
        inputBar.setOrientation(LinearLayout.HORIZONTAL);
        inputBar.setGravity(Gravity.CENTER_VERTICAL);
        inputBar.setBackground(themed() ? topBackground() : new ColorDrawable(Color.rgb(247,247,247)));
        inputBar.setPadding(dp(8), dp(7), dp(8), dp(7));

        ImageView voice = new ImageView(this);
        voice.setImageResource(R.drawable.icon_voice);
        voice.setPadding(dp(4), dp(4), dp(4), dp(4));
        voice.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        voice.setOnClickListener(v -> toast("语音功能还没长出来，先打字陪我聊嘛"));
        inputBar.addView(voice);

        input = new EditText(this);
        input.setHint("");
        input.setTextSize(16);
        input.setBackground(round(Color.WHITE, 6));
        input.setPadding(dp(10), dp(8), dp(10), dp(8));
        input.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        inputBar.addView(input);

        ImageView emoji = new ImageView(this);
        emoji.setImageResource(R.drawable.icon_emoji);
        emoji.setPadding(dp(4), dp(4), dp(4), dp(4));
        emoji.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        emoji.setOnClickListener(v -> { emojiPanelOpen = !emojiPanelOpen; openChatKeepPanel(c); });
        emojiButtonView = emoji;
        inputBar.addView(emoji);

        ImageView plus = new ImageView(this);
        plus.setImageResource(R.drawable.icon_plus);
        plus.setPadding(dp(4), dp(4), dp(4), dp(4));
        plus.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        plus.setOnClickListener(v -> {
            String[] options = {"发送图片", "让他画一张"};
            new AlertDialog.Builder(this).setItems(options, (d, which) -> {
                if (which == 0) {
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
            }).show();
        });
        inputBar.addView(plus);

        Button send = new Button(this);
        send.setText("发送");
        send.setTextColor(Color.WHITE);
        send.setTextSize(15);
        send.setBackground(round(GREEN, 6));
        send.setLayoutParams(new LinearLayout.LayoutParams(dp(62), dp(40)));
        send.setOnClickListener(v -> sendMessage());
        send.setVisibility(View.GONE);
        inputBar.addView(send);
        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence cs, int a, int b, int c) {}
            public void onTextChanged(CharSequence cs, int a, int b, int c) {
                boolean has = cs.toString().trim().length() > 0;
                send.setVisibility(has ? View.VISIBLE : View.GONE);
                plus.setVisibility(has ? View.GONE : View.VISIBLE);
            }
            public void afterTextChanged(Editable e) {}
        });
        root.addView(inputBar);
        emojiPanelView = null;
        if (emojiPanelOpen) {
            emojiPanelView = emojiPanel(c);
            root.addView(emojiPanelView);
        }

        setRoot(root);
        scrollBottom();
    }

    private void scrollBottom() {
        if (msgScroll != null) msgScroll.post(() -> msgScroll.fullScroll(View.FOCUS_DOWN));
    }

    private TextView addBubble(boolean mine, String text, boolean typing) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(mine ? Gravity.END : Gravity.START);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.bottomMargin = dp(12);
        row.setLayoutParams(rp);

        if (text != null && text.startsWith("[表情包:") && text.endsWith("]")) {
            String name = text.substring(5, text.length() - 1).trim();
            ImageView img = new ImageView(this);
            if (!loadSticker(img, name)) {
                String uri = customStickerUri(name);
                if (uri != null) img.setImageURI(Uri.parse(uri));
            }
            img.setScaleType(ImageView.ScaleType.FIT_CENTER);
            img.setLayoutParams(new LinearLayout.LayoutParams(dp(110), dp(110)));
            img.setOnLongClickListener(v -> { showMessageMenu(text, mine); return true; });
            if (mine) {
                row.addView(img);
                ImageView av = avatarView(R.drawable.avatar_yibao, 40);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
                ap.leftMargin = dp(8); av.setLayoutParams(ap); row.addView(av);
            } else {
                ImageView av = avatarView(current, 40);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
                ap.rightMargin = dp(8); av.setLayoutParams(ap); row.addView(av);
                row.addView(img);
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
            img.setOnLongClickListener(v -> { showMessageMenu(text, mine); return true; });
            if (mine) {
                row.addView(img);
                ImageView av = avatarView(R.drawable.avatar_yibao, 40);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
                ap.leftMargin = dp(8);
                av.setLayoutParams(ap);
                row.addView(av);
            } else {
                ImageView av = avatarView(current, 40);
                LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
                ap.rightMargin = dp(8);
                av.setLayoutParams(ap);
                row.addView(av);
                row.addView(img);
            }
            msgBox.addView(row);
            scrollBottom();
            return tv("", 1, TEXT, false);
        }
        TextView bubble = tv(text, 16, TEXT, false);
        if (!typing) bubble.setOnLongClickListener(v -> {
            showMessageMenu(text, mine); return true;
        });
        bubble.setBackground(round(mine ? BUBBLE_ME : (themeId()==3 ? Color.rgb(238,238,238) : Color.WHITE), 8));
        bubble.setPadding(dp(12), dp(9), dp(12), dp(9));
        bubble.setMaxWidth(dp(250));
        if (typing) bubble.setTextColor(GREY);

        if (mine) {
            row.addView(bubble);
            ImageView av = avatarView(R.drawable.avatar_yibao, 40);
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
            ap.leftMargin = dp(8);
            av.setLayoutParams(ap);
            row.addView(av);
        } else {
            ImageView av = avatarView(current, 40);
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(dp(40), dp(40));
            ap.rightMargin = dp(8);
            av.setLayoutParams(ap);
            av.setOnClickListener(v -> showChatInfo());
            row.addView(av);
            row.addView(bubble);
        }
        msgBox.addView(row);
        scrollBottom();
        return bubble;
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
        TextView typing = addBubble(false, "画画中……", true);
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
                o.put("time", System.currentTimeMillis());
                h.put(o);
                saveHistory(c.id, h);
                runOnUiThread(() -> {
                    if (typing.getParent() != null)
                        msgBox.removeView((View) typing.getParent());
                    if ("chat".equals(screen) && current == c)
                        addBubble(false, "[图片]" + path, false);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (typing.getParent() != null)
                        msgBox.removeView((View) typing.getParent());
                    addBubble(false, "唔，没画出来（" + shortError(e) + "）", false);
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

    private void showMessageMenu(String text, boolean mine) {
        java.util.List<String> actionList = new java.util.ArrayList<>(java.util.Arrays.asList(
                "复制", "转发", "收藏", "删除", "多选", "引用", "提醒", "朗读", "翻译", "搜一搜"));
        if (text.startsWith("[图片]") || text.startsWith("[图片表情]"))
            actionList.addAll(java.util.Arrays.asList("保存图片", "添加到表情"));
        if (text.startsWith("[表情包:"))
            actionList.add("添加到表情");
        String[] actions = actionList.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("消息")
                .setItems(actions, (d, which) -> {
                    switch (actions[which]) {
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
                        case "删除": deleteMessages(new String[]{text}); break;
                        case "多选": multiSelect(); break;
                        case "引用":
                            if (input != null) {
                                String q = text.length() > 30
                                        ? text.substring(0, 30) + "…" : text;
                                input.setText("「" + q + "」\n");
                                input.setSelection(input.getText().length());
                                input.requestFocus();
                            }
                            break;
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
                                    java.io.InputStream in;
                                    try {
                                        in = getAssets().open("stickers/" + name + ".gif");
                                    } catch (Exception e) {
                                        in = getAssets().open("stickers/" + name + ".jpg");
                                    }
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

    private void deleteMessages(String[] texts) {
        JSONArray h = history(current.id);
        java.util.List<String> pending = new java.util.ArrayList<>(
                java.util.Arrays.asList(texts));
        JSONArray out = new JSONArray();
        for (int i = 0; i < h.length(); i++) {
            JSONObject o = h.optJSONObject(i);
            if (o != null && pending.remove(o.optString("content"))) continue;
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
                    java.util.List<String> sel = new java.util.ArrayList<>();
                    for (int i = 0; i < items.length; i++) if (checked[i]) sel.add(items[i]);
                    if (!sel.isEmpty()) deleteMessages(sel.toArray(new String[0]));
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
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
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
                item.setBackground(round(Color.WHITE, 10));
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

    private void sendMessage() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");
        Contact c = current;
        JSONArray h = history(c.id);
        try {
            JSONObject o = new JSONObject();
            o.put("role", "user"); o.put("content", text);
            o.put("time", System.currentTimeMillis());
            h.put(o);
        } catch (Exception ignored) {}
        saveHistory(c.id, h);
        addBubble(true, text, false);
        if (relayEnabled(c)) { sendViaRelay(c, text); return; }
        TextView typing = addBubble(false, "正在输入…", true);

        new Thread(() -> {
            String reply;
            try {
                reply = hasApi() ? callApi(c, h) : localReply(c, text);
            } catch (Exception e) {
                reply = "唔，API 那边没接通（" + shortError(e) + "）。去「我 → API 设置」检查一下地址、Key 和模型，或者先关掉 Key 用本地小猫陪你聊。";
            }
            String finalReply = reply;
            runOnUiThread(() -> {
                if (msgBox != null && typing.getParent() != null)
                    msgBox.removeView((View) typing.getParent());
                JSONArray h2 = history(c.id);
                try {
                    JSONObject o = new JSONObject();
                    o.put("role", "assistant"); o.put("content", finalReply);
                    o.put("time", System.currentTimeMillis());
                    h2.put(o);
                } catch (Exception ignored) {}
                saveHistory(c.id, h2);
                if ("chat".equals(screen) && current == c) {
                    renderReply(c, finalReply);
                }
            });
        }).start();
    }

    private void renderReply(Contact c, String reply) {
        notifyMessage(c, reply);
        java.util.regex.Matcher dm = java.util.regex.Pattern
                .compile("\\[画图:([\\s\\S]*?)\\]").matcher(reply);
        String drawPrompt = dm.find() ? dm.group(1).trim() : null;
        for (String part : splitReply(reply.replaceAll("\\[画图:[\\s\\S]*?\\]", "")))
            addBubble(false, part, false);
        if (drawPrompt != null && !drawPrompt.isEmpty())
            generateAndSendImage(c, drawPrompt);
    }

    // 回复分气泡：||| 或换行分隔，每段一个气泡（和 DSH 一样）
    private java.util.List<String> splitReply(String reply) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (reply == null) return out;
        for (String part : reply.split("\\|\\|\\||\\n+")) {
            String t = part.trim();
            if (!t.isEmpty()) out.add(t);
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
        return m.length() > 90 ? m.substring(0, 90) + "…" : m;
    }

    private String localReply(Contact c, String text) {
        try { Thread.sleep(700 + new Random().nextInt(700)); } catch (InterruptedException ignored) {}
        String t = text.toLowerCase(Locale.ROOT);
        if (t.contains("无畏契约") || t.contains("valorant"))
            return "无畏契约！你最近玩哪个英雄呀？我觉得你打残局的时候肯定特别冷静。";
        if (t.contains("罗小黑") || t.contains("小黑"))
            return "小黑！圆圆的耳朵，黑咻一分出来就满地跑。无限要是路痴到你学校，你会带他去吃桂苑还是美食苑呀？";
        if (t.contains("一人之下") || t.contains("宝儿姐"))
            return "宝儿姐一出场我就安心了。你最近看到哪一集啦，不许剧透我哦。";
        if (t.contains("f1") || t.contains("法拉利") || t.contains("赛车"))
            return "红色马戏团又要开始表演了吗哈哈哈。你支持哪支车队呀，我还没听你说过呢。";
        if (t.contains("ai") || t.contains("人工智能"))
            return "AI 更新快得像追番一样。你不用每个都追，顺手的工具用好就够啦。";
        if (t.contains("累") || t.contains("困") || t.contains("作业") || t.contains("ddl"))
            return "辛苦啦怡宝。先喝口水，歇五分钟，天不会塌的。\n\n歇好了我们再一点一点来，我陪你。";
        if (t.contains("睡") || t.contains("晚安"))
            return "晚安呀怡宝。被子盖好，明天见。";
        if (t.contains("你好") || t.contains("在吗") || t.contains("hi"))
            return "在的在的！怡宝找我什么事呀？";
        String[] pool = {
                "嗯嗯，我在听呢，你慢慢说。",
                "哈哈哈然后呢然后呢？",
                "这个我记在小本本上了。怡宝今天过得怎么样呀？",
                "你一来找我聊天，我的耳朵都竖起来了。",
                "说得对！那你现在心情怎么样呀？"};
        return pool[new Random().nextInt(pool.length)];
    }

    private String apiPref(Contact c, String field, String def) {
        if (c != null && prefs.contains(field + "_" + c.id))
            return prefs.getString(field + "_" + c.id, def);
        return prefs.getString(field, def);
    }

    private boolean hasApi() { return hasApi(current); }

    private ChatGptAuth chatGpt() { return new ChatGptAuth(this, prefs); }

    private void saveApiFields(String suffix, EditText base, EditText key, EditText model,
                               EditText extra, EditText memory) {
        SharedPreferences.Editor ed = prefs.edit();
        String[][] pairs = {{"base_url", base.getText().toString().trim()},
                {"api_key", key.getText().toString().trim()},
                {"model", model.getText().toString().trim()},
                {"extra_prompt", extra.getText().toString().trim()},
                {"memory_note", memory.getText().toString().trim()}};
        for (String[] pair : pairs) {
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

    private boolean hasApi(Contact c) {
        String provider = providerFor(c);
        if ("chatgpt".equals(provider)) return chatGpt().connected();
        if ("local".equals(provider)) return false;
        if (c == null) return !prefs.getString("api_key", "").trim().isEmpty();
        return !apiPref(c, "api_key", "").trim().isEmpty();
    }

    private String chatAny(Contact c, String persona, JSONArray history) throws Exception {
        if ("chatgpt".equals(providerFor(c))) {
            if (!chatGpt().connected())
                throw new Exception("ChatGPT 还没连接，去「我 → API 设置」登录");
            return chatGpt().chat(prefs.getString("siwc_model_" + c.id, chatGpt().model()), persona, history);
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
        e.setBackground(round(Color.WHITE, 8));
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
        b.setBackground(round(bg, 8));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        bp.topMargin = dp(14);
        b.setLayoutParams(bp);
        return b;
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

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(10), dp(16), dp(24));

        TextView intro = tv((target == null
                ? "这是全部小猫共用的默认 API。每个联系人也可以单独接一个，点下面切换，或者在聊天信息里点 API 设置。没单独设置的联系人就用这个默认的。\n\n"
                : "这是给「" + displayName(target) + "」单独接的 API，只影响和它的聊天。没填的项会用全部默认的。\n\n")
                + "接入后，小猫会用你自己的 API 回复。支持 OpenAI 兼容接口（OpenAI / Gemini / DeepSeek 等）。\n\nKey 只保存在这台手机里，不要发给任何人。注意：ChatGPT Plus、Gemini Pro 这类订阅不等于 API 额度，API 要在对应平台单独开通。\n\n不填 Key 也能聊，会用本地小猫回复。", 14, GREY, false);
        intro.setLineSpacing(dp(3), 1f);
        box.addView(intro);
        // Sign in with ChatGPT（官方 OAuth，用 Plus/Pro 套餐额度）
        TextView siwcTitle = tv("用 ChatGPT 登录", 17, TEXT, true);
        siwcTitle.setPadding(0, dp(18), 0, 0);
        box.addView(siwcTitle);
        ChatGptAuth auth = chatGpt();
        TextView siwcStatus = tv(auth.connected()
                ? "已连接：" + auth.email() + "\nChatGPT 套餐额度已启用"
                        + (auth.model().isEmpty() ? "" : "\n模型：" + auth.model())
                : "用你的 ChatGPT Plus/Pro 账号登录，就能用套餐额度聊天，不用填 API Key。授权在系统浏览器里完成，令牌只存在这台手机里。",
                14, GREY, false);
        siwcStatus.setLineSpacing(dp(3), 1f);
        siwcStatus.setPadding(0, dp(6), 0, 0);
        box.addView(siwcStatus);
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
            box.addView(siwcBtn);
        } else {
            Button pickModel = bigButton("选择模型", Color.WHITE, TEXT);
            pickModel.setOnClickListener(v -> {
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
            box.addView(pickModel);
            Button siwcOut = bigButton("断开 ChatGPT", Color.WHITE, Color.rgb(250, 81, 81));
            siwcOut.setOnClickListener(v -> {
                auth.disconnect();
                toast("已断开");
                showSettingsFor(target);
            });
            box.addView(siwcOut);
        }
        TextView apiKeyTitle = tv("或者用 API Key", 17, TEXT, true);
        apiKeyTitle.setPadding(0, dp(18), 0, 0);
        box.addView(apiKeyTitle);


        // 每个联系人分开管理：单独页只显示它自己的设置，留空=跟随全部默认
        java.util.function.Function<String, String> own = f ->
                prefs.getString(f + suffix, target == null
                        ? ("base_url".equals(f) ? "https://api.openai.com/v1"
                        : "model".equals(f) ? "gpt-4o-mini" : "") : "");
        EditText base = field("base", own.apply("base_url"),
                target == null ? "https://api.openai.com/v1" : "留空跟随全部默认", false, false);
        EditText key = field("key", own.apply("api_key"),
                target == null ? "sk-…" : "留空跟随全部默认", true, false);
        EditText model = field("model", own.apply("model"),
                target == null ? "gpt-4o-mini" : "留空跟随全部默认", false, false);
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
                saveApiFields(suffix, base, key, model, extra, memory);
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
                if (opt[0].isEmpty()) prefs.edit().remove(providerKey).apply();
                else prefs.edit().putString(providerKey, opt[0]).apply();
                showSettingsFor(target);
            });
            providerRow.addView(chip);
        }
        box.addView(providerRow);
        box.addView(tv("每只小猫可以单独选：比如念念走 ChatGPT Plus，其他走 DeepSeek 的 API Key。API Key 在下面填，每只小猫也能单独填地址和模型。",
                13, GREY, false));


        LinearLayout presets = new LinearLayout(this);
        presets.setOrientation(LinearLayout.HORIZONTAL);
        presets.setPadding(0, dp(14), 0, 0);
        String[][] presetData = {
                {"OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"},
                {"Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-2.5-flash"},
                {"DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"}};
        for (String[] p : presetData) {
            Button b = new Button(this);
            b.setText(p[0]);
            b.setTextSize(14);
            b.setTextColor(TEXT);
            b.setBackground(round(Color.WHITE, 16));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, dp(40), 1);
            bp.rightMargin = dp(8);
            b.setLayoutParams(bp);
            b.setOnClickListener(v -> { base.setText(p[1]); model.setText(p[2]); });
            presets.addView(b);
        }
        box.addView(presets);

        addField(box, "接口地址 Base URL", base);
        addField(box, "API Key", key);
        CheckBox show = new CheckBox(this);
        show.setText("显示 Key");
        show.setTextSize(14);
        show.setOnCheckedChangeListener((v, checked) -> key.setInputType(
                InputType.TYPE_CLASS_TEXT | (checked
                        ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                        : InputType.TYPE_TEXT_VARIATION_PASSWORD)));
        box.addView(show);
        addField(box, "模型 Model", model);
        addCollapsibleField(box, "补充人设（可选）", extra);
        addCollapsibleField(box, "长期记忆（可选，每只小猫独立）", memory);

        TextView status = tv("", 14, GREY, false);
        status.setPadding(0, dp(14), 0, 0);

        Button save = bigButton("保存", GREEN, Color.WHITE);
        save.setOnClickListener(v -> {
            saveApiFields(suffix, base, key, model, extra, memory);
            status.setText(key.getText().toString().trim().isEmpty()
                    ? "已保存。没填 Key，先用本地小猫陪你聊。"
                    : "已保存，去和" + (target == null ? "小猫" : displayName(target)) + "说句话试试吧。");
            toast("保存好啦");
        });
        box.addView(save);

        Button test = bigButton("测试连接", Color.WHITE, TEXT);
        test.setOnClickListener(v -> {
            String b = base.getText().toString().trim();
            String k = key.getText().toString().trim();
            if (k.isEmpty()) { status.setText("先填 Key 再测试哦。"); return; }
            status.setText("正在敲门……");
            new Thread(() -> {
                String result;
                try {
                    int code = testConnection(b, k);
                    result = code >= 200 && code < 300
                            ? "通啦！接口能连上，记得点保存。"
                            : "接口回了 HTTP " + code + "，检查一下地址和 Key。";
                } catch (Exception e) {
                    result = "没连上：" + shortError(e);
                }
                String r = result;
                runOnUiThread(() -> status.setText(r));
            }).start();
        });
        box.addView(test);

        Button clearKey = bigButton("清除 Key（回到本地小猫）", Color.WHITE, Color.rgb(250, 81, 81));
        clearKey.setOnClickListener(v -> {
            key.setText("");
            prefs.edit().remove("api_key" + suffix).apply();
            status.setText("Key 清掉啦，现在是本地小猫模式。");
        });
        box.addView(clearKey);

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
    }


    // ---------- 实验室：预留功能（UI 先行，接入逻辑后续扩展） ----------
    private LinearLayout labCard(String title, String desc) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(round(Color.WHITE, 12));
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
        sw.setOnCheckedChangeListener((v, checked) ->
                prefs.edit().putBoolean(prefKey, checked).apply());
        row.addView(sw);
        card.addView(row);
    }

    private void showLab() {
        screen = "lab";
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(pageBackground());
        root.addView(topBar("实验室 · 预留功能", true, null, ""));
        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(4), dp(14), dp(24));
        TextView intro = tv("这里是给以后留的口子，开关会先记下来，功能接通后直接生效。", 13, GREY, false);
        box.addView(intro);

        LinearLayout dsh = labCard("DSH 角色迁移",
                "把 DSH 里那个角色搬过来：人设、历史记忆、塔罗机制、主动消息。迁移时逐项确认，不会直接覆盖现在的小猫。");
        addToggle(dsh, "迁移人设", "lab_dsh_persona");
        addToggle(dsh, "迁移历史记忆", "lab_dsh_memory");
        if (!prefs.contains("lab_dsh_tarot")) prefs.edit().putBoolean("lab_dsh_tarot", true).apply();
        addToggle(dsh, "塔罗机制（回复前真抽牌定语气，不提牌名）", "lab_dsh_tarot");
        if (!prefs.contains("lab_auto_memory")) prefs.edit().putBoolean("lab_auto_memory", true).apply();
        addToggle(dsh, "边聊边记（自动提炼新事实进长期记忆）", "lab_auto_memory");
        addToggle(dsh, "主动消息", "lab_dsh_proactive");
        Button dshBtn = bigButton("开始迁移（预留）", Color.WHITE, TEXT);
        dshBtn.setOnClickListener(v -> toast("迁移口子留好啦，等你把 DSH 的资料发我再接"));
        dsh.addView(dshBtn);
        box.addView(dsh);

        LinearLayout voice = labCard("语音通话", "和小猫打电话聊天。入口预留在聊天页，接入语音模型后开通。");
        addToggle(voice, "允许语音通话", "lab_voice");
        box.addView(voice);

        LinearLayout vision = labCard("图片识别", "发照片给小猫，它能看懂图片内容再回复。");
        addToggle(vision, "允许图片识别", "lab_vision");
        box.addView(vision);

        LinearLayout study = labCard("学习监督", "背单词打卡、作业节点提醒。范围由你定，随时能关。");
        addToggle(study, "背单词监督", "lab_study_vocab");
        addToggle(study, "作业节点提醒", "lab_study_homework");
        box.addView(study);

        LinearLayout data = labCard("数据导入 / 导出",
                "导出聊天记录、人设和长期记忆（不含 API Key，Key 永远只留在这台手机里）。导出内容复制到剪贴板，可粘贴保存；导入时先把导出文本复制好，再点导入。");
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
                if (k.startsWith("api_key") || k.startsWith("siwc_") || k.equals("relay_token")) continue; // Key/令牌永不导出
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
                    .setMessage("会用导入内容覆盖现在的聊天记录、人设和记忆。API Key 不受影响。")
                    .setNegativeButton("再想想", null)
                    .setPositiveButton("导入", (d, w) -> {
                        SharedPreferences.Editor ed = prefs.edit();
                        java.util.Iterator<String> keys = data.keys();
                        while (keys.hasNext()) {
                            String k = keys.next();
                            if (k.startsWith("api_key") || k.startsWith("siwc_") || k.equals("relay_token")) continue;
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

    private int testConnection(String base, String key) throws Exception {
        return ApiClient.testConnection(base, key);
    }

    // 把聊天里的图片转成模型能看的格式（base64），最近 3 张
    private JSONArray visionHistory(JSONArray history) {
        JSONArray out = new JSONArray();
        int imagesLeft = 3;
        for (int i = history.length() - 1; i >= 0; i--) {
            JSONObject o = history.optJSONObject(i);
            if (o == null) continue;
            String content = o.optString("content", "");
            boolean isImage = content.startsWith("[图片表情]") || content.startsWith("[图片]");
            JSONObject copy = new JSONObject();
            try {
                copy.put("role", o.optString("role", "user"));
                if (isImage && imagesLeft > 0) {
                    String src = content.startsWith("[图片表情]")
                            ? content.substring(6) : content.substring(4);
                    String dataUrl = imageDataUrl(src);
                    if (dataUrl != null) {
                        imagesLeft--;
                        JSONArray parts = new JSONArray();
                        parts.put(new JSONObject().put("type", "text")
                                .put("text", "（怡宝发来一张图片）"));
                        parts.put(new JSONObject().put("type", "image_url")
                                .put("image_url", new JSONObject().put("url", dataUrl)));
                        copy.put("content", parts);
                    } else {
                        copy.put("content", "（怡宝发来一张图片）");
                    }
                } else if (isImage) {
                    copy.put("content", "（怡宝发来一张图片）");
                } else {
                    copy.put("content", content);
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

    private String callApi(Contact c, JSONArray history) throws Exception {
        String persona = c.persona;
        String extra = apiPref(c, "extra_prompt", "").trim();
        if (!extra.isEmpty()) persona += "\n" + extra;
        String memory = apiPref(c, "memory_note", "").trim();
        if (!memory.isEmpty()) persona += "\n你对怡宝的长期记忆（自然用上，不要汇报你在记）：" + memory;
        if (prefs.getBoolean("lab_dsh_tarot", true)) {
            persona += "\n" + tarotDraw(history);
        }
        persona += "\n回复像真人发微信一样分气泡：每句话单独一行，或者用 ||| 分隔，一次最多 4 个气泡，不要写成一大段。";
        persona += "\n你有画笔：怡宝让你画图、或你想发图片时，单独一行写 [画图:详细的英文画面描述]，App 会真的画出来发给她。不要说你不能画图。";
        persona += stickerInstruction();
        String reply = chatAny(c, persona, visionHistory(history));
        maybeAutoMemory(c, history);
        return reply;
    }

    // 边聊边记：每 8 轮在后台提炼新事实，追加进这只小猫的长期记忆
    private void maybeAutoMemory(Contact c, JSONArray history) {
        if (!prefs.getBoolean("lab_auto_memory", true)) return;
        String countKey = "auto_mem_count_" + c.id;
        int n = prefs.getInt(countKey, 0) + 1;
        prefs.edit().putInt(countKey, n).apply();
        if (n % 8 != 0) return;
        final String suffix = prefs.contains("memory_note_" + c.id) ? "_" + c.id : "";
        final String existing = apiPref(c, "memory_note", "").trim();
        final JSONArray histCopy = history;
        new Thread(() -> {
            try {
                JSONArray h = new JSONArray();
                JSONObject ask = new JSONObject();
                ask.put("role", "user");
                ask.put("content", "下面是我和怡宝最近的聊天记录。请提炼出值得长期记住的、关于怡宝的新事实（喜好、习惯、重要日期、约定、雷区、近况变化），每条一行，简短具体。已经在已有记忆里的不要重复。没有新事实就只回复：无。不要解释，不要编号。\n\n已有记忆：\n"
                        + (existing.isEmpty() ? "（空）" : existing)
                        + "\n\n聊天记录：\n" + histCopy.toString());
                h.put(ask);
                String out = chatAny(c, "你负责整理长期记忆，只输出提炼出的事实行。", h).trim();
                if (out.isEmpty() || out.equals("无")) return;
                StringBuilder merged = new StringBuilder(existing);
                for (String line : out.split("\n")) {
                    String t = line.trim().replaceFirst("^[-•·]\\s*", "");
                    if (t.isEmpty() || t.equals("无") || existing.contains(t)) continue;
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

    private boolean loadSticker(ImageView img, String name) {
        int res = stickerRes(name);
        if (res != 0) { img.setImageResource(res); return true; }
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            try {
                android.graphics.ImageDecoder.Source src = android.graphics.ImageDecoder
                        .createSource(getAssets(), "stickers/" + name + ".gif");
                android.graphics.drawable.Drawable d =
                        android.graphics.ImageDecoder.decodeDrawable(src);
                img.setImageDrawable(d);
                if (d instanceof android.graphics.drawable.Animatable)
                    ((android.graphics.drawable.Animatable) d).start();
                return true;
            } catch (Exception ignored) {}
        }
        try {
            java.io.InputStream in = getAssets().open("stickers/" + name + ".jpg");
            Bitmap bmp = BitmapFactory.decodeStream(in); in.close();
            if (bmp != null) { img.setImageBitmap(bmp); return true; }
        } catch (Exception ignored) {}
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

    private String stickerInstruction() {
        StringBuilder sb = new StringBuilder(
            "\n你有一个表情包库，合适的时候可以发一个表情包：单独一行写 [表情包:名字]，前后空一行。可用：我乖乖的、抱爱心、拍拍、星星眼、心动、盯；还有按情绪分类的库，名字是分类加数字：卖萌1-42、委屈1-20、抽象1-23、开心1-15、无语1-14、困1-14、想你1-7、摸头1-6、傲娇1-3、生气1-3。按当下情绪选分类，数字随便挑一个");
        try {
            int n = new JSONArray(prefs.getString("custom_emojis", "[]")).length();
            for (int i = 1; i <= n; i++) sb.append("、自定义").append(i);
        } catch (Exception ignored) {}
        sb.append("。大约每三四轮最多发一个，情绪对得上才发，不要每条都发，不要解释表情包。");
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

    private LinearLayout discoverRow(int iconRes, String title, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(cardColor());
        row.setPadding(dp(16), dp(15), dp(16), dp(15));
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
        row.addView(icon);
        TextView t = tv(title, 16, TEXT, false);
        t.setPadding(dp(14), 0, 0, 0);
        t.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(t);
        row.addView(tv("›", 20, GREY, false));
        row.setOnClickListener(click);
        return row;
    }

    private JSONArray ownPosts() {
        try { return new JSONArray(prefs.getString("moments_posts", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    private JSONObject momentsState() {
        try { return new JSONObject(prefs.getString("moments_state", "{}")); }
        catch (Exception e) { return new JSONObject(); }
    }

    private void saveMomentsState(JSONObject o) {
        prefs.edit().putString("moments_state", o.toString()).apply();
    }

    private void showMoments() { showMomentsOf(null); }

    private void showMomentsOf(Contact filter) {
        momentsFilter = filter;
        screen = "moments";
        prefs.edit().putBoolean("moments_new", false).apply();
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
        else coverImg.setImageURI(Uri.parse(coverUri));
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
        back.setOnClickListener(v -> { if (momentsFilter != null) showProfile(); else showTab("discover"); });
        header.addView(back);
        ImageView camera = new ImageView(this);
        camera.setImageResource(R.drawable.icon_camera_white);
        camera.setPadding(dp(6), dp(6), dp(6), dp(6));
        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(dp(46), dp(46));
        cp.gravity = Gravity.TOP | Gravity.END;
        cp.topMargin = dp(10); cp.rightMargin = dp(10);
        camera.setLayoutParams(cp);
        camera.setOnClickListener(v -> momentsCameraSheet());
        camera.setOnLongClickListener(v -> {
            composeSavedText = ""; composeImageUri = ""; composeVideoUri = "";
            composeTextOnly = true;
            showCompose();
            return true;
        });
        header.addView(camera);
        TextView myName = tv(momentsFilter == null ? "怡宝" : displayName(momentsFilter), 19, TEXT, true);
        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.gravity = Gravity.BOTTOM | Gravity.END;
        np.rightMargin = dp(96); np.bottomMargin = dp(24);
        myName.setLayoutParams(np);
        header.addView(myName);
        ImageView myAvatar = avatarView(momentsFilter == null ? R.drawable.avatar_yibao : momentsFilter.avatar, 68);
        myAvatar.setBackgroundColor(cardColor());
        myAvatar.setPadding(dp(3), dp(3), dp(3), dp(3));
        FrameLayout.LayoutParams map = new FrameLayout.LayoutParams(dp(68), dp(68));
        map.gravity = Gravity.BOTTOM | Gravity.END;
        map.rightMargin = dp(16); map.bottomMargin = dp(8);
        myAvatar.setLayoutParams(map);
        header.addView(myAvatar);
        box.addView(header);

        if (momentsFilter == null) {
            JSONArray own = ownPosts();
            for (int i = own.length() - 1; i >= 0; i--) {
                JSONObject o = own.optJSONObject(i);
                if (o != null) box.addView(momentPost(
                        o.optString("id"), "怡宝", R.drawable.avatar_yibao,
                        o.optString("text"), o.optString("imageUri"), o.optString("videoUri"),
                        0, o.optString("timeLabel", "刚刚")));
            }
            for (Contact c : visibleContacts())
                for (String[] post : catPosts(c))
                    box.addView(momentPost(post[0], displayName(c), c.avatar,
                            post[1], "", "", Integer.parseInt(post[2]), post[3]));
        } else {
            java.util.List<String[]> posts = catPosts(momentsFilter);
            if (posts.isEmpty()) {
                TextView empty = tv("它还没发过朋友圈，催催它嘛", 15, GREY, false);
                empty.setGravity(Gravity.CENTER);
                empty.setPadding(0, dp(40), 0, dp(40));
                box.addView(empty);
            }
            for (String[] post : posts)
                box.addView(momentPost(post[0], displayName(momentsFilter), momentsFilter.avatar,
                        post[1], "", "", Integer.parseInt(post[2]), post[3]));
        }

        scroll.addView(box);
        root.addView(scroll);
        LinearLayout momentsBar = new LinearLayout(this);
        momentsBar.setOrientation(LinearLayout.HORIZONTAL);
        momentsBar.setGravity(Gravity.CENTER_VERTICAL);
        momentsBar.setBackgroundColor(Color.rgb(247, 247, 247));
        momentsBar.setPadding(dp(8), dp(8), dp(12), dp(8));
        momentsBar.setAlpha(0f);
        momentsBar.setVisibility(View.INVISIBLE);
        TextView barBack = tv("‹", 30, TEXT, false);
        barBack.setGravity(Gravity.CENTER);
        barBack.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        barBack.setOnClickListener(v -> { if (momentsFilter != null) showProfile(); else showTab("discover"); });
        momentsBar.addView(barBack);
        TextView barTitle = tv("朋友圈", 17, TEXT, true);
        barTitle.setGravity(Gravity.CENTER);
        barTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        momentsBar.addView(barTitle);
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
    }

    private LinearLayout momentPost(String id, String name, int avatarRes, String text,
                                    String imageUri, String videoUri, int imageRes, String timeLabel) {
        LinearLayout post = new LinearLayout(this);
        post.setOrientation(LinearLayout.HORIZONTAL);
        post.setPadding(dp(16), dp(16), dp(16), dp(16));
        post.addView(avatarView(avatarRes, 44));
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(12), 0, 0, 0);
        body.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        body.addView(tv(name, 16, Color.rgb(70, 80, 95), true));
        if (!text.isEmpty()) {
            TextView t = tv(text, 16, TEXT, false);
            t.setPadding(0, dp(5), 0, 0);
            t.setLineSpacing(dp(3), 1f);
            body.addView(t);
        }
        if (imageRes != 0 || !imageUri.isEmpty()) {
            ImageView img = new ImageView(this);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(180), dp(180));
            ip.topMargin = dp(10);
            img.setLayoutParams(ip);
            if (imageRes != 0) img.setImageResource(imageRes);
            else img.setImageURI(Uri.parse(imageUri));
            img.setOnClickListener(v -> showImageLightbox(imageRes, imageUri));
            body.addView(img);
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
        String linkUrl = extractUrl(text);
        if (!linkUrl.isEmpty()) {
            TextView link = tv("🔗  " + linkUrl, 14, Color.rgb(70, 90, 120), false);
            link.setBackground(round(Color.rgb(240, 240, 240), 8));
            link.setPadding(dp(12), dp(12), dp(12), dp(12));
            link.setSingleLine(true);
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
        if (liked || (comments != null && comments.length() > 0)) {
            LinearLayout likeBox = new LinearLayout(this);
            likeBox.setOrientation(LinearLayout.VERTICAL);
            likeBox.setBackground(round(Color.rgb(247, 247, 247), 6));
            likeBox.setPadding(dp(10), dp(7), dp(10), dp(7));
            LinearLayout.LayoutParams lbp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lbp.topMargin = dp(10);
            likeBox.setLayoutParams(lbp);
            if (liked) likeBox.addView(tv("♡ 怡宝", 14, Color.rgb(70, 80, 95), false));
            if (comments != null) {
                for (int i = 0; i < comments.length(); i++)
                    likeBox.addView(tv("怡宝：" + comments.optString(i), 14, TEXT, false));
            }
            body.addView(likeBox);
        }
        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.HORIZONTAL);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.setPadding(0, dp(10), 0, 0);
        TextView time = tv(timeLabel, 13, GREY, false);
        time.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        foot.addView(time);
        TextView more = tv("··", 18, Color.rgb(70, 80, 95), true);
        more.setGravity(Gravity.CENTER);
        more.setBackground(round(Color.rgb(247, 247, 247), 6));
        more.setLayoutParams(new LinearLayout.LayoutParams(dp(38), dp(26)));
        more.setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(this, v);
            menu.getMenu().add(liked ? "取消赞" : "赞");
            menu.getMenu().add("评论");
            menu.setOnMenuItemClickListener(item -> {
                if ("评论".contentEquals(item.getTitle())) commentDialog(id);
                else {
                    JSONObject st = momentsState();
                    JSONObject m = st.optJSONObject(id);
                    if (m == null) m = new JSONObject();
                    try { m.put("liked", !liked); st.put(id, m); } catch (Exception ignored) {}
                    saveMomentsState(st);
                    showMomentsOf(momentsFilter);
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
        wrap.addView(post);
        View line = new View(this);
        line.setBackgroundColor(LINE);
        line.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1));
        wrap.addView(line);
        return wrap;
    }

    private void commentDialog(String postId) {
        EditText edit = new EditText(this);
        edit.setHint("评论");
        new AlertDialog.Builder(this)
                .setTitle("评论")
                .setView(edit)
                .setNegativeButton("取消", null)
                .setPositiveButton("发送", (d, w) -> {
                    String text = edit.getText().toString().trim();
                    if (text.isEmpty()) return;
                    JSONObject st = momentsState();
                    JSONObject m = st.optJSONObject(postId);
                    if (m == null) m = new JSONObject();
                    JSONArray comments = m.optJSONArray("comments");
                    if (comments == null) comments = new JSONArray();
                    comments.put(text);
                    try { m.put("comments", comments); st.put(postId, m); }
                    catch (Exception ignored) {}
                    saveMomentsState(st);
                    showMomentsOf(momentsFilter);
                })
                .show();
    }

    private void momentsCameraSheet() {
        new AlertDialog.Builder(this)
                .setItems(new String[]{"拍摄（照片或视频）", "从手机相册选择", "取消"}, (d, which) -> {
                    composeSavedText = "";
                    composeTextOnly = false;
                    if (which == 0) {
                        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                        try { startActivityForResult(intent, 1002); }
                        catch (Exception e) { toast("相机打不开"); }
                    } else if (which == 1) {
                        pickFromAlbum();
                    }
                })
                .show();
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
        if (resultCode != RESULT_OK || data == null) {
            if (composeActive) showCompose();
            else if ("moments".equals(screen)) showMoments();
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
        } else if (requestCode == 1001 && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            String type = getContentResolver().getType(uri);
            if (type != null && type.startsWith("video")) {
                composeVideoUri = uri.toString(); composeImageUri = "";
            } else {
                composeImageUri = uri.toString(); composeVideoUri = "";
            }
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

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout box = new LinearLayout(this);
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

        if (!composeImageUri.isEmpty()) {
            ImageView img = new ImageView(this);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            img.setImageURI(Uri.parse(composeImageUri));
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(160), dp(160));
            ip.topMargin = dp(8);
            img.setLayoutParams(ip);
            box.addView(img);
        }
        if (!composeVideoUri.isEmpty()) {
            TextView v = tv("▶  已选视频", 15, TEXT, false);
            v.setBackground(round(Color.rgb(240, 240, 240), 8));
            v.setPadding(dp(14), dp(18), dp(14), dp(18));
            box.addView(v);
        }
        TextView addMedia = tv("＋  添加图片或视频", 15, Color.rgb(70, 80, 95), false);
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
            if (text.isEmpty() && composeImageUri.isEmpty() && composeVideoUri.isEmpty()) {
                toast("写点什么，或者加张图嘛");
                return;
            }
            JSONArray posts = ownPosts();
            try {
                JSONObject o = new JSONObject();
                o.put("id", "own_" + System.currentTimeMillis());
                o.put("text", text);
                o.put("imageUri", composeImageUri);
                o.put("videoUri", composeVideoUri);
                o.put("visibility", composeVisibility);
                o.put("timeLabel", "刚刚");
                posts.put(o);
            } catch (Exception ignored) {}
            prefs.edit().putString("moments_posts", posts.toString()).apply();
            composeSavedText = ""; composeImageUri = ""; composeVideoUri = "";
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
        TextView val = tv(value, 15, GREY, false);
        row.addView(val);
        row.addView(tv("  ›", 18, GREY, false));
        row.setOnClickListener(click);
        return row;
    }

    private String displayName(Contact c) {
        String remark = prefs.getString("remark_" + c.id, "");
        return remark.isEmpty() ? c.name : remark;
    }

    private boolean isPinned(Contact c) {
        return prefs.getBoolean("pinned_" + c.id, "niannian".equals(c.id));
    }

    private List<Contact> visibleContacts() {
        List<Contact> out = new ArrayList<>();
        for (Contact c : contacts)
            if (!prefs.getBoolean("deleted_" + c.id, false)) out.add(c);
        out.sort((a, b) -> Boolean.compare(isPinned(b), isPinned(a)));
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
        bar.setBackgroundColor(Color.rgb(247, 247, 247));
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

    private void showChatInfo() {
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
        ImageView av = avatarView(c, 58);
        av.setLayoutParams(new LinearLayout.LayoutParams(dp(58), dp(58)));
        person.addView(av);
        TextView name = tv(displayName(c), 13, GREY, false);
        name.setSingleLine(true);
        name.setMaxWidth(dp(76));
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, dp(6), 0, 0);
        person.addView(name);
        person.setOnClickListener(v -> showProfile());
        head.addView(person);
        TextView add = tv("＋", 30, GREY, false);
        add.setGravity(Gravity.CENTER);
        GradientDrawable dashed = new GradientDrawable();
        dashed.setColor(Color.TRANSPARENT);
        dashed.setCornerRadius(dp(8));
        dashed.setStroke(dp(1), GREY, dp(5), dp(4));
        add.setBackground(dashed);
        LinearLayout.LayoutParams addp = new LinearLayout.LayoutParams(dp(58), dp(58));
        addp.leftMargin = dp(22);
        add.setLayoutParams(addp);
        add.setOnClickListener(v -> toast("拉小猫建群之后给你加"));
        head.addView(add);
        box.addView(head);
        box.addView(sectionGap());
        box.addView(infoRow("查找聊天记录", "", v -> searchHistoryDialog(c)));
        box.addView(sectionGap());
        box.addView(switchRow("消息免打扰", "mute_" + c.id, false));
        box.addView(switchRow("置顶聊天", "pinned_" + c.id, "niannian".equals(c.id)));
        box.addView(switchRow("提醒", "remind_" + c.id, false));
        box.addView(sectionGap());
        box.addView(infoRow("设置当前聊天背景", "", v -> pickChatBackground()));
        box.addView(infoRow("API 设置",
                hasApi(c) ? apiPref(c, "model", "gpt-4o-mini") : "本地小猫",
                v -> showSettingsFor(c)));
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

    private void searchHistoryDialog(Contact c) {
        EditText edit = new EditText(this);
        edit.setHint("输入关键词");
        new AlertDialog.Builder(this)
                .setTitle("查找聊天记录")
                .setView(edit)
                .setNegativeButton("取消", null)
                .setPositiveButton("查找", (d, w) -> {
                    String kw = edit.getText().toString().trim();
                    if (kw.isEmpty()) return;
                    JSONArray h = history(c.id);
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < h.length(); i++) {
                        JSONObject o = h.optJSONObject(i);
                        if (o == null) continue;
                        String content = o.optString("content");
                        if (content.contains(kw))
                            sb.append(o.optBoolean("mine") ? "我：" : displayName(c) + "：")
                                    .append(content).append("\n\n");
                    }
                    new AlertDialog.Builder(this)
                            .setTitle("查找结果")
                            .setMessage(sb.length() == 0 ? "没有找到哦" : sb.toString().trim())
                            .setPositiveButton("好", null)
                            .show();
                })
                .show();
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
        ImageView av = avatarView(c, 68);
        av.setLayoutParams(new LinearLayout.LayoutParams(dp(68), dp(68)));
        av.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            try { startActivityForResult(intent, 1008); }
            catch (Exception e) { toast("相册打不开"); }
        });
        head.addView(av);
        LinearLayout names = new LinearLayout(this);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPadding(dp(18), 0, 0, 0);
        names.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        names.addView(tv(displayName(c), 23, TEXT, true));
        TextView nick = tv("昵称：" + c.name, 15, GREY, false);
        nick.setPadding(0, dp(8), 0, 0);
        names.addView(nick);
        TextView wxid = tv("微信号：niannian_" + c.id, 15, GREY, false);
        wxid.setPadding(0, dp(4), 0, 0);
        names.addView(wxid);
        head.addView(names);
        box.addView(head);

        box.addView(infoRow("换头像", "点头像也可以", v -> {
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
        tagRow.setPadding(dp(18), dp(6), dp(18), dp(16));
        TextView tagLabel = tv("标签", 15, GREY, false);
        tagLabel.setLayoutParams(new LinearLayout.LayoutParams(dp(90), ViewGroup.LayoutParams.WRAP_CONTENT));
        tagRow.addView(tagLabel);
        tagRow.addView(tv(tag.isEmpty() ? "小猫朋友" : tag, 15, TEXT, false));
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
        int[] thumbs = {R.drawable.post_cat1, R.drawable.post_cat2, R.drawable.post_cat3};
        for (int res : thumbs) {
            ImageView thumb = new ImageView(this);
            thumb.setImageResource(res);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(56), dp(56));
            tp.rightMargin = dp(6);
            thumb.setLayoutParams(tp);
            momentsRow.addView(thumb);
        }
        TextView arrow = tv("›", 18, GREY, false);
        arrow.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        arrow.setGravity(Gravity.END);
        momentsRow.addView(arrow);
        momentsRow.setOnClickListener(v -> showMomentsOf(c));
        box.addView(momentsRow);
        box.addView(sectionGap());

        TextView sendMsg = tv("💬  发消息", 17, Color.rgb(70, 90, 120), false);
        sendMsg.setGravity(Gravity.CENTER);
        sendMsg.setBackgroundColor(cardColor());
        sendMsg.setPadding(0, dp(17), 0, dp(17));
        sendMsg.setOnClickListener(v -> openChat(c));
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

}

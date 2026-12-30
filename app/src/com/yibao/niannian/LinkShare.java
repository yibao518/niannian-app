package com.yibao.niannian;

import android.content.SharedPreferences;

import org.json.JSONArray;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 小猫分享链接 + 看懂怡宝发来的链接（纯公开网页，不登录任何账号）。
 *
 * 分享：从 Bing 公开 RSS 搜索她喜欢的话题，拿到真实结果链接，
 * 逐个验证能打开才分享，分享过的记下来不重复；搜不到/验不过就返回 null，
 * 调用方走纯文字，绝不编造链接。
 *
 * 看懂：抓公开页面 og:title / title / og:description / meta description，
 * 跟随短链跳转（抖音/小红书/B站分享链接）。抓不到返回 null，
 * 调用方老实说看不到、请她截图，不假装看过视频。
 */
final class LinkShare {
    private LinkShare() {}

    static final class Share {
        final String topic, title, url, why;
        final boolean video;
        final String coverUrl, platform;
        Share(String topic, String title, String url, String why) {
            this(topic, title, url, why, isVideoUrl(url), "", platformOf(url));
        }
        Share(String topic, String title, String url, String why,
              boolean video, String coverUrl, String platform) {
            this.topic = topic; this.title = title; this.url = url; this.why = why;
            this.video = video;
            this.coverUrl = coverUrl == null ? "" : coverUrl;
            this.platform = platform == null ? "" : platform;
        }
        /** 主动消息正文：视频走视频气泡标记（封面+标题+平台，点击跳原链接），
         *  普通链接为什么想起她 + 标题 + 链接。 */
        String message() {
            if (video) return why + "\n[视频分享:" + title.replace("|", "｜")
                    + "|" + url + "|" + coverUrl + "|" + platform + "]";
            return why + "\n《" + title + "》\n" + url;
        }

        /** 按分享这人的性格重说「为什么想起她」，标题/链接不变。 */
        Share forCat(String id, String name, String persona, String ownExtra, Random rnd) {
            return new Share(topic, title, url,
                    CatPersona.linkWhy(id, name, persona, ownExtra, topic, why, rnd),
                    video, coverUrl, platform);
        }
    }

    static boolean isVideoUrl(String url) {
        if (url == null) return false;
        String u = url.toLowerCase(java.util.Locale.US);
        return u.contains("douyin.com") || u.contains("bilibili.com")
                || u.contains("b23.tv") || u.contains("kuaishou.com");
    }

    static String platformOf(String url) {
        if (url == null) return "";
        String u = url.toLowerCase(java.util.Locale.US);
        if (u.contains("douyin.com")) return "抖音";
        if (u.contains("bilibili.com") || u.contains("b23.tv")) return "哔哩哔哩";
        if (u.contains("kuaishou.com")) return "快手";
        if (u.contains("xiaohongshu.com")) return "小红书";
        return "";
    }

    // 每人爱好视频选题：{话题名, 搜索词, 理由芯}
    private static final String[][] VIDEO_TOPICS_XIAOXIAO = {
            {"搞笑视频", "搞笑视频 抖音 热门", "哈哈哈刷到个超搞笑的视频，第一个就想发给你|这个搞笑视频我笑到打滚"},
            {"搞笑日常", "搞笑日常 视频 哔哩哔哩", "哈哈哈这个搞笑日常也太好笑了|刷到个搞笑日常，笑死我了发你看看"}};
    private static final String[][] VIDEO_TOPICS_BOLI = {
            {"治愈日常", "治愈日常 vlog 视频 哔哩哔哩", "刷到个很治愈的日常视频，看完心里顺了|这个日常视频好舒服，分享给你"},
            {"手账收纳", "手账拼贴 收纳 视频 哔哩哔哩", "这个手账视频好解压，我看完想立刻整理桌面|收纳视频看得人心里清清爽爽"}};
    private static final String[][] VIDEO_TOPICS_TUANZI = {
            {"美食探店", "美食探店 视频 抖音", "刷到个美食视频，看饿了，想带你一起去吃|这家店看着好好吃，慢吞吞地馋了"},
            {"烘焙日常", "烘焙 蛋糕 视频 哔哩哔哩", "烘焙视频看得我手痒，下次烤给你吃|这个蛋糕做法看着不难，我想试试"}};
    private static final String[][] VIDEO_TOPICS_YUNYUN = {
            {"深夜音乐", "深夜音乐 电台 视频 哔哩哔哩", "夜里刷到的歌，陪还没睡的人，你听听|深夜歌单更新了，这首最对味"},
            {"星空夜景", "星空 夜景 延时 视频 哔哩哔哩", "星空延时也太美了，夜里看正好|刚刷到的夜景，陪你看星星"}};
    private static final String[][] VIDEO_TOPICS_BODIAN = {
            {"手工编织", "手工编织 教程 视频 哔哩哔哩", "编织视频好治愈，我又想开新坑了|这个手工看着软乎乎的，分享给你"},
            {"散步日常", "散步 日常 vlog 视频", "散步日常视频，慢节奏看着好舒服|这个日常好温柔，像奶茶一样"}};
    private static final String[][] VIDEO_TOPICS_NIANNIA = {
            {"心动日常", "情侣日常 治愈 视频 哔哩哔哩", "刷到个视频就想起你，忍不住发给你|这个视频看完更想你了，坦白"},
            {"音乐分享", "好听的歌 分享 视频 哔哩哔哩", "听到一首想分享给你的歌|这首歌的氛围像我今天想你的样子"}};
    private static final String[][] VIDEO_TOPICS_DEFAULT = {
            {"日常视频", "日常 vlog 视频 哔哩哔哩", "刷到个有意思的视频，分享给你|这个视频不错，你看看"}};

    private static String[][] videoTopicsFor(String trait) {
        switch (trait == null ? "" : trait) {
            case CatPersona.XIAOXIAO: return VIDEO_TOPICS_XIAOXIAO;
            case CatPersona.BOLI: return VIDEO_TOPICS_BOLI;
            case CatPersona.TUANZI: return VIDEO_TOPICS_TUANZI;
            case CatPersona.YUNYUN: return VIDEO_TOPICS_YUNYUN;
            case CatPersona.BODIAN: return VIDEO_TOPICS_BODIAN;
            case CatPersona.NIANNIA: return VIDEO_TOPICS_NIANNIA;
            default: return VIDEO_TOPICS_DEFAULT;
        }
    }

    /**
     * 按爱好搜公开真实视频链接（抖音/B站等平台页，不盗链直链），
     * 验证能打开、抓封面图（og:image）才分享；搜不到返回 null 不编。
     */
    static Share fetchVideoShare(SharedPreferences prefs, Random rnd, String trait) {
        String[][] topics = videoTopicsFor(trait);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < topics.length; i++) order.add(i);
        java.util.Collections.shuffle(order, rnd);
        java.util.Set<String> shared = sharedUrls(prefs);
        for (int t = 0; t < order.size(); t++) {
            String[] topic = topics[order.get(t)];
            List<String[]> items;
            try {
                String rss = httpGet("https://www.bing.com/search?format=rss&q="
                        + URLEncoder.encode(topic[1], "UTF-8"), 200_000);
                items = parseRss(rss);
            } catch (Exception e) { continue; }
            items.sort((a, b) -> Integer.compare(domainScore(b[1]), domainScore(a[1])));
            int tried = 0;
            for (String[] item : items) {
                String title = item[0].trim(), url = cleanUrl(item[1].trim());
                if (title.length() < 4 || !url.startsWith("https://")) continue;
                if (!isVideoUrl(url) || shared.contains(url) || badDomain(url)) continue;
                if (++tried > 5) break;
                if (!reachable(url)) continue;
                Meta meta = fetchMeta(url);
                String cover = meta == null ? "" : meta.coverUrl;
                String realTitle = meta != null && !meta.title.isEmpty()
                        ? meta.title : title;
                String[] whys = topic[2].split("\\|");
                Share sh = new Share(topic[0], shorten(realTitle, 60), url,
                        whys[rnd.nextInt(whys.length)], true, cover, platformOf(url));
                rememberShared(prefs, url);
                return sh;
            }
        }
        return null;
    }

    static final class Meta {
        final String title, desc, finalUrl, coverUrl;
        Meta(String title, String desc, String finalUrl) {
            this(title, desc, finalUrl, "");
        }
        Meta(String title, String desc, String finalUrl, String coverUrl) {
            this.title = title; this.desc = desc; this.finalUrl = finalUrl;
            this.coverUrl = coverUrl == null ? "" : coverUrl;
        }
    }

    // 她喜欢的话题：{话题名, 搜索词, 想起她的理由芯（|分隔，口吻由分享猫的性格池补）}
    private static final String[][] TOPICS = {
            {"AI新玩法", "AI 新玩法 最新",
                    "刚刷到个AI新玩法|这个AI玩法有点意思，说不定作业能用上"},
            {"罗小黑战记", "罗小黑战记 最新",
                    "看到罗小黑了，小黑圆圆的耳朵谁看了不迷糊|刷到罗小黑的了"},
            {"一人之下", "一人之下 最新",
                    "刷到一人之下了，宝儿姐一出场我就安心|这个一人之下的有点东西，不许剧透哦"},
            {"无畏契约", "无畏契约 最新",
                    "看到无畏契约的了，想起你打游戏的样子|这个无畏契约的有点东西"},
            {"F1赛车", "F1 赛车 最新",
                    "刷到F1了，红色马戏团又有新节目|F1有新消息了"},
            {"可爱小猫", "可爱小猫 视频",
                    "刷到一只超可爱的小猫|这只小猫也太萌了"},
            {"搞笑视频", "搞笑视频 抖音 热门",
                    "哈哈哈刷到个超搞笑的视频，第一个就想发给你|这个搞笑视频我笑到打滚，你快看"},
            {"搞笑日常", "搞笑日常 视频 热门",
                    "哈哈哈这个搞笑日常也太好笑了|刷到个搞笑日常，笑死我了发你看看"},
    };

    private static final String UA =
            "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/120.0 Mobile Safari/537.36";

    /** 搜一个她喜欢的话题、验证链接能打开后返回分享；失败返回 null。 */
    static Share fetchShare(SharedPreferences prefs, Random rnd) {
        return fetchShare(prefs, rnd, false);
    }

    /** funnyFirst（笑笑）：先试搞笑视频/搞笑日常话题，抓不到返回 null 不编链接。 */
    static Share fetchShare(SharedPreferences prefs, Random rnd, boolean funnyFirst) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < TOPICS.length; i++) order.add(i);
        java.util.Collections.shuffle(order, rnd);
        if (funnyFirst) {
            // 搞笑话题排前面，其余保持随机
            order.sort((a, b) -> Integer.compare(
                    TOPICS[a][0].startsWith("搞笑") ? 0 : 1,
                    TOPICS[b][0].startsWith("搞笑") ? 0 : 1));
        }
        java.util.Set<String> shared = sharedUrls(prefs);
        for (int t = 0; t < Math.min(3, order.size()); t++) {
            String[] topic = TOPICS[order.get(t)];
            List<String[]> items;
            try {
                String rss = httpGet("https://www.bing.com/search?format=rss&q="
                        + URLEncoder.encode(topic[1], "UTF-8"), 200_000);
                items = parseRss(rss);
            } catch (Exception e) { continue; }
            // 优先她常看的平台，其余保持搜索顺序
            items.sort((a, b) -> Integer.compare(domainScore(b[1]), domainScore(a[1])));
            int tried = 0;
            for (String[] item : items) {
                String title = item[0].trim(), url = cleanUrl(item[1].trim());
                if (title.length() < 4 || !url.startsWith("https://")) continue;
                if (shared.contains(url) || badDomain(url)) continue;
                if (++tried > 5) break;
                if (!reachable(url)) continue;
                String[] whys = topic[2].split("\\|");
                Share s = new Share(topic[0], shorten(title, 60), url,
                        whys[rnd.nextInt(whys.length)]);
                rememberShared(prefs, url);
                return s;
            }
        }
        return null;
    }

    private static int domainScore(String url) {
        String u = url.toLowerCase(java.util.Locale.US);
        if (u.contains("bilibili.com") || u.contains("xiaohongshu.com")
                || u.contains("douyin.com")) return 3;
        if (u.contains("zhihu.com") || u.contains("baike.baidu.com")
                || u.contains("weibo.com")) return 2;
        if (u.contains("youtube.com") || u.contains("wikipedia.org")) return 0;
        return 1;
    }

    private static boolean badDomain(String url) {
        String u = url.toLowerCase(java.util.Locale.US);
        return u.contains("bing.com") || u.contains("microsoft.com")
                || u.contains("login") || u.contains("passport")
                || u.contains("accounts.") || u.contains("/signin");
    }

    /** 验证链接真实可打开：GET 前段，跟随跳转，2xx/3xx 才算。 */
    static boolean reachable(String url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(10000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", UA);
            conn.setRequestProperty("Range", "bytes=0-2047");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 400) return false;
            String ct = conn.getContentType();
            return ct == null || ct.contains("text/html") || ct.contains("text/plain")
                    || ct.contains("application/xhtml");
        } catch (Exception e) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** 抓公开页面标题/简介；抓不到或撞登录墙返回 null。 */
    static Meta fetchMeta(String url) {
        String current = cleanUrl(url);
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(current).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(12000);
                conn.setInstanceFollowRedirects(false);
                conn.setRequestProperty("User-Agent", UA);
                conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9");
                int code = conn.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = conn.getHeaderField("Location");
                    conn.disconnect();
                    if (loc == null || loc.isEmpty()) return null;
                    current = new URL(new URL(current), loc).toString();
                    continue;
                }
                if (code < 200 || code >= 300) return null;
                String ct = conn.getContentType();
                if (ct != null && !ct.contains("text/html")
                        && !ct.contains("application/xhtml")) return null;
                byte[] body = readUpTo(conn.getInputStream(), 300_000);
                String html = decode(body, ct);
                Meta m = parseMeta(html, current);
                return isLoginWall(m) ? null : m;
            } catch (Exception e) {
                return null;
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return null;
    }

    private static boolean isLoginWall(Meta m) {
        if (m == null || m.title.isEmpty()) return true;
        String t = m.title.toLowerCase(java.util.Locale.US);
        boolean loginTitle = t.contains("登录") || t.contains("登入")
                || t.contains("sign in") || t.contains("log in")
                || t.contains("验证码") || t.contains("安全验证");
        return loginTitle && m.desc.isEmpty();
    }

    /** 解析 og:title/title 与 og:description/description（两种属性顺序都认）。 */
    static Meta parseMeta(String html, String finalUrl) {
        if (html == null) return null;
        String title = metaContent(html, "og:title");
        if (title.isEmpty()) {
            Matcher m = Pattern.compile("(?is)<title[^>]*>(.*?)</title>").matcher(html);
            if (m.find()) title = m.group(1);
        }
        String desc = metaContent(html, "og:description");
        if (desc.isEmpty()) desc = metaContent(html, "description");
        title = cleanText(title);
        desc = cleanText(desc);
        String cover = metaContent(html, "og:image");
        if (cover.isEmpty()) cover = metaContent(html, "twitter:image");
        cover = cleanText(cover);
        if (!cover.startsWith("http")) cover = "";
        if (title.isEmpty() && desc.isEmpty()) return null;
        return new Meta(shorten(title, 80), shorten(desc, 160), finalUrl, cover);
    }

    private static String metaContent(String html, String key) {
        String k = Pattern.quote(key);
        Matcher m = Pattern.compile("(?is)<meta[^>]*?(?:property|name)\\s*=\\s*[\"']"
                + k + "[\"'][^>]*?content\\s*=\\s*[\"']([^\"']*)[\"']").matcher(html);
        if (m.find()) return m.group(1);
        m = Pattern.compile("(?is)<meta[^>]*?content\\s*=\\s*[\"']([^\"']*)[\"'][^>]*?"
                + "(?:property|name)\\s*=\\s*[\"']" + k + "[\"']").matcher(html);
        return m.find() ? m.group(1) : "";
    }

    /** 解析 Bing RSS：返回 {title, link} 列表（跳过 channel 自身）。 */
    static List<String[]> parseRss(String rss) {
        List<String[]> out = new ArrayList<>();
        if (rss == null) return out;
        Matcher items = Pattern.compile("(?is)<item>(.*?)</item>").matcher(rss);
        while (items.find()) {
            String item = items.group(1);
            Matcher t = Pattern.compile("(?is)<title>(.*?)</title>").matcher(item);
            Matcher l = Pattern.compile("(?is)<link>(.*?)</link>").matcher(item);
            if (t.find() && l.find())
                out.add(new String[]{cleanText(t.group(1)), cleanText(l.group(1))});
        }
        return out;
    }

    /** 从一段文字里提取全部 http(s) 链接，去掉尾随标点。 */
    static List<String> extractUrls(String text) {
        List<String> out = new ArrayList<>();
        if (text == null) return out;
        Matcher m = Pattern.compile("https?://[^\\s<>\"'，。！？、；：）】」]+").matcher(text);
        while (m.find()) {
            String u = cleanUrl(m.group());
            if (!u.isEmpty() && !out.contains(u)) out.add(u);
        }
        return out;
    }

    static String cleanUrl(String url) {
        if (url == null) return "";
        String u = url.trim();
        while (!u.isEmpty() && ".,;:!?，。；：！？、)）]】」'\"".indexOf(u.charAt(u.length() - 1)) >= 0)
            u = u.substring(0, u.length() - 1);
        return u;
    }

    static String cleanText(String s) {
        if (s == null) return "";
        String out = s.replaceAll("(?is)<[^>]+>", " ");
        out = out.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'")
                .replace("&nbsp;", " ");
        Matcher num = Pattern.compile("&#(\\d+);").matcher(out);
        StringBuffer sb = new StringBuffer();
        while (num.find()) {
            try { num.appendReplacement(sb,
                    Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(num.group(1))))); }
            catch (Exception e) { num.appendReplacement(sb, ""); }
        }
        num.appendTail(sb);
        return sb.toString().replaceAll("\\s+", " ").trim();
    }

    private static String shorten(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    private static java.util.Set<String> sharedUrls(SharedPreferences prefs) {
        java.util.Set<String> set = new java.util.HashSet<>();
        try {
            JSONArray a = new JSONArray(prefs.getString("shared_link_urls", "[]"));
            for (int i = 0; i < a.length(); i++) set.add(a.optString(i));
        } catch (Exception ignored) {}
        return set;
    }

    private static void rememberShared(SharedPreferences prefs, String url) {
        try {
            JSONArray a = new JSONArray(prefs.getString("shared_link_urls", "[]"));
            a.put(url);
            while (a.length() > 100) a.remove(0);
            prefs.edit().putString("shared_link_urls", a.toString()).apply();
        } catch (Exception ignored) {}
    }

    private static String httpGet(String url, int maxBytes) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(12000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", UA);
        try {
            return new String(readUpTo(conn.getInputStream(), maxBytes),
                    StandardCharsets.UTF_8);
        } finally { conn.disconnect(); }
    }

    private static byte[] readUpTo(InputStream is, int max) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while (bos.size() < max && (n = is.read(buf, 0,
                Math.min(buf.length, max - bos.size()))) != -1)
            bos.write(buf, 0, n);
        is.close();
        return bos.toByteArray();
    }

    private static String decode(byte[] body, String contentType) {
        String charset = null;
        if (contentType != null) {
            Matcher m = Pattern.compile("(?i)charset=([\\w-]+)").matcher(contentType);
            if (m.find()) charset = m.group(1);
        }
        if (charset == null) {
            String head = new String(body, 0, Math.min(body.length, 4096),
                    StandardCharsets.ISO_8859_1);
            Matcher m = Pattern.compile("(?i)charset\\s*=\\s*[\"']?([\\w-]+)").matcher(head);
            if (m.find()) charset = m.group(1);
        }
        try {
            return new String(body, charset == null ? StandardCharsets.UTF_8
                    : Charset.forName(charset));
        } catch (Exception e) {
            return new String(body, StandardCharsets.UTF_8);
        }
    }

    /**
     * 给模型/本地回复的链接说明：抓到标题简介就带上并要求据此聊、不许假装看过视频；
     * 抓不到明确标记，让小猫老实说看不到请她截图。无链接返回空串。
     */
    static String linkNote(String userText) {
        List<String> urls = extractUrls(userText);
        if (urls.isEmpty()) return "";
        Meta m = fetchMeta(urls.get(0));
        if (m == null)
            return "FAIL";
        StringBuilder sb = new StringBuilder("OK");
        if (!m.title.isEmpty()) sb.append("\n标题：").append(m.title);
        if (!m.desc.isEmpty()) sb.append("\n简介：").append(m.desc);
        return sb.toString();
    }

    /** 把 linkNote 转成给模型的人设补充。 */
    static String personaNote(String linkNote) {
        if (linkNote == null || linkNote.isEmpty()) return "";
        if ("FAIL".equals(linkNote))
            return "\n怡宝发来一个链接，但你打不开这个页面，看不到里面的内容。"
                    + "老实告诉她你这边看不到，请她截图或讲讲里面是什么，"
                    + "绝对不要假装看过、不要编造视频或帖子内容。";
        return "\n怡宝发来一个链接，你打开看到了公开的标题和简介："
                + linkNote.substring(2)
                + "\n根据这个标题和简介跟她聊，聊你感兴趣的点、问她为什么分享。"
                + "你只看到标题简介，没看过完整视频/正文，不要假装看完，"
                + "细节不确定就问她。";
    }
}

package com.yibao.niannian;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * 给外部程序读两个地方的文件：
 * - 默认路径：cache/update.apk（App 内检查更新安装包）
 * - /sync/<文件名>：files/sync_media/ 下同步下载的照片/视频
 *   （私有目录外部播放器读不到，借这里授权，只允许单个文件名，防路径穿越）
 */
public class UpdateProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    private File resolve(Uri uri) {
        String path = uri.getPath();
        if (path != null && path.startsWith("/sync/")) {
            String name = Uri.decode(path.substring("/sync/".length()));
            if (name.isEmpty() || name.contains("/") || name.contains("\\")
                    || name.contains("..")) return null;
            return new File(new File(getContext().getFilesDir(), "sync_media"), name);
        }
        return new File(getContext().getCacheDir(), "update.apk");
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = resolve(uri);
        if (f == null || !f.exists()) throw new FileNotFoundException(String.valueOf(uri));
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override public String getType(Uri uri) {
        String path = uri.getPath();
        if (path != null && path.startsWith("/sync/")) {
            String low = path.toLowerCase(java.util.Locale.US);
            if (low.endsWith(".mp4")) return "video/mp4";
            if (low.endsWith(".mov")) return "video/quicktime";
            if (low.endsWith(".webm")) return "video/webm";
            if (low.endsWith(".jpg") || low.endsWith(".jpeg")) return "image/jpeg";
            if (low.endsWith(".png")) return "image/png";
            if (low.endsWith(".gif")) return "image/gif";
            if (low.endsWith(".webp")) return "image/webp";
            return "application/octet-stream";
        }
        return "application/vnd.android.package-archive";
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}

package org.reddybrowser.mobile;

import java.util.Locale;

/** Never use a server-supplied filename as a filesystem path. */
public final class DownloadPolicy {
    private DownloadPolicy() {}

    public static String extension(String url, String mime) {
        if (!Navigation.allowed(url) || mime == null) return null;
        switch (mime.trim().toLowerCase(Locale.ROOT)) {
            case "application/pdf": return ".pdf";
            case "text/plain": return ".txt";
            case "image/png": return ".png";
            case "image/jpeg": return ".jpg";
            case "image/webp": return ".webp";
            default: return null;
        }
    }
}

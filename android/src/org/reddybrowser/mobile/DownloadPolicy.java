package org.reddybrowser.mobile;

import java.util.Locale;

/** Never use a server-supplied filename as a filesystem path. */
public final class DownloadPolicy {
    private DownloadPolicy() {}

    public static String extension(String url, String mime) {
        return Navigation.allowed(url) ? safeExtension(mime) : null;
    }

    public static boolean canOpen(String filename, String mime) {
        String ext = safeExtension(mime);
        return filename != null && ext != null && filename.endsWith(ext);
    }

    private static String safeExtension(String mime) {
        if (mime == null) return null;
        switch (mime.trim().toLowerCase(Locale.ROOT)) {
            case "video/mp4": return ".mp4";
            case "video/webm": return ".webm";
            case "video/quicktime": return ".mov";
            case "video/x-m4v": return ".m4v";
            case "audio/mpeg": return ".mp3";
            case "audio/mp4":
            case "audio/x-m4a": return ".m4a";
            case "audio/aac": return ".aac";
            case "audio/ogg": return ".ogg";
            case "audio/wav":
            case "audio/x-wav": return ".wav";
            case "application/pdf": return ".pdf";
            case "text/plain": return ".txt";
            case "image/png": return ".png";
            case "image/jpeg": return ".jpg";
            case "image/webp": return ".webp";
            default: return null;
        }
    }
}

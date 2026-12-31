package org.reddybrowser.mobile;

import java.util.Locale;

/** Never use a server-supplied filename as a filesystem path. */
public final class DownloadPolicy {
    private DownloadPolicy() {}
    public static boolean dangerous(String url){
        if(!Navigation.allowed(url))return true;
        String path=java.net.URI.create(url).getPath().toLowerCase(Locale.ROOT);
        return path.indexOf('\u202e')>=0 || path.matches(".*[.](apk|apks|xapk|exe|scr|msi|dmg|pkg|cmd|bat|ps1|vbs|sh|jar|lnk|com|app|js)[. ]*(;.*)?");
    }
    public static String fromPath(String url){
        if(dangerous(url))return null;
        String path=java.net.URI.create(url).getPath().toLowerCase(Locale.ROOT);
        if(path.endsWith(".jpeg"))return "image/jpeg";
        String media=mediaMime(url);
        return media==null?retryMime(path):media;
    }
    public static String reason(int code){
        if(code>=400 && code<600)return "HTTP "+code;
        switch(code){
            case 1001:return "File write error";
            case 1002:return "Unexpected server response";
            case 1004:return "Transfer interrupted";
            case 1005:return "Too many redirects";
            case 1006:return "Not enough space";
            case 1007:return "Storage unavailable";
            case 1008:return "Server cannot resume";
            case 1009:return "File exists";
            default:return "Android error "+code;
        }
    }


    /** Accept only direct HTTPS media paths from an explicit user action. */
    public static String mediaMime(String url) {
        if(!Navigation.allowed(url))return null;
        String path=java.net.URI.create(url).getRawPath().toLowerCase(Locale.ROOT);
        int dot=path.lastIndexOf('.');
        if(dot<0)return null;
        switch(path.substring(dot)){
            case ".mp4": return "video/mp4";
            case ".m4v": return "video/x-m4v";
            case ".mov": return "video/quicktime";
            case ".webm": return "video/webm";
            case ".ogg": case ".oga": return "audio/ogg";
            case ".wav": return "audio/wav";
            case ".m4a": return "audio/mp4";
            case ".mp3": return "audio/mpeg";
            case ".aac": return "audio/aac";
            default: return null;
        }
    }

    public static String extension(String url, String mime) {
        return Navigation.allowed(url) ? safeExtension(mime) : null;
    }

    /** Use a short display stem only. The extension always comes from the allowlist. */
    public static String filename(String url,String mime,long stamp) {
        String ext=extension(url,mime);
        if(ext==null)return null;
        String stem="Reddy";
        if(mime.trim().toLowerCase(Locale.ROOT).matches("(audio|video)/.*")){
            String path=java.net.URI.create(url).getPath();
            String last=path.substring(path.lastIndexOf('/')+1);
            int dot=last.lastIndexOf('.');
            if(dot>0)last=last.substring(0,dot);
            String safe=last.replaceAll("[^a-zA-Z0-9_-]+","-").replaceAll("^[-_]+|[-_]+$","");
            if(!safe.isEmpty())stem=safe.substring(0,Math.min(safe.length(),60));
        }
        return stem+"-"+stamp+ext;
    }

    public static String retryMime(String filename) {
        for(String type:new String[]{"application/pdf","image/jpeg","image/png","image/gif","image/webp","text/plain",
                "video/mp4","video/webm","video/quicktime","video/x-m4v","audio/mpeg",
                "audio/mp4","audio/aac","audio/ogg","audio/wav"})
            if(canOpen(filename,type))return type;
        return null;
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
            case "image/gif": return ".gif";
            case "image/png": return ".png";
            case "image/jpeg": return ".jpg";
            case "image/webp": return ".webp";
            default: return null;
        }
    }
}

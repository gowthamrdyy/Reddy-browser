package org.reddybrowser.mobile;

import java.io.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.UUID;

/** Each private process owns a fresh WebView suffix until that process exits. */
public final class PrivateStore implements Closeable {
    private static final String PREFIX = "reddy_tmp_";
    public final String suffix = PREFIX + UUID.randomUUID().toString().replace("-","");
    private final FileChannel channel;
    private final FileLock lease;

    public PrivateStore(File files) throws IOException {
        Path marker = files.toPath().resolve(suffix);
        channel = FileChannel.open(marker, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        try {
            lease = channel.lock();
            // A concurrent sweep could have removed the marker before we got the lock.
            if (!Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS))
                throw new IOException("Session unavailable");
        } catch (IOException failure) {
            channel.close();
            throw failure;
        }
    }

    // Production holds the lease until process death, including WebView shutdown.
    @Override public void close() throws IOException {
        try { lease.release(); } finally { channel.close(); }
    }

    /** Only remove Chromium directories belonging to expired, marked sessions. */
    public static boolean sweep(File files, File data, File cache) {
        File[] markers = files.listFiles((dir,name) -> name.matches(PREFIX+"[0-9a-f]{32}"));
        if (markers==null) return false;
        boolean complete = true;
        for (File marker : markers) {
            Path path = marker.toPath();
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) continue;
            try (FileChannel handle = FileChannel.open(path,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS);
                 FileLock lock = handle.tryLock()) {
                if (lock==null) { complete=false; continue; }
                removeTree(data.toPath().resolve("app_webview_"+marker.getName()));
                removeTree(cache.toPath().resolve("webview_"+marker.getName()));
                Files.deleteIfExists(path);
            } catch (IOException | OverlappingFileLockException | SecurityException unavailable) {
                complete=false;
            }
        }
        return complete;
    }

    private static void removeTree(Path root) throws IOException {
        if (Files.notExists(root,LinkOption.NOFOLLOW_LINKS)) return;
        // walkFileTree never follows links without FOLLOW_LINKS.
        Files.walkFileTree(root,new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult postVisitDirectory(Path dir, IOException failure) throws IOException {
                if (failure!=null) throw failure;
                Files.delete(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}

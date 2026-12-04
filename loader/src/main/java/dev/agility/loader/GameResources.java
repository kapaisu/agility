package dev.agility.loader;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipFile;

final class GameResources {
    private static final Map<Path, ZipFile> ARCHIVES = new ConcurrentHashMap<>();

    private GameResources() {}

    static byte[] read(ClassLoader loader, String name) throws IOException {
        URL url = loader.getResource(name);
        if (url == null) { return null; }
        if (url.getProtocol().equals("jar")) {
            String location = url.getFile();
            int separator = location.indexOf("!/");
            if (separator > 0 && location.startsWith("file:")) {
                Path path = Path.of(URI.create(location.substring(0, separator)));
                ZipFile archive = ARCHIVES.get(path);
                if (archive == null) {
                    ZipFile opened = new ZipFile(path.toFile());
                    archive = ARCHIVES.putIfAbsent(path, opened);
                    if (archive == null) { archive = opened; } else { opened.close(); }
                }
                var entry = archive.getEntry(location.substring(separator + 2));
                if (entry != null) {
                    try (InputStream input = archive.getInputStream(entry)) { return input.readAllBytes(); }
                }
            }
        }
        try (InputStream input = url.openStream()) { return input.readAllBytes(); }
    }
}

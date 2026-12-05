package dev.agility.bridge;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

final class LinuxPicker {
    private static final String TITLE = "Pick a picture";
    private static final String GLOBS = "*.png *.jpg *.jpeg *.gif *.bmp *.tga";
    private LinuxPicker() {}

    static boolean active() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");
    }

    static CompletableFuture<Optional<Path>> image() {
        CompletableFuture<Optional<Path>> result = new CompletableFuture<>();
        Thread thread = new Thread(() -> {
            try { result.complete(run()); }
            catch (Throwable error) { result.completeExceptionally(error); }
        }, "Agility file picker");
        thread.setDaemon(true);
        thread.start();
        return result;
    }

    private static Optional<Path> run() throws IOException, InterruptedException {
        for (List<String> command : commands()) {
            if (!onPath(command.get(0))) { continue; }
            Process process = new ProcessBuilder(command)
                    .redirectInput(ProcessBuilder.Redirect.from(new File("/dev/null")))
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            String chosen = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            int code = process.waitFor();
            if (code == 0 && !chosen.isEmpty()) { return Optional.of(Path.of(chosen)); }
            if (code <= 1) { return Optional.empty(); }
        }
        throw new IOException("No file picker found. Install zenity or kdialog.");
    }

    private static List<List<String>> commands() {
        String home = System.getProperty("user.home", "/");
        List<String> kdialog = List.of("kdialog", "--title", TITLE, "--getopenfilename", home, "Images (" + GLOBS + ")");
        List<String> zenity = List.of("zenity", "--file-selection", "--title=" + TITLE, "--file-filter=Images | " + GLOBS);
        List<String> qarma = List.of("qarma", "--file-selection", "--title=" + TITLE, "--file-filter=Images | " + GLOBS);
        List<String> yad = List.of("yad", "--file", "--title=" + TITLE, "--file-filter=Images | " + GLOBS);
        String desktop = System.getenv().getOrDefault("XDG_CURRENT_DESKTOP", "").toUpperCase(Locale.ROOT);
        return desktop.contains("KDE") || desktop.contains("LXQT")
                ? List.of(kdialog, qarma, zenity, yad)
                : List.of(zenity, qarma, kdialog, yad);
    }

    private static boolean onPath(String program) {
        for (String directory : System.getenv().getOrDefault("PATH", "").split(File.pathSeparator)) {
            if (!directory.isEmpty() && Files.isExecutable(Path.of(directory, program))) { return true; }
        }
        return false;
    }
}

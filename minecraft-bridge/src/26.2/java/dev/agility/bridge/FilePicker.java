package dev.agility.bridge;

import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

final class FilePicker {
    private static final String[] PATTERNS = {"*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp", "*.tga"};
    private FilePicker() {}

    static CompletableFuture<Optional<Path>> image() {
        if (LinuxPicker.active()) { return LinuxPicker.image(); }
        CompletableFuture<Optional<Path>> result = new CompletableFuture<>();
        Thread thread = new Thread(() -> {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(PATTERNS.length);
                for (String pattern : PATTERNS) { filters.put(stack.UTF8(pattern)); }
                filters.flip();
                String file = TinyFileDialogs.tinyfd_openFileDialog("Pick a picture", null, filters, "Images", false);
                result.complete(Optional.ofNullable(file).map(Path::of));
            } catch (Throwable error) { result.completeExceptionally(error); }
        }, "Agility file picker");
        thread.setDaemon(true);
        thread.start();
        return result;
    }
}

package dev.agility.bridge;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

final class FilePicker {
    private static SDL_DialogFileCallback callback;
    private static SDL_DialogFileFilter.Buffer filters;
    private static ByteBuffer name;
    private static ByteBuffer pattern;
    private static CompletableFuture<Optional<Path>> pending;
    private FilePicker() {}

    static synchronized CompletableFuture<Optional<Path>> image() {
        if (pending != null) {
            if (!pending.isDone()) { return pending; }
            free();
        }
        CompletableFuture<Optional<Path>> result = new CompletableFuture<>();
        pending = result;
        name = MemoryUtil.memUTF8("Images");
        pattern = MemoryUtil.memUTF8("png;jpg;jpeg;gif;bmp;tga");
        filters = SDL_DialogFileFilter.calloc(1);
        filters.get(0).name(name).pattern(pattern);
        callback = SDL_DialogFileCallback.create((userdata, list, filter) -> {
            if (list == 0) {
                String reason = SDLError.SDL_GetError();
                Minecraft.getInstance().execute(FilePicker::free);
                if (LinuxPicker.active()) {
                    LinuxPicker.image().whenComplete((file, error) -> {
                        if (error == null) { result.complete(file); } else { result.completeExceptionally(error); }
                    });
                } else {
                    result.completeExceptionally(new IOException("The file picker could not open: " + reason));
                }
                return;
            }
            long first = MemoryUtil.memGetAddress(list);
            result.complete(first == 0 ? Optional.empty() : Optional.of(Path.of(MemoryUtil.memUTF8(first))));
            Minecraft.getInstance().execute(FilePicker::free);
        });
        SDLDialog.SDL_ShowOpenFileDialog(callback, 0, 0, filters, (CharSequence) null, false);
        return result;
    }

    private static synchronized void free() {
        if (callback == null) { return; }
        callback.free();
        filters.free();
        MemoryUtil.memFree(name);
        MemoryUtil.memFree(pattern);
        callback = null;
        pending = null;
    }
}

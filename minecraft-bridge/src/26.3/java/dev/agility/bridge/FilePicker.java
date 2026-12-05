package dev.agility.bridge;

import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

final class FilePicker {
    private static SDL_DialogFileCallback callback;
    private static SDL_DialogFileFilter.Buffer filters;
    private static ByteBuffer name;
    private static ByteBuffer pattern;
    private FilePicker() {}

    static synchronized CompletableFuture<Optional<Path>> image() {
        CompletableFuture<Optional<Path>> result = new CompletableFuture<>();
        if (callback != null) {
            result.complete(Optional.empty());
            return result;
        }
        name = MemoryUtil.memUTF8("Images");
        pattern = MemoryUtil.memUTF8("png;jpg;jpeg;gif;bmp;tga");
        filters = SDL_DialogFileFilter.calloc(1);
        filters.get(0).name(name).pattern(pattern);
        callback = SDL_DialogFileCallback.create((userdata, list, filter) -> {
            String file = null;
            if (list != 0) {
                long first = MemoryUtil.memGetAddress(list);
                if (first != 0) { file = MemoryUtil.memUTF8(first); }
            }
            result.complete(Optional.ofNullable(file).map(Path::of));
            Minecraft.getInstance().execute(FilePicker::free);
        });
        SDLDialog.SDL_ShowOpenFileDialog(callback, 0, 0, filters, (CharSequence) null, false);
        return result;
    }

    private static synchronized void free() {
        callback.free();
        filters.free();
        MemoryUtil.memFree(name);
        MemoryUtil.memFree(pattern);
        callback = null;
    }
}

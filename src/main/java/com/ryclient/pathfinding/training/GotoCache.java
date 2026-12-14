package com.ryclient.pathfinding.training;

import com.ryclient.core.Log;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;

/** /h goto clearCache: deletes goto logs, training logs, learned goto memory and old RyClient logs (not the one in use). */
public final class GotoCache {
    private GotoCache() {
    }

    /** Returns how many files were deleted. */
    public static int clear() {
        Path root = Minecraft.getInstance().gameDirectory.toPath().resolve("ryclient");
        GotoMemory.forget();
        int n = 0;
        n += wipe(root.resolve("goto_logs"), null);
        n += wipe(root.resolve("goto_training"), null);
        n += wipe(Log.folder(), Log.file());
        try {
            if (Files.deleteIfExists(root.resolve("goto_memory.json"))) {
                n++;
            }
        } catch (Exception ignored) {
        }
        return n;
    }

    private static int wipe(Path dir, Path keep) {
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        int n = 0;
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : (Iterable<Path>) files::iterator) {
                if (Files.isRegularFile(f) && (keep == null || !f.toAbsolutePath().equals(keep.toAbsolutePath()))) {
                    try {
                        Files.delete(f);
                        n++;
                    } catch (Exception ignored) {
                        // in use: leave it
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return n;
    }
}

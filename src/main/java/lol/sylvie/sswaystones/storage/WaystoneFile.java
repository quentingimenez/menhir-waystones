/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.storage;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;

/**
 * Writes the waystones earlier and more carefully than the game: after a crash, a waystone missing from the file would
 * belong to the first player who touches it.
 */
public final class WaystoneFile {
    // In ticks. The blocks are saved after about ten seconds
    private static final int DELAY = 100;

    private WaystoneFile() {
    }

    public static void initialize() {
        ServerTickEvents.END_SERVER_TICK.register(WaystoneFile::saveChanges);
    }

    private static void saveChanges(MinecraftServer server) {
        if (server.getTickCount() % DELAY == 0 && WaystoneStorage.getServerState(server).isDirty())
            server.getDataStorage().scheduleSave();
    }

    /** The old file stays whole until the new one is. */
    public static void write(CompoundTag waystones, Path file) throws IOException {
        Path next = file.resolveSibling(file.getFileName() + ".new");
        NbtIo.writeCompressed(waystones, next);
        try (FileChannel channel = FileChannel.open(next, StandardOpenOption.WRITE)) {
            channel.force(true);
        }
        Files.move(next, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }
}

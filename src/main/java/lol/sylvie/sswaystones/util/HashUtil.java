/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Names a waystone after its place. The saves are full of these names: they can never change. */
public final class HashUtil {
    private static final HexFormat HEX = HexFormat.of().withUpperCase();

    private HashUtil() {
    }

    public static String waystoneIdentifier(BlockPos pos, ResourceKey<Level> world) {
        return "<x:%s, y:%s, z:%s, w:%s>".formatted(pos.getX(), pos.getY(), pos.getZ(), world.identifier());
    }

    public static String getHash(BlockPos pos, ResourceKey<Level> world) {
        try {
            byte[] identifier = waystoneIdentifier(pos, world).getBytes(StandardCharsets.UTF_8);
            return HEX.formatHex(MessageDigest.getInstance("SHA-256").digest(identifier));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("Every version of Java has SHA-256", exception);
        }
    }
}

/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.storage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.players.NameAndId;

/** Who may use a waystone, as chosen by its owner. */
public class AccessSettings {
    // "global" and "team" are what the original mod reads and writes: keeping them lets both versions open the same
    // world
    public static final Codec<AccessSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("global").forGetter(settings -> settings.mode == AccessMode.PUBLIC),
            Codec.BOOL.fieldOf("server").forGetter(AccessSettings::isServerOwned),
            Codec.STRING.fieldOf("team").forGetter(settings -> ""),
            Codec.BOOL.optionalFieldOf("private", false).forGetter(settings -> settings.mode == AccessMode.PRIVATE),
            NameAndId.CODEC.listOf().optionalFieldOf("invited", List.of()).forGetter(AccessSettings::getInvited))
            .apply(instance, AccessSettings::decode));

    private final Map<UUID, NameAndId> invited = new LinkedHashMap<>();
    private AccessMode mode;
    private boolean server;

    public AccessSettings() {
        this(AccessMode.DISCOVER, false, List.of());
    }

    public AccessSettings(AccessMode mode, boolean server, List<NameAndId> invited) {
        this.mode = mode;
        this.server = server;
        invited.forEach(player -> this.invited.put(player.id(), player));
    }

    private static AccessSettings decode(boolean global, boolean server, String team, boolean privateAccess,
            List<NameAndId> invited) {
        AccessMode mode = privateAccess ? AccessMode.PRIVATE : global ? AccessMode.PUBLIC : AccessMode.DISCOVER;
        return new AccessSettings(mode, server, invited);
    }

    public AccessMode getMode() {
        return mode;
    }

    public void setMode(AccessMode mode) {
        this.mode = mode;
    }

    /** Hides the owner, opens the waystone to everyone and makes it unbreakable. */
    public boolean isServerOwned() {
        return server;
    }

    public void setServerOwned(boolean server) {
        this.server = server;
    }

    public List<NameAndId> getInvited() {
        return List.copyOf(invited.values());
    }

    public boolean isInvited(UUID player) {
        return invited.containsKey(player);
    }

    public void setInvited(NameAndId player, boolean isInvited) {
        if (isInvited)
            invited.put(player.id(), player);
        else
            invited.remove(player.id());
    }
}

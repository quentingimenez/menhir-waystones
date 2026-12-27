/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.teleport;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Players about to leave. Moving or being hurt keeps them where they are. */
public final class Departures {
    private static final int TICKS_PER_SECOND = 20;
    private static final int TICKS_BETWEEN_NOTES = 8;
    private static final double ALLOWED_MOVE = 0.5;

    private static final Map<UUID, Departure> DEPARTURES = new HashMap<>();

    private Departures() {
    }

    private static final class Departure {
        private final WaystoneRecord waystone;
        private final ServerLevel level;
        private final Vec3 position;
        private final int duration;
        private int elapsed = 0;

        private Departure(ServerPlayer player, WaystoneRecord waystone, int duration) {
            this.waystone = waystone;
            this.level = player.level();
            this.position = player.position();
            this.duration = duration;
        }

        private boolean hasMoved(ServerPlayer player) {
            return player.level() != level || !player.position().closerThan(position, ALLOWED_MOVE);
        }
    }

    public static void initialize() {
        ServerTickEvents.END_SERVER_TICK.register(Departures::tick);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, dealt, taken, blocked) -> {
            if (!blocked && entity instanceof ServerPlayer player && DEPARTURES.remove(player.getUUID()) != null)
                tellCancelled(player, Component.translatable("error.sswaystones.departure_hurt"));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> DEPARTURES.clear());
    }

    public static void request(ServerPlayer player, WaystoneRecord waystone) {
        // Run on main thread to avoid a race condition for Geyser players
        MinecraftServer server = player.level().getServer();
        if (!server.isSameThread()) {
            server.execute(() -> request(player, waystone));
            return;
        }

        DEPARTURES.remove(player.getUUID());
        if (!Teleporter.check(player, waystone))
            return;

        int duration = Waystones.configuration.getInstance().teleportDelay * TICKS_PER_SECOND;
        if (duration <= 0) {
            Teleporter.travel(player, waystone);
            return;
        }
        DEPARTURES.put(player.getUUID(), new Departure(player, waystone, duration));
        player.sendOverlayMessage(Component.translatable("message.sswaystones.departure", waystone.getWaystoneText())
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static void tick(MinecraftServer server) {
        // Travelling may hurt or remove players, which changes the map
        for (Map.Entry<UUID, Departure> entry : Map.copyOf(DEPARTURES).entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Departure departure = entry.getValue();
            if (player == null || !player.isAlive()) {
                DEPARTURES.remove(entry.getKey());
            } else if (departure.hasMoved(player)) {
                DEPARTURES.remove(entry.getKey());
                tellCancelled(player, Component.translatable("error.sswaystones.departure_moved"));
            } else if (departure.elapsed >= departure.duration) {
                DEPARTURES.remove(entry.getKey());
                Teleporter.travel(player, departure.waystone);
            } else {
                if (departure.elapsed % TICKS_BETWEEN_NOTES == 0)
                    playNote(player, (float) departure.elapsed / departure.duration);
                departure.elapsed++;
            }
        }
    }

    // Higher and higher until the departure
    private static void playNote(ServerPlayer player, float progress) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.PLAYERS, 0.8f, 0.6f + 1.2f * progress);
    }

    private static void tellCancelled(ServerPlayer player, Component reason) {
        player.sendOverlayMessage(reason.copy().withStyle(ChatFormatting.RED));
    }
}

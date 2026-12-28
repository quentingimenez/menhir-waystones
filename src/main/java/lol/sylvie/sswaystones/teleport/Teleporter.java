/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.teleport;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.block.WaystoneBlock;
import lol.sylvie.sswaystones.config.Configuration;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.teleport.ArrivalSearch.Arrival;
import lol.sylvie.sswaystones.util.CombatTimer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Moves a player to a waystone, with their mount and the animals they lead. */
public final class Teleporter {
    private static final int PLAYER_REACH = 1;
    private static final int COMPANION_REACH = 3;

    private Teleporter() {
    }

    /** Whether the player may go there now. Tells them why when they may not. */
    private static boolean check(ServerPlayer player, WaystoneRecord waystone) {
        // Everything may have changed while the menu was open
        if (!WaystoneStorage.getServerState(player).contains(waystone))
            return refuse(player, Component.translatable("error.sswaystones.invalid_waystone"));
        if (CombatTimer.isInCombat(player))
            return refuse(player, Component.translatable("error.sswaystones.combat_cooldown"));
        if (!waystone.canPlayerAccess(player))
            return refuse(player, Component.translatable("error.sswaystones.private_waystone"));

        // The mod which adds the dimension may be gone
        ServerLevel level = waystone.getWorld(player.level().getServer());
        if (level == null)
            return refuse(player, Component.translatable("error.sswaystones.no_dimension"));

        if (!(level.getBlockState(waystone.getPos()).getBlock() instanceof WaystoneBlock)
                && Waystones.config().removeInvalidWaystones) {
            WaystoneStorage.getServerState(level.getServer()).destroyWaystone(waystone);
            return refuse(player, Component.translatable("error.sswaystones.invalid_waystone"));
        }

        int missingXp = getXpCost(player, waystone) - player.experienceLevel;
        if (missingXp > 0)
            return refuse(player, Component.translatable("error.sswaystones.not_enough_xp", missingXp));
        return true;
    }

    private static boolean refuse(ServerPlayer player, Component reason) {
        player.sendOverlayMessage(reason.copy().withStyle(ChatFormatting.RED));
        return false;
    }

    /** In levels. */
    public static int getXpCost(ServerPlayer player, WaystoneRecord waystone) {
        if (player.isCreative())
            return 0;
        Configuration.Instance config = Waystones.config();
        return player.level().dimension().equals(waystone.getWorldKey()) ? config.xpCost : config.crossDimensionXpCost;
    }

    /** Whether the player left. Has to run on the thread of the server. */
    public static boolean travel(ServerPlayer player, WaystoneRecord waystone) {
        if (!check(player, waystone))
            return false;

        ServerLevel level = Objects.requireNonNull(waystone.getWorld(player.level().getServer()));
        BlockPos pos = waystone.getPos();
        Direction front = level.getBlockState(pos).getValueOrElse(WaystoneBlock.FACING, Direction.NORTH);

        Entity mount = getMount(player);
        Arrival arrival = mount == null
                ? findPlayerArrival(player, level, pos, front)
                : ArrivalSearch.find(mount.getType(), level, pos, front, COMPANION_REACH);
        if (arrival == null)
            return refuse(player, Component.translatable(
                    mount == null ? "error.sswaystones.no_safe_place" : "error.sswaystones.no_room_for_mount"));

        Map<Entity, Arrival> animals = new LinkedHashMap<>();
        for (Entity animal : getLedAnimals(player, mount)) {
            Arrival place = findAnimalArrival(animal, level, pos, front, arrival);
            if (place == null)
                return refuse(player, Component.translatable("error.sswaystones.no_room_for_animals"));
            animals.put(animal, place);
        }

        int cost = getXpCost(player, waystone);
        if (cost > 0)
            player.giveExperienceLevels(-cost);

        playSound(player);
        // The leads would break on the way
        animals.keySet().forEach(animal -> ((Leashable) animal).removeLeash());
        if (mount == null)
            player.stopRiding();
        move(mount == null ? player : mount, level, arrival);

        animals.forEach((animal, place) -> {
            if (move(animal, level, place) instanceof Leashable moved)
                moved.setLeashedTo(player, true);
        });
        playSound(player);

        WaystoneStorage.getPlayerState(player).setLastUsed(waystone.getHash(), System.currentTimeMillis());
        return true;
    }

    private static List<Entity> getLedAnimals(ServerPlayer player, @Nullable Entity mount) {
        return Leashable.leashableLeashedTo(player).stream().filter(Entity.class::isInstance).map(Entity.class::cast)
                .filter(entity -> entity != mount && !carriesPlayer(entity)).toList();
    }

    // At the place of the player when it is large enough, or they would suffocate
    private static @Nullable Arrival findAnimalArrival(Entity animal, ServerLevel level, BlockPos pos, Direction front,
            Arrival player) {
        Arrival arrival = ArrivalSearch.find(animal.getType(), level, pos, front, COMPANION_REACH);
        if (arrival != null)
            return arrival;
        return level.noCollision(animal.getType().getSpawnAABB(player.position())) ? player : null;
    }

    private static @Nullable Entity move(Entity entity, ServerLevel level, Arrival arrival) {
        // Or they would be hurt by the fall they left
        entity.getSelfAndPassengers().forEach(Entity::resetFallDistance);
        return entity.teleport(new TeleportTransition(level, arrival.position(), Vec3.ZERO, arrival.yaw(), 0,
                TeleportTransition.DO_NOTHING));
    }

    private static void playSound(ServerPlayer player) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_TELEPORT,
                SoundSource.PLAYERS, 0.4f, 1);
    }

    // Only what the player steers, and never with somebody else on it
    private static @Nullable Entity getMount(ServerPlayer player) {
        Entity vehicle = player.getRootVehicle();
        if (vehicle == player || vehicle.getControllingPassenger() != player)
            return null;
        for (Entity passenger : vehicle.getIndirectPassengers())
            if (passenger instanceof ServerPlayer && passenger != player)
                return null;
        return vehicle;
    }

    private static boolean carriesPlayer(Entity entity) {
        for (Entity passenger : entity.getIndirectPassengers())
            if (passenger instanceof ServerPlayer)
                return true;
        return false;
    }

    private static @Nullable Arrival findPlayerArrival(ServerPlayer player, ServerLevel level, BlockPos pos,
            Direction front) {
        Configuration.Instance config = Waystones.config();
        Arrival arrival = ArrivalSearch.find(player.getType(), level, pos, front, PLAYER_REACH);
        if (arrival == null && config.safeTeleport) {
            buildPlatform(player, level, pos.below());
            arrival = ArrivalSearch.find(player.getType(), level, pos, front, PLAYER_REACH);
        }
        if (arrival != null)
            return arrival;

        // On top when there is no room around, also of the waystones above: they may belong to others
        BlockPos top = pos.above(2);
        while (isWaystone(level, top) || isWaystone(level, top.above()))
            top = top.above();
        if (isUnsafe(player, level, top) || isUnsafe(player, level, top.above()))
            return null;
        if (config.safeTeleport) {
            clear(level, top);
            clear(level, top.above());
        }
        return new Arrival(Vec3.atBottomCenterOf(top), ArrivalSearch.yaw(front.getUnitVec3i()));
    }

    // Lava which was put there, or what the player may not break for their arrival
    private static boolean isUnsafe(ServerPlayer player, ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (player.getType().isBlockDangerous(state))
            return true;
        return Waystones.config().safeTeleport && isSolid(level, pos, state)
                && (state.hasBlockEntity() || !level.mayInteract(player, pos));
    }

    private static boolean isSolid(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.getCollisionShape(level, pos).isEmpty();
    }

    private static boolean isWaystone(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof WaystoneBlock;
    }

    private static void buildPlatform(ServerPlayer player, ServerLevel level, BlockPos centre) {
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-1, 0, -1), centre.offset(1, 0, 1))) {
            if (level.getBlockState(pos).isAir() && level.mayInteract(player, pos))
                level.setBlockAndUpdate(pos, Blocks.COBBLESTONE.defaultBlockState());
        }
    }

    // Removes a block that would suffocate the player, unless the server wants to keep it
    private static void clear(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!isSolid(level, pos, state) || state.getDestroySpeed(level, pos) == -1)
            return;

        boolean unremoveable = Waystones.config().safeTeleportUnremovableBlocks.stream().map(Identifier::tryParse)
                .filter(Objects::nonNull).anyMatch(id -> BuiltInRegistries.BLOCK.getValue(id) == state.getBlock());
        if (!unremoveable)
            level.destroyBlock(pos, true);
    }
}

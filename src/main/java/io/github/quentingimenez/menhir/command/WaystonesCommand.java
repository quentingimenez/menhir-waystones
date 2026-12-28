/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.command;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.github.quentingimenez.menhir.Menhir;
import io.github.quentingimenez.menhir.block.WaystoneBlock;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import io.github.quentingimenez.menhir.util.WaystonePermission;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/** Everything under /menhir, for the operators. */
public final class WaystonesCommand {
    private static final SimpleCommandExceptionType WAYSTONE_NOT_FOUND = new SimpleCommandExceptionType(
            Component.translatable("command.menhir.waystone_not_found"));
    private static final SimpleCommandExceptionType SEVERAL_WAYSTONES = new SimpleCommandExceptionType(
            Component.translatable("command.menhir.several_waystones"));
    private static final int SHORT_HASH = 7;

    private WaystonesCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal(Menhir.MOD_ID).requires(WaystonePermission.COMMAND.requirement())
                .executes(WaystonesCommand::showVersion).then(literal("list").executes(WaystonesCommand::list))
                .then(literal("remove")
                        .then(argument("hash", StringArgument.word()).executes(WaystonesCommand::remove)))
                .then(literal("showall").requires(WaystonePermission.SHOW_ALL.requirement())
                        .executes(WaystonesCommand::toggleShowAll))
                .then(ConfigCommand.create()));
    }

    private static int showVersion(CommandContext<CommandSourceStack> context) {
        String version = FabricLoader.getInstance().getModContainer(Menhir.MOD_ID).orElseThrow().getMetadata()
                .getVersion().getFriendlyString();
        context.getSource().sendSuccess(() -> Component.literal("Menhir Waystones " + version), false);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        source.sendSuccess(() -> Component.translatable("command.menhir.list_header"), false);
        WaystoneStorage.getServerState(source.getServer()).getWaystones()
                .forEach(
                        (hash, waystone) -> source.sendSuccess(
                                () -> Component.literal("(%s) [%s > %s] %s".formatted(hash.substring(0, SHORT_HASH),
                                        waystone.getOwnerName(), waystone.getWaystoneName(), waystone.asString())),
                                false));
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        WaystoneStorage storage = WaystoneStorage.getServerState(source.getServer());
        String start = StringArgument.getString(context, "hash").toUpperCase(Locale.ROOT);
        List<WaystoneRecord> matches = storage.getWaystones().values().stream()
                .filter(record -> record.getHash().startsWith(start)).toList();
        if (matches.isEmpty())
            throw WAYSTONE_NOT_FOUND.create();
        if (matches.size() > 1)
            throw SEVERAL_WAYSTONES.create();
        WaystoneRecord waystone = matches.getFirst();
        storage.destroyWaystone(waystone);

        // Remove it in the world, unless the mod of the dimension is gone
        ServerLevel level = waystone.getWorld(source.getServer());
        if (level != null && level.getBlockState(waystone.getPos()).getBlock() instanceof WaystoneBlock)
            level.destroyBlock(waystone.getPos(), true);

        source.sendSuccess(() -> Component.translatable("command.menhir.waystone_removed_successfully"), true);
        return 1;
    }

    private static int toggleShowAll(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        boolean shown = WaystoneStorage.getServerState(source.getServer()).toggleShowAll(source.getPlayerOrException());
        source.sendSuccess(() -> shown
                ? Component.translatable("command.menhir.showall_on").withStyle(ChatFormatting.GREEN)
                : Component.translatable("command.menhir.showall_off").withStyle(ChatFormatting.RED), true);
        return 1;
    }
}

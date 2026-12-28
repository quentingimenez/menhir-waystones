/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import static lol.sylvie.sswaystones.storage.AccessMode.*;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.block.ModBlocks;
import lol.sylvie.sswaystones.block.WaystoneBlock;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

public class CommandGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(3, 2, 3);
    private static final Set<String> OPTIONS = Set.of("xp_cost", "cross_dimension_xp_cost", "combat_cooldown",
            "pve_combat", "waystone_limit", "paranoid_teleport", "paranoid_teleport_unremovable_blocks",
            "remove_invalid_waystones", "village_structures");

    private static final class Console implements CommandSource {
        private final List<String> lines = new ArrayList<>();

        @Override
        public void sendSystemMessage(Component message) {
            lines.add(message.getString());
        }

        @Override
        public boolean acceptsSuccess() {
            return true;
        }

        @Override
        public boolean acceptsFailure() {
            return true;
        }

        @Override
        public boolean shouldInformAdmins() {
            return false;
        }
    }

    // Registered like when the server starts, which keeps its own commands hidden
    private static CommandDispatcher<CommandSourceStack> commands(GameTestHelper helper) {
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        CommandBuildContext context = CommandBuildContext.simple(helper.getLevel().enabledFeatures());
        CommandRegistrationCallback.EVENT.invoker().register(dispatcher, context, Commands.CommandSelection.DEDICATED);
        return dispatcher;
    }

    private static List<String> run(GameTestHelper helper, String command, @Nullable Entity entity)
            throws CommandSyntaxException {
        MinecraftServer server = helper.getLevel().getServer();
        Console console = new Console();
        CommandSourceStack source = server.createCommandSourceStack().withSource(console);
        int result = commands(helper).execute("sswaystones " + command,
                entity == null ? source : source.withEntity(entity));
        helper.assertValueEqual(result, 1, "result of " + command);
        return console.lines;
    }

    static List<String> run(GameTestHelper helper, String command) {
        try {
            return run(helper, command, null);
        } catch (CommandSyntaxException exception) {
            throw helper.assertionException(command + ": " + exception.getMessage());
        }
    }

    private static String refused(GameTestHelper helper, String command) {
        try {
            run(helper, command, null);
        } catch (CommandSyntaxException exception) {
            return exception.getRawMessage().getString();
        }
        throw helper.assertionException("Accepted: " + command);
    }

    private static Set<String> children(CommandNode<CommandSourceStack> node) {
        return node.getChildren().stream().map(CommandNode::getName).collect(Collectors.toCollection(TreeSet::new));
    }

    @GameTest
    public void theCommandsKeepTheirNames(GameTestHelper helper) {
        CommandNode<CommandSourceStack> root = commands(helper).getRoot().getChild("sswaystones");
        helper.assertValueEqual(children(root), Set.of("list", "remove", "showall", "config"), "commands");
        helper.assertValueEqual(children(root.getChild("config")), Set.of("help", "reload", "save", "set", "get"),
                "config");
        helper.succeed();
    }

    @GameTest
    public void theCommandsAreForOperators(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        CommandNode<CommandSourceStack> root = commands(helper).getRoot().getChild("sswaystones");
        helper.assertFalse(root.canUse(player.createCommandSourceStack()), "Open to everyone");
        Fixtures.asOperator(player, () -> {
            helper.assertTrue(root.canUse(player.createCommandSourceStack()), "Closed to operators");
            helper.assertTrue(root.getChild("showall").canUse(player.createCommandSourceStack()), "Closed: showall");
        });
        helper.succeed();
    }

    @GameTest
    public void everyKindOfOptionCanBeSet(GameTestHelper helper) {
        Fixtures.configured(config -> {
        }, () -> {
            var config = Waystones.config();
            helper.assertValueEqual(run(helper, "config set xp_cost 3"), List.of("Set xp_cost to 3!"), "answer");
            helper.assertValueEqual(config.xpCost, 3, "number");
            run(helper, "config set pve_combat true");
            helper.assertTrue(config.pveCombat, "Not set");
            run(helper, "config set paranoid_teleport_unremovable_blocks [\"minecraft:stone\", minecraft:dirt]");
            helper.assertValueEqual(config.safeTeleportUnremovableBlocks, List.of("minecraft:stone", "minecraft:dirt"),
                    "list");
            helper.assertValueEqual(run(helper, "config get paranoid_teleport_unremovable_blocks"),
                    List.of("paranoid_teleport_unremovable_blocks \u00a77= [minecraft:stone, minecraft:dirt]"),
                    "answer");
            run(helper, "config set paranoid_teleport_unremovable_blocks minecraft:chest,minecraft:barrel");
            helper.assertValueEqual(config.safeTeleportUnremovableBlocks,
                    List.of("minecraft:chest", "minecraft:barrel"), "list without spaces");
            run(helper, "config set paranoid_teleport_unremovable_blocks []");
            helper.assertValueEqual(config.safeTeleportUnremovableBlocks, List.of(), "empty list");
        });
        helper.succeed();
    }

    @GameTest
    public void wrongOptionsAreRefused(GameTestHelper helper) {
        int before = Waystones.config().xpCost;
        helper.assertValueEqual(refused(helper, "config set xp_cost many"), "Invalid type for config value.",
                "message");
        helper.assertValueEqual(Waystones.config().xpCost, before, "value");
        helper.assertValueEqual(refused(helper, "config set nothing 1"), refused(helper, "config get nothing"),
                "message");
        helper.succeed();
    }

    @GameTest
    public void helpDescribesEveryOption(GameTestHelper helper) {
        List<String> lines = run(helper, "config help");
        Set<String> described = lines.stream().skip(1).map(line -> line.substring(0, line.indexOf(" \u00a77= ")))
                .collect(Collectors.toSet());
        helper.assertValueEqual(described, OPTIONS, "options");
        helper.assertTrue(lines.stream().noneMatch(line -> line.contains("config.sswaystones.")), "No text: " + lines);
        helper.succeed();
    }

    @GameTest
    public void waystonesAreListedAndRemoved(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Home", WAYSTONE, PUBLIC);
        Fixtures.discover(player, record);
        helper.setBlock(WAYSTONE, Fixtures.WAYSTONE_BLOCK);
        BlockPos pos = record.getPos();
        String id = record.getHash().substring(0, 7);
        helper.assertValueEqual(run(helper, "list").getLast(), "(%s) [Owner > Home] <x:%d, y:%d, z:%d, w:%s>"
                .formatted(id, pos.getX(), pos.getY(), pos.getZ(), helper.getLevel().dimension().identifier()), "line");

        refused(helper, "remove nothing");
        run(helper, "remove " + id.toLowerCase(Locale.ROOT));
        helper.assertTrue(storage.getWaystones().isEmpty(), "Still recorded");
        helper.assertTrue(WaystoneStorage.getPlayerState(player).getDiscoveredWaystones().isEmpty(), "Remembered");
        helper.assertBlockPresent(Blocks.AIR, WAYSTONE);
        helper.succeed();
    }

    @GameTest
    public void aVagueNameRemovesNothing(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        // More than the first letters there are
        for (int i = 0; i < 17; i++)
            Fixtures.add(helper, Fixtures.OWNER, "Home", WAYSTONE.above(i), PUBLIC);
        String shared = storage.getWaystones().keySet().stream().map(hash -> hash.substring(0, 1)).filter(
                start -> storage.getWaystones().keySet().stream().filter(hash -> hash.startsWith(start)).count() > 1)
                .findFirst().orElseThrow();
        refused(helper, "remove " + shared);
        helper.assertValueEqual(storage.getWaystones().size(), 17, "waystones");
        helper.succeed();
    }

    @GameTest
    public void everyStyleIsRemoved(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        for (WaystoneBlock waystone : ModBlocks.WAYSTONES) {
            WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Home", WAYSTONE, PUBLIC);
            helper.setBlock(WAYSTONE, waystone);
            run(helper, "remove " + record.getHash());
            helper.assertBlockPresent(Blocks.AIR, WAYSTONE);
        }
        helper.succeed();
    }

    @GameTest
    public void waystonesOfALostDimensionAreRemoved(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        WaystoneRecord record = Fixtures.addInLostDimension(helper, WAYSTONE);
        run(helper, "remove " + record.getHash());
        helper.assertTrue(storage.getWaystones().isEmpty(), "Still recorded");
        helper.succeed();
    }

    @GameTest
    public void operatorsMaySeeEverything(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord secret = Fixtures.add(helper, Fixtures.OWNER, "Secret", WAYSTONE, PRIVATE);
        Fixtures.asOperator(player, () -> {
            helper.assertTrue(storage.getAccessibleWaystones(player, null).isEmpty(), "Shown without asking");
            showAll(helper, player);
            helper.assertValueEqual(storage.getAccessibleWaystones(player, null), List.of(secret), "waystones");
        });
        helper.assertTrue(storage.getAccessibleWaystones(player, null).isEmpty(), "Shown to a former operator");
        Fixtures.asOperator(player, () -> {
            showAll(helper, player);
            helper.assertTrue(storage.getAccessibleWaystones(player, null).isEmpty(), "Not turned off");
        });
        helper.succeed();
    }

    private static void showAll(GameTestHelper helper, ServerPlayer player) {
        try {
            run(helper, "showall", player);
        } catch (CommandSyntaxException exception) {
            throw helper.assertionException(exception.getMessage());
        }
    }
}

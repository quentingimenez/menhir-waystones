/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import eu.pb4.polymer.common.api.PolymerCommonUtils;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import io.github.quentingimenez.menhir.block.ModBlocks;
import io.github.quentingimenez.menhir.block.WaystoneBlock;
import io.github.quentingimenez.menhir.block.WaystoneStyle;
import io.github.quentingimenez.menhir.gui.IconChoices;
import io.github.quentingimenez.menhir.gui.JavaViewerGui;
import io.github.quentingimenez.menhir.gui.SearchGui;
import io.github.quentingimenez.menhir.item.ModItems;
import io.github.quentingimenez.menhir.storage.AccessMode;
import io.github.quentingimenez.menhir.storage.AccessSettings;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import io.github.quentingimenez.menhir.teleport.Teleporter;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Takes the pictures of the README, always in the same places. The menus are in both languages. */
public class ReadmeClientTest implements FabricClientGameTest {
    private static final String SEED = "menhir";
    private static final int NEXT_PAGE = 52;

    /** Where a waystone stands, and from where it is seen: x, y, z, yaw, pitch. */
    private record Scene(String name, ResourceKey<Level> level, WaystoneStyle style, BlockPos stone, Direction facing,
            String eye) {
    }

    private static final Scene CHERRY = new Scene("cherry", Level.OVERWORLD, WaystoneStyle.STONE,
            new BlockPos(-1058, 87, 909), Direction.NORTH, "-1060.5 88.5 904.3 -30 16");
    private static final Scene BADLANDS = new Scene("badlands", Level.OVERWORLD, WaystoneStyle.RED_SANDSTONE,
            new BlockPos(-1983, 64, -1397), Direction.NORTH, "-1980.5 63.8 -1402.1 20 3");
    private static final List<Scene> DARK = List.of(
            new Scene("end", Level.END, WaystoneStyle.END_STONE, new BlockPos(1239, 64, 122), Direction.NORTH,
                    "1240.5 63.8 116.6 10 3"),
            new Scene("nether", Level.NETHER, WaystoneStyle.NETHER_BRICK, new BlockPos(29, 66, 56), Direction.EAST,
                    "35.1 65.8 54.5 70 3"));

    /** The menus as a player with this language sees them, and what they called their waystones. */
    private record Speech(String language, String suffix, String home, String blazes, String cherries, String ships,
            String harbor, String mine, String market, String pass, String fields, String hills) {
    }

    private static final Speech ENGLISH = new Speech("en_us", "", "Home", "Blaze farm", "Cherry valley", "End ships",
            "Harbor", "Iron mine", "Market", "Mountain pass", "Wheat fields", "Red hills");
    private static final Speech FRENCH = new Speech("fr_fr", "_fr", "Maison", "Ferme à blazes", "Vallée aux cerisiers",
            "Vaisseaux de l'End", "Port", "Mine de fer", "Marché", "Col de montagne", "Champs de blé",
            "Collines rouges");

    private static final List<String> RED_HILLS = List.of(ENGLISH.hills(), FRENCH.hills());

    @Override
    public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> {
            client.options.languageCode = "en_us";
            client.options.renderDistance().set(12);
            client.options.fov().set(60);
            client.options.gamma().set(1.0);
        });
        context.getInput().resizeWindow(1600, 900);
        // The window has to be large enough for it
        context.runOnClient(client -> client.options.guiScale().set(3));
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(state -> state.setSeed(SEED)).create()) {
            TestServerContext server = world.getServer();
            for (String command : List.of("gamerule advance_time false", "gamerule advance_weather false",
                    "gamerule spawn_mobs false", "weather clear", "time set 2500", "gamemode spectator @a"))
                server.runCommand(command);
            context.runOnClient(client -> client.gui.hud.toggle());
            photographVillage(context, server);
            photographStyles(context, server);
            photographTravel(context, server);
            photographScene(context, server, BADLANDS);
            photographScene(context, server, CHERRY);
            photographMenus(context, server, ENGLISH);
            photographMenus(context, server, FRENCH);
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            DARK.forEach(scene -> photographScene(context, server, scene));
        }
    }

    private static void look(TestServerContext server, ResourceKey<Level> level, String eye) {
        server.runCommand("execute in %s run tp @a %s".formatted(level.identifier(), eye));
    }

    private static void waitForChunks(ClientGameTestContext context) {
        context.waitTicks(100);
    }

    private static void photographScene(ClientGameTestContext context, TestServerContext server, Scene scene) {
        look(server, scene.level(), scene.eye());
        waitForChunks(context);
        server.runOnServer(minecraft -> minecraft.getLevel(scene.level()).setBlockAndUpdate(scene.stone(),
                stone(scene.style(), scene.facing())));
        context.waitTicks(20);
        picture(context, scene.name());
    }

    private static BlockState stone(WaystoneStyle style, Direction facing) {
        return ModBlocks.WAYSTONES.get(style.ordinal()).defaultBlockState().setValue(WaystoneBlock.FACING, facing);
    }

    // The game built it, with its waystone
    private static void photographVillage(ClientGameTestContext context, TestServerContext server) {
        look(server, Level.OVERWORLD, "713.6 66.2 186.2 -68 14");
        waitForChunks(context);
        picture(context, "village");
    }

    // On three steps of grass in the sea, in front of the village
    private static void photographStyles(ClientGameTestContext context, TestServerContext server) {
        look(server, Level.OVERWORLD, "745.5 69 248.5 180 20");
        waitForChunks(context);
        server.runOnServer(minecraft -> {
            ServerLevel level = minecraft.overworld();
            for (int i = 0; i < 15; i++) {
                int row = i / 5;
                BlockPos pos = new BlockPos(739 + i % 5 * 3, 64 + row, 240 - row * 3);
                for (BlockPos ground : BlockPos.betweenClosed(pos.offset(-2, -2, -1), pos.offset(2, -1, 1)))
                    level.setBlockAndUpdate(ground, Blocks.GRASS_BLOCK.defaultBlockState());
                level.setBlockAndUpdate(pos, stone(WaystoneStyle.values()[i], Direction.SOUTH));
            }
        });
        context.waitTicks(100); // Skins are downloaded
        look(server, Level.OVERWORLD, "745.5 66.2 250.5 180 6");
        context.waitTicks(20);
        picture(context, "styles");
    }

    // A real travel, on a horse and with a sheep
    private static void photographTravel(ClientGameTestContext context, TestServerContext server) {
        BlockPos stone = new BlockPos(-1993, 70, -1417);
        look(server, Level.OVERWORLD, "-1993 90 -1417 0 60");
        waitForChunks(context);
        server.runOnServer(minecraft -> {
            ServerLevel level = minecraft.overworld();
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, stone);
            level.setBlockAndUpdate(ground, stone(WaystoneStyle.RED_SANDSTONE, Direction.EAST));
            ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
            player.setGameMode(GameType.CREATIVE);
            player.snapTo(Vec3
                    .atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, stone.offset(20, 0, 0))));
            WaystoneRecord record = add(WaystoneStorage.getServerState(minecraft), player, ENGLISH.hills(), ground,
                    Level.OVERWORLD, Items.CACTUS);
            Horse horse = EntityTypes.HORSE.spawn(level, player.blockPosition(), EntitySpawnReason.COMMAND);
            horse.setTamed(true);
            horse.setNoAi(true);
            horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
            horse.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.GOLDEN_HORSE_ARMOR));
            Sheep sheep = EntityTypes.SHEEP.spawn(level, player.blockPosition(), EntitySpawnReason.COMMAND);
            sheep.setColor(DyeColor.WHITE);
            sheep.setNoAi(true);
            sheep.setLeashedTo(player, true);
            player.startRiding(horse);
            if (!Teleporter.travel(player, record))
                throw new AssertionError("No travel");
            if (player.getVehicle() != horse || sheep.getLeashHolder() != player)
                throw new AssertionError("An animal stayed behind");
            // With a saddle, the horse would turn with the eyes of its rider
            horse.setItemSlot(EquipmentSlot.SADDLE, ItemStack.EMPTY);
            // They all arrive on the same spot, and this one cannot walk away
            sheep.snapTo(player.getX() + 1.4, horse.getY(), player.getZ() - 2.2, -20, 0);
            sheep.setYBodyRot(-20);
            sheep.setYHeadRot(-20);
        });
        context.waitTicks(60);
        server.runCommand("attribute @p minecraft:camera_distance base set 5");
        context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.getInput().lookAt(-45, 8);
        context.waitTicks(10);
        picture(context, "travel");
        context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
        withPlayer(server, player -> {
            player.stopRiding();
            player.setGameMode(GameType.SPECTATOR);
        });
        server.runCommand("kill @e[type=!player]");
    }

    private static void picture(ClientGameTestContext context, String name) {
        context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
    }

    private static void withPlayer(TestServerContext server, Consumer<ServerPlayer> action) {
        server.runOnServer(minecraft -> action.accept(minecraft.getPlayerList().getPlayers().getFirst()));
    }

    // The labels of the game itself come from the client, those of the mod from the server
    private static void speak(ClientGameTestContext context, String language) {
        context.runOnClient(client -> {
            client.options.languageCode = language;
            client.getLanguageManager().setSelected(language);
            client.getLanguageManager().onResourceManagerReload(client.getResourceManager());
            client.options.broadcastOptions();
        });
        context.waitTicks(10);
    }

    private static void photographMenus(ClientGameTestContext context, TestServerContext server, Speech speech) {
        speak(context, speech.language());
        withPlayer(server, player -> {
            PolymerCommonUtils.setHasResourcePack(player.connection, PolymerResourcePackUtils.getMainUuid(), true);
            WaystoneStorage storage = WaystoneStorage.getServerState(player.level().getServer());
            BlockPos here = player.blockPosition();
            WaystoneRecord home = add(storage, player, speech.home(), here.offset(40, 0, 12), Level.OVERWORLD,
                    Items.CAMPFIRE);
            home.getAccessSettings().setMode(AccessMode.PUBLIC);
            WaystoneStorage.getPlayerState(player).setFavorite(home.getHash(), true);
            add(storage, player, speech.blazes(), here.offset(8, 0, 8), Level.NETHER, Items.BLAZE_ROD);
            add(storage, player, speech.cherries(), here.offset(-600, 0, 300), Level.OVERWORLD, Items.OAK_SAPLING);
            add(storage, player, speech.ships(), new BlockPos(1200, 70, 0), Level.END, Items.ELYTRA);
            add(storage, player, speech.harbor(), here.offset(320, 0, -900), Level.OVERWORLD, Items.OAK_BOAT);
            add(storage, player, speech.mine(), here.offset(840, -50, 30), Level.OVERWORLD, Items.IRON_PICKAXE);
            add(storage, player, speech.market(), here.offset(-200, 0, -80), Level.OVERWORLD, Items.EMERALD);
            add(storage, player, speech.pass(), here.offset(1500, 90, 700), Level.OVERWORLD, Items.SNOWBALL);
            add(storage, player, speech.fields(), here.offset(100, 0, -40), Level.OVERWORLD, Items.WHEAT);
            storage.getWaystones().values().stream().filter(record -> RED_HILLS.contains(record.getWaystoneName()))
                    .findFirst().orElseThrow().setWaystoneName(speech.hills());
            new JavaViewerGui(player, null).open();
        });
        context.waitTicks(20);
        hover(context, 6, 0, 1, "menu" + speech.suffix());
        photographPages(context, server, "pages" + speech.suffix());
        withPlayer(server, player -> new SearchGui(player, null).open());
        context.waitTicks(10);
        context.getInput().setCursorPos(5, 5);
        LookClientTest.search(context, "m");
        picture(context, "search" + speech.suffix());
        withPlayer(server, player -> Menus.openSettings(player, home(player, speech)));
        context.waitTicks(10);
        hover(context, 3, 5, 1, "settings" + speech.suffix());
        withPlayer(server, player -> Menus.click(Menus.openSettings(player, home(player, speech)), 12));
        context.waitTicks(10);
        hover(context, 5, 4, 4, "icons" + speech.suffix());
        photographRecipe(context, server, "recipe_waystone" + speech.suffix(),
                new ItemStack(ModItems.WAYSTONES.getFirst()), null, Items.ENDER_EYE, null, Items.REDSTONE,
                Items.MOSSY_STONE_BRICK_SLAB, Items.REDSTONE, Items.MOSSY_STONE_BRICKS, Items.MOSSY_STONE_BRICKS,
                Items.MOSSY_STONE_BRICKS);
        photographRecipe(context, server, "recipe_portable" + speech.suffix(),
                new ItemStack(ModItems.PORTABLE_WAYSTONE), Items.IRON_INGOT, Items.ENDER_EYE, Items.IRON_INGOT,
                Items.REDSTONE, Items.NETHER_STAR, Items.REDSTONE, Items.IRON_INGOT, Items.QUARTZ, Items.IRON_INGOT);
    }

    // On the middle one of three pages, to have both arrows
    private static void photographPages(ClientGameTestContext context, TestServerContext server, String name) {
        withPlayer(server, player -> {
            WaystoneStorage storage = WaystoneStorage.getServerState(player.level().getServer());
            for (int i = 0; i < 100; i++)
                add(storage, player, "W-%03d".formatted(i + 1), new BlockPos(i, 100, 5000), Level.OVERWORLD,
                        IconChoices.ALL.get(i % IconChoices.ALL.size()));
            JavaViewerGui gui = new JavaViewerGui(player, null);
            gui.open();
            Menus.click(gui, NEXT_PAGE);
        });
        context.waitTicks(20);
        hover(context, 6, 7, 5, name);
        withPlayer(server, player -> {
            WaystoneStorage storage = WaystoneStorage.getServerState(player.level().getServer());
            storage.getWaystones().values().stream().filter(record -> record.getWaystoneName().startsWith("W-"))
                    .toList().forEach(storage::destroyWaystone);
        });
    }

    private static WaystoneRecord home(ServerPlayer player, Speech speech) {
        return WaystoneStorage.getServerState(player.level().getServer()).getWaystones().values().stream()
                .filter(record -> record.getWaystoneName().equals(speech.home())).findFirst().orElseThrow();
    }

    private static WaystoneRecord add(WaystoneStorage storage, ServerPlayer owner, String name, BlockPos pos,
            ResourceKey<Level> level, Item icon) {
        WaystoneRecord record = new WaystoneRecord(owner.getUUID(), owner.getName().getString(), name, pos, level,
                new AccessSettings(), icon);
        storage.addWaystone(record);
        return record;
    }

    // The game finds the result by itself: an empty place there means a wrong recipe
    private static void photographRecipe(ClientGameTestContext context, TestServerContext server, String name,
            ItemStack result, Item... grid) {
        withPlayer(server, player -> {
            BlockPos table = player.blockPosition().below();
            player.level().setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
            player.openMenu(new SimpleMenuProvider(
                    (id, inventory, user) -> new CraftingMenu(id, inventory,
                            ContainerLevelAccess.create(player.level(), table)),
                    Component.translatable("container.crafting")));
            CraftingMenu menu = (CraftingMenu) player.containerMenu;
            for (int i = 0; i < grid.length; i++)
                if (grid[i] != null)
                    menu.getInputGridSlots().get(i).set(new ItemStack(grid[i]));
        });
        context.waitTicks(10);
        withPlayer(server, player -> {
            ItemStack made = player.containerMenu.getSlot(0).getItem();
            if (!ItemStack.isSameItem(made, result))
                throw new AssertionError(name + " makes " + made);
        });
        context.getInput().setCursorPos(5, 5);
        context.waitTicks(5);
        picture(context, name);
        withPlayer(server, player -> {
            ((CraftingMenu) player.containerMenu).getInputGridSlots().forEach(slot -> slot.set(ItemStack.EMPTY));
            player.closeContainer();
        });
    }

    private static void hover(ClientGameTestContext context, int rows, int column, int row, String name) {
        double[] cursor = context.computeOnClient(client -> {
            double scale = client.getWindow().getGuiScale();
            return new double[]{(client.getWindow().getGuiScaledWidth() / 2.0 + column * 18 - 72) * scale,
                    (client.getWindow().getGuiScaledHeight() / 2.0 + row * 18 - 31 - rows * 9) * scale};
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(5);
        picture(context, name);
    }
}

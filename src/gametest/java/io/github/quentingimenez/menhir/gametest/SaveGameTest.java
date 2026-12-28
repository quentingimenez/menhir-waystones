/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import static io.github.quentingimenez.menhir.gametest.Menus.*;
import static io.github.quentingimenez.menhir.storage.AccessMode.*;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.gui.SimpleGui;
import io.github.quentingimenez.menhir.block.WaystoneBlockEntity;
import io.github.quentingimenez.menhir.gui.JavaViewerGui;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import io.github.quentingimenez.menhir.teleport.Teleporter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;

/**
 * The files already written have to stay readable.
 */
public class SaveGameTest {
    // The fields added to the format since then are missing
    private static final String FIRST = "first-format.dat";
    private static final UUID PLAYER = UUID.fromString("a3472614-65d4-3504-aa3d-643ac268d418");

    private static CompoundTag read(String file) {
        try (InputStream stream = SaveGameTest.class.getResourceAsStream("/compatibility/" + file)) {
            return NbtIo.readCompressed(Objects.requireNonNull(stream), NbtAccounter.unlimitedHeap())
                    .getCompoundOrEmpty("data");
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static RegistryOps<Tag> format(GameTestHelper helper) {
        return helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
    }

    private static WaystoneStorage load(GameTestHelper helper, Tag save) {
        return WaystoneStorage.CODEC.parse(format(helper), save).getOrThrow();
    }

    private static WaystoneRecord find(WaystoneStorage storage, String name) {
        return storage.getWaystones().values().stream().filter(record -> record.getWaystoneName().equals(name))
                .findFirst().orElseThrow();
    }

    @GameTest
    public void readsTheFirstFormat(GameTestHelper helper) {
        WaystoneStorage storage = load(helper, read(FIRST));
        helper.assertValueEqual(storage.getWaystones().size(), 14, "waystones");
        storage.getWaystones()
                .forEach((hash, record) -> helper.assertValueEqual(record.getHash(), hash, record.asString()));

        helper.assertValueEqual(find(storage, "Publique chez Alex").getAccessSettings().getMode(), PUBLIC, "mode");
        helper.assertValueEqual(find(storage, "Privée chez Alex").getAccessSettings().getMode(), PRIVATE, "mode");
        WaystoneRecord invited = find(storage, "Privée, tu es invité");
        helper.assertTrue(invited.getAccessSettings().isInvited(PLAYER), "Guest lost");
        long used = storage.getPlayers().get(PLAYER).getLastUsed(find(storage, "Lagoonmire").getHash());
        helper.assertValueEqual(used, 1798412719418L, "last use");
        helper.succeed();
    }

    // Nothing is lost by a new version
    @GameTest
    public void writesWhatItRead(GameTestHelper helper) {
        Tag save = read(FIRST);
        Tag written = WaystoneStorage.CODEC.encodeStart(format(helper), load(helper, save)).getOrThrow();
        helper.assertValueEqual(written, save, "save");
        helper.succeed();
    }

    @GameTest
    public void theFileStaysInItsPlace(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Path file = server.getWorldPath(LevelResource.ROOT).resolve("data/menhir/waystones.dat");
        try {
            Files.deleteIfExists(file);
            WaystoneStorage.getServerState(server).setDirty();
            server.getDataStorage().saveAndJoin();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
        helper.assertTrue(Files.exists(file), "Not saved in " + file);
        helper.succeed();
    }

    // After a crash, the first visitor would get a waystone which is not in the file
    @GameTest(maxTicks = 200)
    public void aChangeIsSavedWithoutWaiting(GameTestHelper helper) {
        // The other tests save too, but in the first tick
        MinecraftServer server = helper.getLevel().getServer();
        helper.runAtTickTime(20, () -> WaystoneStorage.getServerState(server).setDirty());
        helper.runAtTickTime(21,
                () -> helper.assertTrue(
                        WaystoneStorage.getServerState(server).isDirty() || server.getTickCount() % 100 <= 1,
                        "Saved by another test"));
        helper.runAtTickTime(130, () -> {
            helper.assertFalse(WaystoneStorage.getServerState(server).isDirty(), "Still not saved");
            helper.succeed();
        });
    }

    // A crash while writing would lose every waystone
    @GameTest
    public void aFileIsNeverHalfWritten(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        Path file = server.getWorldPath(LevelResource.ROOT).resolve("data/menhir/waystones.dat");
        try {
            WaystoneStorage.getServerState(server).setDirty();
            server.getDataStorage().saveAndJoin();
            Object before = Files.readAttributes(file, BasicFileAttributes.class).fileKey();
            Path link = file.resolveSibling("before.dat");
            Files.deleteIfExists(link);
            Files.createLink(link, file);
            byte[] old = Files.readAllBytes(link);
            WaystoneStorage storage = WaystoneStorage.getServerState(server);
            storage.addWaystone(Fixtures.add(helper, Fixtures.OWNER, "One more", new BlockPos(1, 90, 1), PUBLIC));
            server.getDataStorage().saveAndJoin();
            helper.assertTrue(Arrays.equals(Files.readAllBytes(link), old), "The old file was changed in place");
            helper.assertFalse(Arrays.equals(Files.readAllBytes(file), old), "Nothing new");
            helper.assertFalse(Objects.equals(before, Files.readAttributes(file, BasicFileAttributes.class).fileKey()),
                    "Same file");
            Files.delete(link);
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
        helper.succeed();
    }

    private record Watcher(GameTestHelper helper, WaystoneStorage storage) {
        void savedAfter(String change, Runnable action) {
            storage.setDirty(false);
            action.run();
            helper.assertTrue(storage.isDirty(), "Not saved: " + change);
        }
    }

    // The game only writes the file when it is told that something changed
    @GameTest
    public void everyChangeIsSaved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Watcher watcher = new Watcher(helper, storage);

        helper.setBlock(pos, Fixtures.WAYSTONE_BLOCK);
        watcher.savedAfter("creation", () -> helper.useBlock(pos, player));
        WaystoneRecord mine = storage.getWaystones().values().iterator().next();
        mine.getAccessSettings().setMode(PRIVATE);
        WaystoneRecord found = Fixtures.add(helper, Fixtures.OWNER, "Found", pos.above(5), DISCOVER);
        Fixtures.discover(player, found);
        Fixtures.add(helper, Fixtures.OWNER, "Other", pos.above(8), PUBLIC);

        JavaViewerGui list = new JavaViewerGui(player, null);
        watcher.savedAfter("favorite", () -> click(list, 0, ClickType.MOUSE_RIGHT));
        watcher.savedAfter("order", () -> click(list, 45));
        list.open();
        watcher.savedAfter("details", () -> swapHands(player, 0));
        SimpleGui settings = openSettings(player, mine);
        watcher.savedAfter("name above", () -> click(settings, 11));
        watcher.savedAfter("access", () -> click(settings, 14));
        mine.getAccessSettings().setMode(PRIVATE);
        click(openSettings(player, mine), 12);
        watcher.savedAfter("icon", () -> click(openGui(player), 0));
        mine.getAccessSettings().setInvited(new NameAndId(Fixtures.OWNER, "Zoe"), true);
        click(openSettings(player, mine), 15);
        watcher.savedAfter("guest", () -> click(openGui(player), 0));
        watcher.savedAfter("name",
                () -> SettingsGameTest.answer(player, SettingsGameTest.answerWith(mine, "Renamed", false)));
        Fixtures.asOperator(player, () -> {
            SimpleGui server = openSettings(player, mine);
            watcher.savedAfter("server waystone", () -> click(server, 25));
            SimpleGui theirs = openSettings(player, found);
            watcher.savedAfter("owner", () -> click(theirs, 24));
        });
        found.getAccessSettings().setMode(DISCOVER);

        watcher.savedAfter("travel", () -> Teleporter.travel(player, mine));
        watcher.savedAfter("destruction", () -> helper.setBlock(pos, Blocks.AIR));
        helper.assertFalse(storage.getWaystones().containsKey(mine.getHash()), "Still recorded");
        helper.succeed();
    }

    // A waystone in a loaded chunk used to have the file written again every time the world was saved
    @GameTest
    public void aWaystoneNobodyUsesIsNotSavedAgain(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 2, 3);
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        helper.setBlock(pos, Fixtures.WAYSTONE_BLOCK);
        Fixtures.add(helper, Fixtures.OWNER, "Quiet", pos, DISCOVER);
        storage.setDirty(false);
        helper.getBlockEntity(pos, WaystoneBlockEntity.class).tick(helper.getLevel());
        helper.assertFalse(storage.isDirty(), "Saved without a change");
        helper.succeed();
    }

    @GameTest
    public void forgettingIsSaved(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Fixtures.discover(player, Fixtures.add(helper, Fixtures.OWNER, "Found", new BlockPos(3, 2, 3), DISCOVER));
        click(new JavaViewerGui(player, null), 0, ClickType.MOUSE_RIGHT_SHIFT);
        new Watcher(helper, storage).savedAfter("forgotten waystone", () -> click(openGui(player), 10));
        helper.succeed();
    }

    @GameTest
    public void whatAnOwnerForgotIsSaved(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", new BlockPos(3, 2, 3), PUBLIC);
        mine.forget(player);
        Tag save = WaystoneStorage.CODEC.encodeStart(format(helper), storage).getOrThrow();
        helper.assertTrue(load(helper, save).getPlayers().get(player.getUUID()).isHidden(mine.getHash()), "Lost");
        helper.succeed();
    }

    @GameTest
    public void theNumbersGoOnAfterARestart(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        storage.destroyWaystone(storage.createWaystone(pos, helper.getLevel(), player));
        Tag save = WaystoneStorage.CODEC.encodeStart(format(helper), storage).getOrThrow();
        helper.assertValueEqual(load(helper, save).createWaystone(pos, helper.getLevel(), player).getWaystoneName(),
                "W-002", "name");
        helper.succeed();
    }

    @GameTest
    public void theDetailsStayShownAfterARestart(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        new JavaViewerGui(player, null).open();
        swapHands(player, 0);
        Tag save = WaystoneStorage.CODEC.encodeStart(format(helper), storage).getOrThrow();
        helper.assertTrue(load(helper, save).getPlayers().get(player.getUUID()).isDetailed(), "Lost");
        helper.succeed();
    }
}

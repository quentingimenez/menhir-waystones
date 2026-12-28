/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import static io.github.quentingimenez.menhir.gametest.Menus.*;
import static io.github.quentingimenez.menhir.storage.AccessMode.*;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.gui.SimpleGui;
import io.github.quentingimenez.menhir.block.ModBlocks;
import io.github.quentingimenez.menhir.block.PillarHitbox;
import io.github.quentingimenez.menhir.block.WaystoneBlock;
import io.github.quentingimenez.menhir.block.WaystoneBlockEntity;
import io.github.quentingimenez.menhir.gui.JavaViewerGui;
import io.github.quentingimenez.menhir.storage.AccessMode;
import io.github.quentingimenez.menhir.storage.AccessSettings;
import io.github.quentingimenez.menhir.storage.PlayerData;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import io.github.quentingimenez.menhir.teleport.Teleporter;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** What a player does while another one has a window open, or after them. */
public class MultiplayerGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(3, 2, 3);
    private static final int SHOW_NAME = 11;
    private static final int ICON = 12;
    private static final int ACCESS = 14;
    private static final int PLAYERS = 15;
    private static final int TAKE = 24;
    private static final int SERVER = 25;
    private static final int CONFIRM = 10;

    private static WaystoneRecord place(GameTestHelper helper, ServerPlayer owner, String name, AccessMode mode) {
        helper.setBlock(WAYSTONE.below(), Blocks.STONE);
        helper.setBlock(WAYSTONE, Fixtures.WAYSTONE_BLOCK);
        return Fixtures.add(helper, owner.getUUID(), name, WAYSTONE, mode);
    }

    private static void breakIt(GameTestHelper helper) {
        helper.setBlock(WAYSTONE, Blocks.AIR);
    }

    private static boolean hasNoMenu(ServerPlayer player) {
        return player.containerMenu == player.inventoryMenu;
    }

    @GameTest
    public void aFormerOwnerChangesNothing(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer thief = helper.makeMockServerPlayerInLevel();
        for (int button : new int[]{SHOW_NAME, ICON, ACCESS, PLAYERS}) {
            WaystoneRecord waystone = place(helper, owner, "Mine", PRIVATE);
            SimpleGui settings = openSettings(owner, waystone);
            waystone.setOwner(thief);
            List<String> messages = Fixtures.overlayMessages(owner, () -> click(settings, button));
            helper.assertValueEqual(messages, List.of("error.menhir.not_owner"), "messages for " + button);
            helper.assertTrue(hasNoMenu(owner), "Still open after " + button);
            helper.assertFalse(waystone.isNameShown(), "Name shown");
            helper.assertValueEqual(waystone.getAccessSettings().getMode(), PRIVATE, "mode");
        }

        WaystoneRecord waystone = place(helper, owner, "Mine", PRIVATE);
        click(openSettings(owner, waystone), PLAYERS);
        SimpleGui players = openGui(owner);
        waystone.setOwner(thief);
        List<NameAndId> guests = waystone.getAccessSettings().getInvited();
        click(players, 0);
        helper.assertValueEqual(waystone.getAccessSettings().getInvited(), guests, "guests");
        helper.assertTrue(hasNoMenu(owner), "Players still open");

        // One of the choices, the head of the owner, and an item they carry
        waystone.setIcon(Items.COMPASS);
        owner.getInventory().setItem(0, new ItemStack(Items.DIRT));
        List<Consumer<SimpleGui>> choices = List.of(icons -> click(icons, 0), icons -> click(icons, 44),
                icons -> icons.onAnyClick(icons.getSize() + 27, ClickType.MOUSE_LEFT, ContainerInput.PICKUP));
        for (Consumer<SimpleGui> choice : choices) {
            waystone.setOwner(owner);
            click(openSettings(owner, waystone), ICON);
            SimpleGui icons = openGui(owner);
            waystone.setOwner(thief);
            choice.accept(icons);
            helper.assertValueEqual(waystone.getIcon(), Items.COMPASS, "icon");
            helper.assertTrue(hasNoMenu(owner), "Icons still open");
        }

        waystone.setOwner(owner);
        SimpleGui list = new JavaViewerGui(owner, waystone);
        waystone.setOwner(thief);
        click(list, SETTINGS);
        helper.assertTrue(hasNoMenu(owner), "Settings opened from an old list");
        helper.succeed();
    }

    @GameTest
    public void theSettingsOfABrokenWaystoneClose(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        SimpleGui settings = openSettings(owner, place(helper, owner, "Mine", DISCOVER));
        breakIt(helper);
        List<String> messages = Fixtures.overlayMessages(owner, () -> click(settings, ACCESS));
        helper.assertValueEqual(messages, List.of("error.menhir.invalid_waystone"), "messages");
        helper.assertTrue(hasNoMenu(owner), "Still open");
        helper.assertTrue(storage.getWaystones().isEmpty(), "Came back");
        helper.succeed();
    }

    @GameTest
    public void aFormerOperatorTakesNothing(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer operator = helper.makeMockServerPlayerInLevel();
        WaystoneRecord waystone = place(helper, owner, "Mine", DISCOVER);
        for (int button : new int[]{TAKE, SERVER}) {
            SimpleGui[] settings = new SimpleGui[1];
            Fixtures.asOperator(operator, () -> settings[0] = openSettings(operator, waystone));
            click(settings[0], button);
            helper.assertTrue(waystone.isOwner(owner), "Taken");
            helper.assertFalse(waystone.getAccessSettings().isServerOwned(), "Given to the server");
        }
        // The owner of a waystone who was an operator keeps the other settings
        SimpleGui[] own = new SimpleGui[1];
        Fixtures.asOperator(owner, () -> own[0] = openSettings(owner, waystone));
        click(own[0], SERVER);
        helper.assertFalse(waystone.getAccessSettings().isServerOwned(), "Given to the server by its owner");
        helper.succeed();
    }

    @GameTest
    public void anOldListDoesNotReachANewWaystone(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer visitor = helper.makeMockServerPlayerInLevel();
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        for (AccessMode mode : values()) {
            WaystoneRecord old = place(helper, owner, "Old", mode);
            old.getAccessSettings().setInvited(visitor.nameAndId(), true);
            Fixtures.discover(visitor, old);
            breakIt(helper);
            Vec3 start = visitor.position();
            List<String> messages = Fixtures.overlayMessages(visitor, () -> Teleporter.travel(visitor, old));
            helper.assertValueEqual(messages, List.of("error.menhir.invalid_waystone"), "broken, " + mode);

            place(helper, owner, "New", PRIVATE);
            messages = Fixtures.overlayMessages(visitor, () -> Teleporter.travel(visitor, old));
            helper.assertValueEqual(messages, List.of("error.menhir.invalid_waystone"), "replaced, " + mode);
            helper.assertTrue(visitor.position().equals(start), "Went to the waystone of somebody else");
            breakIt(helper);
        }
        helper.succeed();
    }

    // The star would wait for the next waystone at this place
    @GameTest
    public void aBrokenWaystoneGetsNoStar(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer visitor = helper.makeMockServerPlayerInLevel();
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        WaystoneRecord old = place(helper, owner, "Old", PUBLIC);
        SimpleGui list = new JavaViewerGui(visitor, null);
        breakIt(helper);
        click(list, 0, ClickType.MOUSE_RIGHT);
        helper.assertFalse(WaystoneStorage.getPlayerState(visitor).isFavorite(old.getHash()), "Star kept");
        helper.assertTrue(
                list.getGuiElement(0) == null
                        || names(helper, visitor, list).stream().noneMatch(name -> name.contains("Old")),
                "Still listed");
        helper.succeed();
    }

    // Its owner forgot it because others had it
    @GameTest
    public void aWaystoneStaysInOneListAtLeast(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer friend = helper.makeMockServerPlayerInLevel();
        WaystoneRecord waystone = place(helper, owner, "Mine", DISCOVER);
        AccessSettings access = waystone.getAccessSettings();
        Fixtures.discover(friend, waystone);
        waystone.forget(owner);
        helper.assertTrue(storage.getAccessibleWaystones(owner, null).isEmpty(), "Not forgotten");
        waystone.forget(friend);
        helper.assertValueEqual(storage.getAccessibleWaystones(owner, null), List.of(waystone), "after the friend");

        access.setMode(PRIVATE);
        access.setInvited(friend.nameAndId(), true);
        waystone.forget(owner);
        helper.assertTrue(storage.getAccessibleWaystones(owner, null).isEmpty(), "Not forgotten");
        access.setInvited(friend.nameAndId(), false);
        helper.assertValueEqual(storage.getAccessibleWaystones(owner, null), List.of(waystone), "after the guest");
        helper.succeed();
    }

    private static void forgetInTheMenu(GameTestHelper helper, ServerPlayer player) {
        click(new JavaViewerGui(player, null), 0, ClickType.MOUSE_RIGHT_SHIFT);
        click(openGui(player), CONFIRM);
        helper.assertTrue(WaystoneStorage.getServerState(player).getAccessibleWaystones(player, null).isEmpty(),
                "Still listed");
    }

    @GameTest
    public void guestsMayForgetWhatOthersHave(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer friend = Fixtures.survivor(helper);
        WaystoneRecord waystone = place(helper, owner, "Mine", PRIVATE);
        waystone.getAccessSettings().setInvited(friend.nameAndId(), true);

        forgetInTheMenu(helper, friend);
        helper.assertTrue(waystone.canPlayerOpen(friend) && waystone.canPlayerBreak(friend), "No longer a guest");
        helper.assertFalse(waystone.canPlayerForget(friend), "Forgets twice");
        helper.assertValueEqual(storage.getAccessibleWaystones(owner, null), List.of(waystone), "of the owner");
        helper.assertFalse(waystone.canPlayerForget(owner), "The owner is now the last one");

        helper.useBlock(WAYSTONE, friend);
        helper.assertValueEqual(storage.getAccessibleWaystones(friend, null), List.of(waystone), "touched");
        helper.succeed();
    }

    // They have to break it
    @GameTest
    public void theLastGuestDoesNotForget(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer friend = Fixtures.survivor(helper);
        ServerPlayer other = Fixtures.survivor(helper);
        WaystoneRecord waystone = place(helper, owner, "Mine", PRIVATE);
        AccessSettings access = waystone.getAccessSettings();
        access.setInvited(friend.nameAndId(), true);
        forgetInTheMenu(helper, owner);
        helper.assertFalse(waystone.canPlayerForget(friend), "The last one forgets");
        waystone.forget(friend);
        helper.assertValueEqual(storage.getAccessibleWaystones(friend, null), List.of(waystone), "of the friend");
        helper.assertTrue(waystone.canPlayerBreak(friend), "Cannot get rid of it");

        access.setInvited(other.nameAndId(), true);
        forgetInTheMenu(helper, friend);
        helper.assertFalse(waystone.canPlayerForget(other), "The other one is now the last one");
        access.setInvited(other.nameAndId(), false);
        helper.assertValueEqual(storage.getAccessibleWaystones(owner, null), List.of(waystone), "back to the owner");
        helper.succeed();
    }

    @GameTest
    public void whatAGuestForgotFollowsTheAccess(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer friend = Fixtures.survivor(helper);
        WaystoneRecord waystone = place(helper, owner, "Mine", PRIVATE);
        AccessSettings access = waystone.getAccessSettings();
        access.setInvited(friend.nameAndId(), true);
        Fixtures.discover(friend, waystone);
        forgetInTheMenu(helper, friend);

        access.setMode(DISCOVER);
        helper.assertTrue(storage.getAccessibleWaystones(friend, null).isEmpty(), "Found again without touching it");
        access.setMode(PUBLIC);
        helper.assertValueEqual(storage.getAccessibleWaystones(friend, null), List.of(waystone), "public");
        access.setMode(PRIVATE);
        helper.assertTrue(storage.getAccessibleWaystones(friend, null).isEmpty(), "Back without touching it");

        // Invited again: the button of the friend, twice
        click(openSettings(owner, waystone), PLAYERS);
        SimpleGui players = openGui(owner);
        click(players, 0);
        helper.assertFalse(access.isInvited(friend.getUUID()), "Still a guest");
        click(players, 0);
        helper.assertValueEqual(storage.getAccessibleWaystones(friend, null), List.of(waystone), "invited again");
        helper.succeed();
    }

    // Whoever picks it up starts again
    @GameTest
    public void aBrokenWaystoneFallsAsANewOne(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer guest = Fixtures.survivor(helper);
        WaystoneRecord waystone = place(helper, owner, "My base", PRIVATE);
        waystone.getAccessSettings().setInvited(guest.nameAndId(), true);
        guest.gameMode.destroyBlock(helper.absolutePos(WAYSTONE));
        helper.assertTrue(storage.getWaystones().isEmpty(), "Not broken");

        List<ItemStack> fallen = helper.getEntities(EntityTypes.ITEM).stream().map(ItemEntity::getItem).toList();
        helper.assertValueEqual(fallen.size(), 1, "stacks on the ground");
        helper.assertTrue(ItemStack.matches(fallen.getFirst(), new ItemStack(Fixtures.WAYSTONE_BLOCK)),
                "Not a new one: " + fallen.getFirst().getComponentsPatch());
        helper.succeed();
    }

    @GameTest
    public void aNewOwnerHasItInTheirList(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer operator = Fixtures.survivor(helper);
        WaystoneRecord waystone = place(helper, helper.makeMockServerPlayerInLevel(), "Mine", PRIVATE);
        waystone.getAccessSettings().setInvited(operator.nameAndId(), true);
        forgetInTheMenu(helper, operator);
        waystone.setOwner(operator);
        helper.assertValueEqual(storage.getAccessibleWaystones(operator, null), List.of(waystone), "waystones");
        helper.succeed();
    }

    @GameTest
    public void forgettingIsCheckedAgain(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer friend = helper.makeMockServerPlayerInLevel();
        WaystoneRecord waystone = place(helper, owner, "Mine", DISCOVER);
        Fixtures.discover(friend, waystone);
        PlayerData data = WaystoneStorage.getPlayerState(friend);
        data.setFavorite(waystone.getHash(), true);
        click(new JavaViewerGui(friend, null), 0, ClickType.MOUSE_RIGHT_SHIFT);
        waystone.getAccessSettings().setMode(PUBLIC);
        click(openGui(friend), CONFIRM);
        helper.assertTrue(data.isFavorite(waystone.getHash()) && data.hasDiscovered(waystone.getHash()),
                "Forgot a waystone which stays in the list");
        helper.assertTrue(openGui(friend) instanceof JavaViewerGui, "Not back in the list");
        helper.succeed();
    }

    // After a crash, a record may have lost its block
    @GameTest
    public void aNewWaystoneStartsWithoutThePast(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer visitor = helper.makeMockServerPlayerInLevel();
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        WaystoneRecord lost = Fixtures.add(helper, Fixtures.OWNER, "Lost", WAYSTONE, DISCOVER);
        Fixtures.discover(visitor, lost);
        storage.createWaystone(helper.absolutePos(WAYSTONE), helper.getLevel(), owner);
        helper.assertTrue(storage.getAccessibleWaystones(visitor, null).isEmpty(), "Found without touching it");
        helper.assertValueEqual(storage.getAccessibleWaystones(owner, null).size(), 1, "waystones of the owner");
        helper.succeed();
    }

    // One click of an operator would lock them out of their own base
    @GameTest
    public void theFormerOwnerBecomesAGuest(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer owner = Fixtures.survivor(helper);
        ServerPlayer operator = helper.makeMockServerPlayerInLevel();
        WaystoneRecord waystone = place(helper, owner, "Mine", PRIVATE);
        waystone.getAccessSettings().setInvited(operator.nameAndId(), true);
        NameAndId formerOwner = new NameAndId(owner.getUUID(), waystone.getOwnerName());

        Fixtures.asOperator(operator, () -> click(openSettings(operator, waystone), TAKE));
        helper.assertTrue(waystone.isOwner(operator), "Not taken");
        helper.assertValueEqual(waystone.getAccessSettings().getInvited(), List.of(formerOwner), "guests");
        helper.assertTrue(waystone.canPlayerAccess(owner) && waystone.canPlayerBreak(owner), "Locked out");
        helper.assertFalse(waystone.canPlayerEdit(owner), "Still changes it");

        waystone.setOwner(operator);
        helper.assertValueEqual(waystone.getAccessSettings().getInvited(), List.of(formerOwner), "taken twice");
        helper.succeed();
    }

    @GameTest
    public void theOwnerMayChangeTheirName(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer visitor = Fixtures.survivor(helper);
        // Recorded as "Owner"
        WaystoneRecord waystone = place(helper, owner, "Mine", DISCOVER);
        helper.useBlock(WAYSTONE, visitor);
        helper.assertValueEqual(waystone.getOwnerName(), "Owner", "name after a visitor");
        storage.setDirty(false);
        helper.useBlock(WAYSTONE, owner);
        helper.assertValueEqual(waystone.getOwnerName(), owner.getGameProfile().name(), "name after the owner");
        helper.assertTrue(storage.isDirty(), "Not saved");
        helper.succeed();
    }

    // Its first visitor would get it, and could keep it
    @GameTest
    public void nothingIsPlacedOverTheLimit(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = Fixtures.survivor(helper);
        helper.setBlock(WAYSTONE.below(), Blocks.STONE);
        Vec3 near = Vec3.atBottomCenterOf(helper.absolutePos(WAYSTONE.south(2)));
        player.teleportTo(near.x, near.y, near.z);
        Fixtures.add(helper, player.getUUID(), "First", WAYSTONE.above(8), DISCOVER);
        ItemStack stack = Fixtures.WAYSTONE_BLOCK.asItem().getDefaultInstance();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos ground = helper.absolutePos(WAYSTONE.below());
        Runnable use = () -> stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false)));

        Fixtures.configured(config -> config.waystoneLimit = 1, use);
        helper.assertBlockPresent(Blocks.AIR, WAYSTONE);
        helper.assertValueEqual(stack.getCount(), 1, "items");
        use.run();
        helper.assertTrue(helper.getBlockState(WAYSTONE).getBlock() instanceof WaystoneBlock, "Not placed");
        helper.assertValueEqual(storage.getWaystones().size(), 2, "waystones");
        helper.succeed();
    }

    // The game makes this platform again for each arrival, over anything which is there
    @GameTest
    public void nothingIsPlacedOnTheArrivalOfTheEnd(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = Fixtures.survivor(helper);
        ServerLevel end = Objects.requireNonNull(helper.getLevel().getServer().getLevel(Level.END));
        BlockPos middle = ServerLevel.END_SPAWN_POINT.below();
        for (BlockPos inside : List.of(middle, middle.offset(2, 2, -2), middle.offset(-2, -2, 2)))
            helper.assertValueEqual(placementMessages(player, end, inside), List.of("error.menhir.end_platform"),
                    "messages at " + inside);
        for (BlockPos outside : List.of(middle.east(3), middle.north(3), middle.above(3), middle.below(3)))
            helper.assertValueEqual(placementMessages(player, end, outside), List.of(), "messages at " + outside);
        helper.assertValueEqual(placementMessages(player, helper.getLevel(), middle), List.of(), "Overworld");
        helper.succeed();
    }

    private static List<String> placementMessages(ServerPlayer player, ServerLevel level, BlockPos pos) {
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, true);
        ItemStack stack = Fixtures.WAYSTONE_BLOCK.asItem().getDefaultInstance();
        return Fixtures.overlayMessages(player, () -> Fixtures.WAYSTONE_BLOCK
                .getStateForPlacement(new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, hit) {
                }));
    }

    @GameTest
    public void thePillarIsNotTouchedFromAfar(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = Fixtures.survivor(helper);
        WaystoneRecord waystone = place(helper, Fixtures.survivor(helper), "Mine", DISCOVER);
        PillarHitbox pillar = new PillarHitbox(waystone.getPos());
        for (int distance : new int[]{12, 3}) {
            Vec3 place = Vec3.atBottomCenterOf(waystone.getPos().south(distance));
            player.teleportTo(place.x, place.y, place.z);
            pillar.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO, false);
            helper.assertValueEqual(waystone.canPlayerAccess(player), distance == 3, "found from " + distance);
        }
        helper.succeed();
    }

    // They see those of others with their own command
    @GameTest
    public void operatorsDoNotDiscoverPrivateOnes(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = Fixtures.survivor(helper);
        WaystoneRecord waystone = place(helper, Fixtures.survivor(helper), "Mine", PRIVATE);
        Fixtures.asOperator(player, () -> {
            helper.assertFalse(discovers(helper, player), "Told for a private one");
            waystone.getAccessSettings().setMode(DISCOVER);
            WaystoneStorage.getPlayerState(player).forget(waystone.getHash());
            helper.assertTrue(discovers(helper, player), "Not told");
        });
        helper.succeed();
    }

    private static boolean discovers(GameTestHelper helper, ServerPlayer player) {
        return Fixtures.sent(player, () -> WaystoneBlock.open(player, helper.absolutePos(WAYSTONE))).stream()
                .anyMatch(packet -> packet instanceof ClientboundSystemChatPacket chat && !chat.overlay());
    }

    @GameTest
    public void spectatorsOwnNothing(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = Fixtures.survivor(helper);
        helper.setBlock(WAYSTONE, Fixtures.WAYSTONE_BLOCK);
        player.setGameMode(GameType.SPECTATOR);
        WaystoneBlock.open(player, helper.absolutePos(WAYSTONE));
        helper.assertTrue(storage.getWaystones().isEmpty(), "Claimed by a spectator");
        helper.assertTrue(hasNoMenu(player), "Opened by a spectator");
        helper.succeed();
    }

    @GameTest
    public void theOwnerDoesNotEditTheOnesOfTheServer(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        WaystoneRecord waystone = place(helper, owner, "Spawn", DISCOVER);
        waystone.getAccessSettings().setServerOwned(true);
        helper.assertFalse(waystone.canPlayerEdit(owner), "Edited by a player");
        Fixtures.asOperator(owner, () -> helper.assertTrue(waystone.canPlayerEdit(owner), "Refused to an operator"));
        helper.succeed();
    }

    private static void hit(GameTestHelper helper, ServerPlayer player) {
        player.gameMode.handleBlockBreakAction(helper.absolutePos(WAYSTONE), Action.START_DESTROY_BLOCK, Direction.UP,
                helper.getLevel().getMaxY(), 0);
    }

    @GameTest
    public void aRefusedPlayerDoesNotHideTheCracks(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer owner = Fixtures.survivor(helper);
        ServerPlayer stranger = Fixtures.survivor(helper);
        place(helper, owner, "Mine", DISCOVER);
        for (ServerPlayer player : List.of(owner, stranger)) {
            Vec3 near = Vec3.atBottomCenterOf(helper.absolutePos(WAYSTONE.south(2)));
            player.teleportTo(near.x, near.y, near.z);
            hit(helper, player);
        }
        for (int tick = 0; tick < 30; tick++) {
            owner.gameMode.tick();
            stranger.gameMode.tick();
        }
        WaystoneBlockEntity block = helper.getBlockEntity(WAYSTONE, WaystoneBlockEntity.class);
        helper.assertTrue(block.getModel().getCracks().stream()
                .noneMatch(side -> side.getText().toString().equals(Component.empty().toString())), "Cracks hidden");
        helper.succeed();
    }

    // Like obsidian for the dragon, like bedrock for the wither: they would take it from its owner
    @GameTest
    public void bossesSpareTheWaystones(GameTestHelper helper) {
        for (WaystoneBlock block : ModBlocks.WAYSTONES) {
            helper.assertTrue(block.defaultBlockState().is(BlockTags.DRAGON_IMMUNE), "Dragon");
            helper.assertTrue(block.defaultBlockState().is(BlockTags.WITHER_IMMUNE), "Wither");
        }
        helper.succeed();
    }
}

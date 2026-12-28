/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import static io.github.quentingimenez.menhir.storage.AccessMode.*;

import io.github.quentingimenez.menhir.gui.ViewerUtil;
import io.github.quentingimenez.menhir.gui.compat.BedrockViewerGui;
import io.github.quentingimenez.menhir.storage.WaystoneRecord;
import io.github.quentingimenez.menhir.storage.WaystoneStorage;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.phys.Vec3;
import org.geysermc.cumulus.component.ButtonComponent;
import org.geysermc.cumulus.component.Component;
import org.geysermc.cumulus.component.DropdownComponent;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.cumulus.form.Form;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.cumulus.form.impl.FormDefinition;
import org.geysermc.cumulus.form.impl.FormDefinitions;
import org.jetbrains.annotations.Nullable;

/**
 * The windows of the Bedrock players. The answers only hold positions: a field
 * that moves would change another setting.
 */
public class BedrockGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(3, 2, 3);

    /** The windows sent to a player, and their answers. */
    private static final class Screen {
        private final List<Form> sent = new ArrayList<>();

        static Screen open(ServerPlayer player, @Nullable WaystoneRecord waystone) {
            Screen screen = new Screen();
            BedrockViewerGui.openGui(player, waystone, screen.sent::add);
            return screen;
        }

        SimpleForm buttons() {
            return (SimpleForm) sent.getLast();
        }

        CustomForm fields() {
            return (CustomForm) sent.getLast();
        }

        List<String> labels() {
            return buttons().buttons().stream().map(ButtonComponent::text).map(text -> text.split("\n")[0]).toList();
        }

        void press(String label) {
            answer(String.valueOf(labels().indexOf(label)));
        }

        // The same text as the one sent by the game
        void answer(String json) {
            Form form = sent.getLast();
            FormDefinition<Form, ?, ?> definition = FormDefinitions.instance().definitionFor(form);
            try {
                definition.handleFormResponse(form, json);
            } catch (Exception exception) {
                throw new IllegalStateException(exception);
            }
        }
    }

    @GameTest
    public void everyPlayerGetsTheWindowsOfTheirGame(GameTestHelper helper) {
        ServerPlayer java = Fixtures.survivor(helper);
        ServerPlayer bedrock = Fixtures.survivor(helper);
        List<Form> windows = BedrockPlayers.add(bedrock.getUUID());

        ViewerUtil.openGui(java, null);
        ViewerUtil.openGui(bedrock, null);
        helper.assertTrue(java.containerMenu != java.inventoryMenu, "No menu on Java");
        helper.assertTrue(bedrock.containerMenu == bedrock.inventoryMenu, "Java menu on Bedrock");
        helper.assertValueEqual(windows.size(), 1, "windows on Bedrock");
        helper.succeed();
    }

    @GameTest
    public void everyButtonDoesWhatItSays(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE.above(9), DISCOVER);
        Fixtures.add(helper, Fixtures.OWNER, "A", WAYSTONE.above(12), PUBLIC);
        Fixtures.add(helper, Fixtures.OWNER, "B", WAYSTONE, PUBLIC);
        helper.setBlock(WAYSTONE, Fixtures.WAYSTONE_BLOCK);

        Screen screen = Screen.open(player, mine);
        helper.assertValueEqual(screen.buttons().title(), "Mine", "title");
        helper.assertValueEqual(screen.labels(),
                List.of("A", "B", "Settings", "Forget Waystones", "Search for a waystone"), "buttons");
        screen.press("B");
        helper.assertTrue(player.position().closerThan(Vec3.atCenterOf(helper.absolutePos(WAYSTONE)), 3), "Stayed");
        helper.assertValueEqual(screen.sent.size(), 1, "windows");

        screen.press("Settings");
        helper.assertValueEqual(screen.fields().title(), "Mine - Settings", "title");
        helper.assertValueEqual(screen.sent.size(), 2, "windows");
        helper.succeed();
    }

    @GameTest
    public void theListTellsWhichWayToGo(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 here = Vec3.atBottomCenterOf(helper.absolutePos(WAYSTONE));
        player.teleportTo(here.x, here.y, here.z);
        Fixtures.add(helper, Fixtures.OWNER, "A", WAYSTONE.north(20).west(20), PUBLIC);
        helper.assertValueEqual(Screen.open(player, null).buttons().buttons().getFirst().text(),
                "A\nOverworld, 28 blocks north-west", "button");
        Fixtures.speak(player, "fr_fr");
        helper.assertValueEqual(Screen.open(player, null).buttons().buttons().getFirst().text(),
                "A\nOverworld, à 28 blocs au nord-ouest", "button in French");
        helper.succeed();
    }

    @GameTest
    public void theSettingsAreForTheOwner(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord theirs = Fixtures.add(helper, Fixtures.OWNER, "Theirs", WAYSTONE, PUBLIC);
        Screen screen = Screen.open(player, theirs);
        helper.assertValueEqual(screen.labels(), List.of("Forget Waystones"), "buttons");
        screen.press("Forget Waystones");
        helper.assertValueEqual(screen.labels(), List.of("Back"), "buttons");

        screen = Screen.open(player, null);
        helper.assertValueEqual(screen.buttons().title(), "Waystones", "title");
        helper.assertValueEqual(screen.labels(), List.of("Theirs", "Forget Waystones"), "buttons");
        helper.succeed();
    }

    @GameTest
    public void forgettingGoesBackToTheList(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (String name : List.of("A", "B", "C"))
            Fixtures.discover(player, Fixtures.add(helper, Fixtures.OWNER, name, WAYSTONE.above(name.charAt(0)),
                    name.equals("A") ? PUBLIC : DISCOVER));

        Screen screen = Screen.open(player, null);
        screen.press("Forget Waystones");
        helper.assertValueEqual(screen.labels(), List.of("B", "C", "Back"), "buttons");
        screen.press("Back");
        helper.assertValueEqual(screen.labels(), List.of("A", "B", "C", "Forget Waystones", "Search for a waystone"),
                "buttons");
        screen.press("Forget Waystones");
        storage.setDirty(false);
        screen.press("B");
        helper.assertTrue(storage.isDirty(), "Not saved");
        helper.assertValueEqual(screen.labels(), List.of("A", "C", "Forget Waystones", "Search for a waystone"),
                "buttons");
        helper.succeed();
    }

    @GameTest
    public void ownersMayForgetToo(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Fixtures.add(helper, player.getUUID(), "Alone", WAYSTONE, DISCOVER);
        Fixtures.add(helper, player.getUUID(), "Shared", WAYSTONE.above(), PUBLIC);
        Screen screen = Screen.open(player, null);
        screen.press("Forget Waystones");
        helper.assertValueEqual(screen.labels(), List.of("Shared", "Back"), "buttons");
        helper.assertValueEqual(screen.buttons().content(), "Touch it again to get it back", "explanation");
        screen.press("Shared");
        helper.assertValueEqual(screen.labels(), List.of("Alone", "Forget Waystones"), "buttons");
        helper.succeed();
    }

    @GameTest
    public void aNameIsEnoughToFindAWaystone(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Fixtures.add(helper, Fixtures.OWNER, "Aéroport", WAYSTONE.above(9), PUBLIC);
        Fixtures.add(helper, Fixtures.OWNER, "Mine", WAYSTONE.above(12), PUBLIC);
        Fixtures.add(helper, Fixtures.OWNER, "Port du nord", WAYSTONE, PUBLIC);
        Fixtures.add(helper, Fixtures.OWNER, "Secret port", WAYSTONE.above(15), PRIVATE);
        helper.setBlock(WAYSTONE, Fixtures.WAYSTONE_BLOCK);

        Screen screen = Screen.open(player, null);
        screen.press("Search for a waystone");
        helper.assertValueEqual(screen.fields().title(), "Search", "title");
        helper.assertValueEqual(fields(screen), List.of("Type part of its name"), "fields");
        screen.answer("[\"PORT\"]");
        helper.assertValueEqual(screen.labels(), List.of("Aéroport", "Port du nord", "Back"), "results");
        helper.assertValueEqual(screen.buttons().content(), "", "explanation");
        screen.press("Port du nord");
        helper.assertTrue(player.position().closerThan(Vec3.atCenterOf(helper.absolutePos(WAYSTONE)), 3), "Stayed");

        screen = Screen.open(player, null);
        screen.press("Search for a waystone");
        screen.answer("[\"castle\"]");
        helper.assertValueEqual(screen.labels(), List.of("Back"), "no result");
        helper.assertValueEqual(screen.buttons().content(), "No waystone found", "explanation");
        screen.press("Back");
        helper.assertValueEqual(screen.labels(),
                List.of("Aéroport", "Mine", "Port du nord", "Forget Waystones", "Search for a waystone"), "list");
        screen.press("Search for a waystone");
        int windows = screen.sent.size();
        screen.answer("null");
        helper.assertValueEqual(screen.sent.size(), windows, "windows after closing");
        screen.answer("[null]");
        helper.assertValueEqual(screen.sent.size(), windows, "windows after an answer without a text");
        helper.succeed();
    }

    private static List<String> fields(Screen screen) {
        return screen.fields().content().stream().map(Component::text).map(text -> text.split("\n")[0]).toList();
    }

    private static Screen openSettings(ServerPlayer player, WaystoneRecord waystone) {
        Screen screen = Screen.open(player, waystone);
        screen.press("Settings");
        return screen;
    }

    @GameTest
    public void theSettingsAreReadInTheSameOrder(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        NameAndId bob = new NameAndId(Fixtures.OWNER, "Bob");
        NameAndId zoe = new NameAndId(new UUID(0, 1), "Zoe");
        mine.getAccessSettings().setInvited(zoe, true);
        mine.getAccessSettings().setInvited(bob, true);

        Screen screen = openSettings(player, mine);
        helper.assertValueEqual(fields(screen), List.of("Waystone Name", "Access", "Name above the waystone",
                "If private, allow Bob", "If private, allow Zoe"), "fields");
        DropdownComponent access = (DropdownComponent) screen.fields().content().get(1);
        helper.assertValueEqual(access.options().size(), 3, "choices");
        helper.assertValueEqual(access.defaultOption(), 0, "current choice");

        storage.setDirty(false);
        screen.answer("[\" My \u00a7base \", 2, true, false, true]");
        helper.assertTrue(storage.isDirty(), "Not saved");
        helper.assertValueEqual(mine.getWaystoneName(), "My base", "name");
        helper.assertValueEqual(mine.getAccessSettings().getMode(), PRIVATE, "access");
        helper.assertTrue(mine.isNameShown(), "Name above not shown");
        helper.assertValueEqual(mine.getAccessSettings().getInvited(), List.of(zoe), "guests");
        helper.assertFalse(mine.getAccessSettings().isServerOwned(), "Given to the server");

        openSettings(player, mine).answer("[\"  \", 1, false, true]");
        helper.assertValueEqual(mine.getWaystoneName(), "My base", "name after an empty one");
        helper.assertValueEqual(mine.getAccessSettings().getMode(), PUBLIC, "access");
        helper.succeed();
    }

    // Somebody else may have changed them since the window was opened
    @GameTest
    public void anAnswerOnlyChangesWhatWasTouched(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        NameAndId bob = new NameAndId(Fixtures.OWNER, "Bob");
        NameAndId zoe = new NameAndId(new UUID(0, 1), "Zoe");
        mine.getAccessSettings().setInvited(zoe, true);
        mine.getAccessSettings().setInvited(bob, true);

        Screen screen = openSettings(player, mine);
        mine.setWaystoneName("Renamed");
        mine.getAccessSettings().setMode(PRIVATE);
        mine.getAccessSettings().setInvited(bob, false);
        screen.answer("[\"Mine\", 0, true, true, false]");
        helper.assertValueEqual(mine.getWaystoneName(), "Renamed", "name");
        helper.assertValueEqual(mine.getAccessSettings().getMode(), PRIVATE, "access");
        helper.assertTrue(mine.isNameShown(), "Name above not shown");
        helper.assertTrue(mine.getAccessSettings().getInvited().isEmpty(), "Guests: only Zoe was removed here");
        helper.succeed();
    }

    @GameTest
    public void guestsForgetAndAreInvitedAgain(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer guest = Fixtures.survivor(helper);
        WaystoneRecord mine = Fixtures.add(helper, owner.getUUID(), "Mine", WAYSTONE, PRIVATE);
        mine.getAccessSettings().setInvited(guest.nameAndId(), true);
        Screen screen = Screen.open(guest, null);
        screen.press("Forget Waystones");
        screen.press("Mine");
        helper.assertValueEqual(screen.labels(), List.of("Forget Waystones"), "buttons");

        mine.getAccessSettings().setInvited(guest.nameAndId(), false);
        mine.getAccessSettings().setMode(DISCOVER);
        openSettings(owner, mine).answer("[\"Mine\", 0, false, true]");
        mine.getAccessSettings().setMode(PRIVATE);
        helper.assertValueEqual(storage.getAccessibleWaystones(guest, null), List.of(mine), "invited again");
        helper.succeed();
    }

    @GameTest
    public void aFormerOwnerChangesNothing(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, PRIVATE);
        Screen list = Screen.open(player, mine);
        Screen settings = openSettings(player, mine);
        mine.setOwner(helper.makeMockServerPlayerInLevel());
        List<String> messages = Fixtures.overlayMessages(player, () -> settings.answer("[\"Stolen\", 1, true]"));
        helper.assertValueEqual(messages, List.of("error.menhir.not_owner"), "messages");
        helper.assertValueEqual(mine.getWaystoneName(), "Mine", "name");
        helper.assertValueEqual(mine.getAccessSettings().getMode(), PRIVATE, "access");
        list.press("Settings");
        helper.assertValueEqual(list.sent.size(), 1, "windows from an old list");
        helper.succeed();
    }

    @GameTest
    public void aFormerOperatorGivesNothingToTheServer(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        Screen[] screen = new Screen[1];
        Fixtures.asOperator(player, () -> screen[0] = openSettings(player, mine));
        screen[0].answer("[\"Still mine\", 0, false, true]");
        helper.assertFalse(mine.getAccessSettings().isServerOwned(), "Given to the server");
        helper.assertValueEqual(mine.getWaystoneName(), "Still mine", "name");
        helper.succeed();
    }

    @GameTest
    public void operatorsHaveOneMoreSetting(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        NameAndId bob = new NameAndId(Fixtures.OWNER, "Bob");
        mine.getAccessSettings().setInvited(bob, true);
        Fixtures.asOperator(player, () -> {
            Screen screen = openSettings(player, mine);
            helper.assertValueEqual(fields(screen), List.of("Waystone Name", "Access", "Name above the waystone",
                    "Server waystone", "If private, allow Bob"), "fields");
            screen.answer("[\"Mine\", 0, false, true, false]");
        });
        helper.assertTrue(mine.getAccessSettings().isServerOwned(), "Not given to the server");
        helper.assertTrue(mine.getAccessSettings().getInvited().isEmpty(), "Guest not removed");
        helper.succeed();
    }

    @GameTest
    public void theAccessTellsWhoMayBreak(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        helper.assertValueEqual(openSettings(player, mine).fields().content().get(1).text(), """
                Access
                To discover - Only the owner can break it
                Public - Anyone can break it
                Private - You and these players can break it""", "explanation");
        mine.getAccessSettings().setServerOwned(true);
        Fixtures.asOperator(player,
                () -> helper.assertValueEqual(openSettings(player, mine).fields().content().get(1).text(),
                        "Access\nOpen to everyone, players cannot break it", "explanation for the server"));
        helper.succeed();
    }

    @GameTest
    public void closingAWindowChangesNothing(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord mine = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, DISCOVER);
        Screen screen = openSettings(player, mine);
        screen.answer("null");
        helper.assertValueEqual(mine.getWaystoneName(), "Mine", "name");
        helper.assertValueEqual(screen.sent.size(), 2, "windows");
        helper.succeed();
    }
}

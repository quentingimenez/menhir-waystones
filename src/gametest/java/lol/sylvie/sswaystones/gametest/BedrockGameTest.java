/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import static lol.sylvie.sswaystones.storage.AccessMode.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import lol.sylvie.sswaystones.gui.ViewerUtil;
import lol.sylvie.sswaystones.gui.compat.BedrockViewerGui;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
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
        helper.assertValueEqual(screen.labels(), List.of("A", "B", "Settings", "Forget Waystones"), "buttons");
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
        helper.assertValueEqual(screen.labels(), List.of("A", "B", "C", "Forget Waystones"), "buttons");
        screen.press("Forget Waystones");
        storage.setDirty(false);
        screen.press("B");
        helper.assertTrue(storage.isDirty(), "Not saved");
        helper.assertValueEqual(screen.labels(), List.of("A", "C", "Forget Waystones"), "buttons");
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
        helper.assertValueEqual(openSettings(player, mine).fields().content().get(1).text(),
                "Access\nOpen to everyone, players cannot break it", "explanation for the server");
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

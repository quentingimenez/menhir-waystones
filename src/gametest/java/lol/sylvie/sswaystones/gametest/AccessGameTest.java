/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import static lol.sylvie.sswaystones.storage.AccessMode.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import lol.sylvie.sswaystones.storage.AccessMode;
import lol.sylvie.sswaystones.storage.AccessSettings;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import lol.sylvie.sswaystones.teleport.Teleporter;
import lol.sylvie.sswaystones.util.NameGenerator;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class AccessGameTest {
    private static final BlockPos WAYSTONE = new BlockPos(3, 2, 3);

    @GameTest
    public void discoveredWaystoneIsListed(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Found", WAYSTONE, DISCOVER);
        helper.setBlock(WAYSTONE, Fixtures.WAYSTONE_BLOCK);

        helper.assertTrue(storage.getAccessibleWaystones(player, null).isEmpty(), "Listed before being found");
        helper.useBlock(WAYSTONE, player);
        helper.assertTrue(storage.getAccessibleWaystones(player, null).equals(List.of(record)),
                "Not listed once found");
        helper.assertTrue(record.canPlayerForget(player), "A found waystone can be forgotten");

        record.getAccessSettings().setMode(PUBLIC);
        helper.assertFalse(record.canPlayerForget(player), "Forgetting a public waystone does nothing");
        record.getAccessSettings().setMode(DISCOVER);
        record.getAccessSettings().setServerOwned(true);
        helper.assertFalse(record.canPlayerForget(player), "Forgetting a server waystone does nothing");
        record.getAccessSettings().setServerOwned(false);
        record.setOwner(player);
        helper.assertFalse(record.canPlayerForget(player), "Nobody else would have it");
        helper.succeed();
    }

    @GameTest
    public void privateWaystoneIsForGuests(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Secret", WAYSTONE, PRIVATE);
        helper.setBlock(WAYSTONE, Fixtures.WAYSTONE_BLOCK);

        helper.useBlock(WAYSTONE, player);
        helper.assertFalse(WaystoneStorage.getPlayerState(player).getDiscoveredWaystones().contains(record.getHash()),
                "Touching a private waystone must not discover it");
        helper.assertTrue(storage.getAccessibleWaystones(player, null).isEmpty(), "Private waystone listed");

        record.getAccessSettings().setInvited(player.nameAndId(), true);
        helper.assertTrue(storage.getAccessibleWaystones(player, null).equals(List.of(record)), "Guest not let in");
        record.getAccessSettings().setInvited(player.nameAndId(), false);
        helper.assertTrue(storage.getAccessibleWaystones(player, null).isEmpty(), "Removed guest still let in");

        record.getAccessSettings().setServerOwned(true);
        helper.assertTrue(storage.getAccessibleWaystones(player, null).equals(List.of(record)),
                "A server waystone is open to everyone");
        helper.succeed();
    }

    @GameTest
    public void staleMenuCannotReachPrivateWaystone(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Secret", WAYSTONE, PRIVATE);
        helper.setBlock(WAYSTONE.below(), Blocks.STONE);
        helper.setBlock(WAYSTONE, Fixtures.WAYSTONE_BLOCK);
        Vec3 start = player.position();

        Teleporter.travel(player, record);
        helper.assertTrue(player.position().equals(start), "Teleported to a private waystone");

        record.getAccessSettings().setMode(PUBLIC);
        Teleporter.travel(player, record);
        helper.assertTrue(player.position().closerThan(Vec3.atCenterOf(record.getPos()), 3), "Not teleported");
        helper.succeed();
    }

    @GameTest
    public void ownerCanPickOnlinePlayersAndPastGuests(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        NameAndId offline = new NameAndId(Fixtures.OWNER, "Zoe");
        WaystoneRecord record = Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE, PRIVATE);
        record.getAccessSettings().setInvited(offline, true);

        List<NameAndId> choices = storage.getInvitablePlayers(helper.getLevel().getServer(), record);
        helper.assertTrue(choices.contains(offline), "An offline guest must stay removable");
        helper.assertFalse(choices.contains(player.nameAndId()), "The owner needs no invitation");

        WaystoneRecord other = Fixtures.add(helper, Fixtures.OWNER, "Theirs", WAYSTONE.above(), PRIVATE);
        helper.assertTrue(
                storage.getInvitablePlayers(helper.getLevel().getServer(), other).contains(player.nameAndId()),
                "Online players can be picked");
        helper.succeed();
    }

    @GameTest
    public void accessSurvivesSaving(GameTestHelper helper) {
        NameAndId guest = new NameAndId(Fixtures.OWNER, "Guest");
        for (var mode : values()) {
            JsonElement saved = AccessSettings.CODEC
                    .encodeStart(JsonOps.INSTANCE, new AccessSettings(mode, true, List.of(guest))).getOrThrow();
            AccessSettings loaded = AccessSettings.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
            helper.assertTrue(loaded.getMode() == mode, "Lost mode " + mode);
            helper.assertTrue(loaded.isServerOwned(), "Lost server ownership");
            helper.assertTrue(loaded.getInvited().equals(List.of(guest)), "Lost guests");
            // The original mod needs these three fields, and must not open a private one
            var fields = saved.getAsJsonObject();
            helper.assertTrue(fields.get("global").getAsBoolean() == (mode == PUBLIC), "Wrong global for " + mode);
            helper.assertTrue(fields.get("team").getAsString().isEmpty() && fields.has("server"), "Missing fields");
        }
        helper.succeed();
    }

    @GameTest
    public void readsTheOriginalMod(GameTestHelper helper) {
        helper.assertTrue(read("{global:true,server:false,team:''}").getMode() == PUBLIC, "Global is public");
        helper.assertTrue(read("{global:false,server:false,team:'red'}").getMode() == DISCOVER, "Others: discover");
        helper.succeed();
    }

    private static AccessSettings read(String json) {
        return AccessSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @GameTest
    public void theLimitCountsTheWaystonesOfThePlayer(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Fixtures.add(helper, Fixtures.OWNER, "Theirs", WAYSTONE.above(5), PUBLIC);
        Fixtures.configured(config -> config.waystoneLimit = 1, () -> {
            WaystoneRecord first = create(helper, storage, player, 0);
            helper.assertTrue(first != null, "Stopped by the waystone of somebody else");
            helper.assertTrue(create(helper, storage, player, 1) == null, "Limit ignored");
            first.getAccessSettings().setServerOwned(true);
            helper.assertTrue(create(helper, storage, player, 1) != null, "Stopped by a server waystone");
            helper.assertTrue(create(helper, storage, player, 2) == null, "Limit ignored");
            Fixtures.asOperator(player,
                    () -> helper.assertTrue(create(helper, storage, player, 2) != null, "Operators have no limit"));
        });
        helper.assertTrue(create(helper, storage, player, 3) != null, "Limited by default");
        helper.assertValueEqual(storage.getWaystones().size(), 5, "waystones");
        helper.succeed();
    }

    private static WaystoneRecord create(GameTestHelper helper, WaystoneStorage storage, ServerPlayer player,
            int height) {
        return storage.createWaystone(helper.absolutePos(WAYSTONE.above(height)), helper.getLevel(), player);
    }

    @GameTest
    public void breakingNeedsTheRightPermission(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Theirs", WAYSTONE, DISCOVER);
        Runnable manager = () -> Fixtures.allowed(player, "manager",
                () -> helper.assertTrue(record.canPlayerBreak(player) != record.getAccessSettings().isServerOwned(),
                        "Managers break those of the players"));
        Runnable server = () -> Fixtures.allowed(player, "create/server",
                () -> helper.assertTrue(record.canPlayerBreak(player) == record.getAccessSettings().isServerOwned(),
                        "This permission is for those of the server"));
        manager.run();
        server.run();
        record.getAccessSettings().setServerOwned(true);
        manager.run();
        server.run();
        helper.succeed();
    }

    @GameTest
    public void ownersMayForgetWhatOthersUse(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer friend = helper.makeMockServerPlayerInLevel();
        WaystoneRecord record = Fixtures.add(helper, owner.getUUID(), "Mine", WAYSTONE, DISCOVER);
        AccessSettings access = record.getAccessSettings();
        Fixtures.discover(owner, record);
        helper.assertFalse(record.canPlayerForget(owner), "Only the owner has it");
        Fixtures.discover(friend, record);
        helper.assertTrue(record.canPlayerForget(owner), "A friend found it");

        access.setMode(PRIVATE);
        helper.assertFalse(record.canPlayerForget(owner), "No guest");
        access.setInvited(owner.nameAndId(), true);
        helper.assertFalse(record.canPlayerForget(owner), "The owner is not a guest");
        access.setInvited(friend.nameAndId(), true);
        helper.assertTrue(record.canPlayerForget(owner), "A friend is invited");
        access.setMode(PUBLIC);
        helper.assertTrue(record.canPlayerForget(owner), "Everyone has it");
        access.setServerOwned(true);
        helper.assertFalse(record.canPlayerForget(owner), "The waystones of the server stay in every list");
        access.setServerOwned(false);
        helper.assertValueEqual(storage.getAccessibleWaystones(owner, null), List.of(record), "list");
        helper.succeed();
    }

    @GameTest
    public void aForgottenWaystoneStaysWithItsOwner(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        ServerPlayer friend = helper.makeMockServerPlayerInLevel();
        WaystoneRecord record = Fixtures.add(helper, owner.getUUID(), "Mine", WAYSTONE, DISCOVER);
        helper.setBlock(WAYSTONE, Fixtures.WAYSTONE_BLOCK);
        record.getAccessSettings().setInvited(friend.nameAndId(), true);
        for (AccessMode mode : AccessMode.values()) {
            record.getAccessSettings().setMode(mode);
            Fixtures.discover(friend, record);
            record.forget(owner);
            helper.assertTrue(storage.getAccessibleWaystones(owner, null).isEmpty(), "Still listed: " + mode);
            helper.assertFalse(record.canPlayerForget(owner), "Already forgotten: " + mode);
            helper.assertTrue(record.canPlayerEdit(owner) && record.canPlayerBreak(owner), "No longer theirs: " + mode);
            helper.assertValueEqual(storage.getAccessibleWaystones(friend, null), List.of(record), "friend: " + mode);

            helper.useBlock(WAYSTONE, owner);
            helper.assertValueEqual(storage.getAccessibleWaystones(owner, null), List.of(record), "touched: " + mode);
        }

        record.forget(owner);
        record.setOwner(friend);
        helper.assertValueEqual(storage.getAccessibleWaystones(friend, null), List.of(record), "new owner");
        record.getAccessSettings().setMode(PUBLIC);
        helper.assertValueEqual(storage.getAccessibleWaystones(owner, null), List.of(record), "former owner");
        helper.succeed();
    }

    @GameTest
    public void breakingFollowsTheAccess(GameTestHelper helper) {
        Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord record = Fixtures.add(helper, Fixtures.OWNER, "Theirs", WAYSTONE, DISCOVER);
        AccessSettings access = record.getAccessSettings();
        Fixtures.discover(player, record);
        helper.assertFalse(record.canPlayerBreak(player), "Finding a waystone is not enough to break it");
        access.setMode(PUBLIC);
        helper.assertTrue(record.canPlayerBreak(player), "A public waystone is for everyone");
        access.setMode(PRIVATE);
        helper.assertFalse(record.canPlayerBreak(player), "Not a guest");
        access.setInvited(player.nameAndId(), true);
        helper.assertTrue(record.canPlayerBreak(player), "Guests may break a private waystone");
        access.setMode(DISCOVER);
        helper.assertFalse(record.canPlayerBreak(player), "There are only guests in a private waystone");
        Fixtures.asOperator(player, () -> helper.assertTrue(record.canPlayerBreak(player), "Refused to an operator"));

        access.setMode(PUBLIC);
        access.setServerOwned(true);
        helper.assertFalse(record.canPlayerBreak(player), "The waystones of the server are for operators");
        Fixtures.asOperator(player, () -> helper.assertTrue(record.canPlayerBreak(player), "Refused to an operator"));
        record.setOwner(player);
        helper.assertFalse(record.canPlayerBreak(player), "Given to the server");
        access.setServerOwned(false);
        access.setMode(DISCOVER);
        helper.assertTrue(record.canPlayerBreak(player), "Refused to the owner");
        helper.succeed();
    }

    @GameTest
    public void aPlayerWhoMayNotCreateCanBeInvited(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Fixtures.add(helper, player.getUUID(), "Mine", WAYSTONE.above(5), PUBLIC);
        helper.setBlock(WAYSTONE, Fixtures.WAYSTONE_BLOCK);
        Fixtures.configured(config -> config.waystoneLimit = 1, () -> helper.useBlock(WAYSTONE, player));
        helper.assertValueEqual(storage.getWaystones().size(), 1, "waystones");
        helper.assertTrue(storage.getPlayers().containsKey(player.getUUID()), "Forgotten once offline");
        helper.succeed();
    }

    @GameTest
    public void newWaystonesAreToDiscover(GameTestHelper helper) {
        WaystoneStorage storage = Fixtures.emptyStorage(helper);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        WaystoneRecord record = create(helper, storage, player, 0);
        helper.assertValueEqual(record.getOwnerUUID(), player.getUUID(), "owner");
        helper.assertValueEqual(record.getAccessSettings().getMode(), DISCOVER, "mode");
        helper.assertValueEqual(record.getIcon(), Items.PLAYER_HEAD, "icon");
        helper.assertTrue(WaystoneStorage.getPlayerState(player).getDiscoveredWaystones().contains(record.getHash()),
                "Not known by its owner");
        helper.succeed();
    }

    @GameTest
    public void namesFollowTheChosenLanguage(GameTestHelper helper) {
        for (String language : List.of("en_us", "fr_fr", "ru_ru", "en_ud"))
            Fixtures.configured(config -> config.randomGeneratedNameLanguage = language, () -> {
                String name = NameGenerator.generateName();
                helper.assertFalse(name.contains("MISSINGNO"), "No names in " + language);
                helper.assertTrue(language.equals("en_ud") || Character.isUpperCase(name.codePointAt(0)), name);
                boolean russian = Character.UnicodeScript.of(name.codePointAt(0)) == Character.UnicodeScript.CYRILLIC;
                helper.assertValueEqual(russian, language.equals("ru_ru"), "Russian name: " + name);
            });
        helper.succeed();
    }
}

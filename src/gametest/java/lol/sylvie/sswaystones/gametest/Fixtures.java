/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.gametest;

import java.util.UUID;
import lol.sylvie.sswaystones.storage.AccessMode;
import lol.sylvie.sswaystones.storage.WaystoneRecord;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

final class Fixtures {
    static final UUID OWNER = UUID.fromString("00000000-0000-4000-8000-000000000001");

    private Fixtures() {
    }

    static WaystoneStorage emptyStorage(GameTestHelper helper) {
        WaystoneStorage storage = WaystoneStorage.getServerState(helper.getLevel().getServer());
        storage.waystones.clear();
        storage.players.clear();
        return storage;
    }

    static WaystoneRecord add(GameTestHelper helper, UUID owner, String name, BlockPos relative, AccessMode mode,
            Item icon) {
        WaystoneRecord record = new WaystoneRecord(owner, "Owner", name, helper.absolutePos(relative),
                helper.getLevel().dimension(), new WaystoneRecord.AccessSettings(mode, false, java.util.List.of()),
                icon);
        WaystoneStorage.getServerState(helper.getLevel().getServer()).waystones.put(record.getHash(), record);
        return record;
    }

    static WaystoneRecord add(GameTestHelper helper, UUID owner, String name, BlockPos relative, AccessMode mode) {
        return add(helper, owner, name, relative, mode, Items.PLAYER_HEAD);
    }
}

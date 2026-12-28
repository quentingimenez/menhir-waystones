/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.util;

import java.util.function.Predicate;
import lol.sylvie.sswaystones.Waystones;
import net.fabricmc.fabric.api.permission.v1.PermissionNode;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.entity.player.Player;

/** What needs a permission, and who has it when no other mod decides. */
public enum WaystonePermission {
    COMMAND("command", PermissionLevel.ADMINS),
    SHOW_ALL("showall", PermissionLevel.ADMINS),
    MANAGER("manager", PermissionLevel.ADMINS),
    MANAGER_NO_LIMIT("manager/bypass_limit", PermissionLevel.ADMINS),
    CREATE_PLACE("create/place", PermissionLevel.ALL),
    CREATE_SERVER("create/server", PermissionLevel.ADMINS),
    CREATE_GLOBAL("create/global", PermissionLevel.ALL);

    private final PermissionNode<Boolean> node;
    private final PermissionLevel level;

    WaystonePermission(String name, PermissionLevel level) {
        this.node = PermissionNode.of(Waystones.id(name));
        this.level = level;
    }

    public boolean isGrantedTo(Player player) {
        return player.checkPermission(node, player.getPermissionContext().permissionLevel().isEqualOrHigherThan(level));
    }

    /** For the commands, which the console can use too. */
    public Predicate<CommandSourceStack> requirement() {
        return PermissionPredicates.require(node, level);
    }

    @Override
    public String toString() {
        return node.key() + " " + level;
    }
}

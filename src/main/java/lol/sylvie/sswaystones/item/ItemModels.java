/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.item;

import com.mojang.authlib.GameProfile;
import eu.pb4.polymer.resourcepack.api.PolymerResourcePackUtils;
import eu.pb4.polymer.resourcepack.api.ResourcePackBuilder;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.List;
import lol.sylvie.sswaystones.Waystones;
import lol.sylvie.sswaystones.gui.ViewerUtil;
import net.fabricmc.fabric.api.networking.v1.context.PacketContext;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import org.jetbrains.annotations.Nullable;

/**
 * The real shape of the items, in the resource pack that Polymer can send to
 * the players. It is optional: without it, the items look like some of the game.
 */
final class ItemModels {
    private ItemModels() {
    }

    static void initialize() {
        PolymerResourcePackUtils.RESOURCE_PACK_CREATION_EVENT.register(ItemModels::addTo);
    }

    // The other assets, the logo and the lists of names, are only for the server
    private static void addTo(ResourcePackBuilder pack) {
        ModContainer mod = FabricLoader.getInstance().getModContainer(Waystones.MOD_ID).orElseThrow();
        for (String folder : List.of("items", "models", "textures")) {
            String path = "assets/" + Waystones.MOD_ID + "/" + folder + "/";
            pack.copyFromPath(mod.findPath(path).orElseThrow(), path);
        }
        pack.addModToCredits(Waystones.MOD_ID);
        pack.addData("licenses/" + Waystones.MOD_ID + "/KawaMood.md", readEngravingLicense(mod));
    }

    private static byte[] readEngravingLicense(ModContainer mod) {
        try {
            return Files.readAllBytes(mod.findPath("kawamood/LICENSE.md").orElseThrow());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Whether the game of this player has our models. */
    static boolean areSeen(@Nullable PacketContext context) {
        // Geyser may accept the pack for a game which cannot read it
        return PolymerResourcePackUtils.hasMainPack(context) && !isBedrock(context);
    }

    static boolean isBedrock(@Nullable PacketContext context) {
        GameProfile profile = context == null ? null : context.get(PacketContext.GAME_PROFILE);
        return profile != null && ViewerUtil.isBedrock(profile.id());
    }
}

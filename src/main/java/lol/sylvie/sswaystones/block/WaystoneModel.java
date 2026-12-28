/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.block;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Block;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The monument drawn over the two blocks of a waystone. The foot is a real slab
 * and the centre a real block, so that they can be mined like any other: the
 * rest is made of displays.
 */
public final class WaystoneModel {
    public static final int NO_CRACKS = -1;

    // How far the engraving stands out of the block it covers
    private static final float GAP = 0.001f;

    // A sprite in a text is 8 pixels of 1/40 block, drawn 1 to the right and 2 up
    private static final float CRACKS_SCALE = 5;
    private static final float CRACKS_PIXEL = 0.125f;
    private static final byte CRACKS_OPACITY = (byte) 200;
    // Dark enough to stand out of the engraving
    private static final int CRACKS_TINT = 0x484848;

    // Displays are placed from the middle of the lower block
    private static final float ORIGIN = 0.5f;

    private static final Design DESIGN = loadDesign();

    private final List<ItemDisplayElement> parts = new ArrayList<>();
    private final List<TextDisplayElement> cracks = new ArrayList<>();
    private int stage = NO_CRACKS;

    public WaystoneModel(WaystoneStyle style) {
        getStones(style).forEach(this::addStone);

        if (style.isEngraved()) {
            this.addHeads(DESIGN.skins.get(style.getSkin()));
            this.addCracks();
        }
    }

    /** The blocks around the centre of the monument, without its foot. */
    public static List<Stone> getStones(WaystoneStyle style) {
        return List.of(new Stone(style.getPillar(), DESIGN.pillar), new Stone(style.getSlab(), DESIGN.collar),
                new Stone(style.getSlab(), DESIGN.cap));
    }

    // The game draws cracks on the real block, behind the engraving
    private void addCracks() {
        for (int side = 0; side < 4; side++) {
            Quaternionf rotation = new Quaternionf().rotationY((float) (side * Math.PI / 2));
            TextDisplayElement element = new TextDisplayElement(Component.empty());
            element.setBackground(0);
            element.setTextOpacity(CRACKS_OPACITY);
            element.setScale(new Vector3f(CRACKS_SCALE));
            element.setLeftRotation(rotation);
            element.setTranslation(
                    rotation.transform(new Vector3f(-CRACKS_PIXEL, 1 - ORIGIN - 2 * CRACKS_PIXEL, 0.5f + 2 * GAP)));
            cracks.add(element);
        }
    }

    private void addStone(Stone stone) {
        ItemDisplayElement element = new ItemDisplayElement(new ItemStack(stone.block));
        element.setScale(new Vector3f(stone.part.scale));
        element.setTranslation(new Vector3f(0, stone.part.y - ORIGIN, 0));
        parts.add(element);
    }

    // Eight heads cover the centre, one in each corner
    private void addHeads(List<String> textures) {
        float side = 0.25f + GAP / 2;
        for (int corner = 0; corner < 8; corner++) {
            boolean top = corner < 4;
            // Opposite corners share a texture. From above: east north, west north, east south and west south
            int texture = top ? corner : 7 - corner;
            boolean east = (texture % 2 == 0) == top;
            boolean south = (texture >= 2) == top;

            ItemDisplayElement head = new ItemDisplayElement(head(textures.get(texture)));
            head.setScale(new Vector3f(1 + 2 * GAP));
            head.setTranslation(
                    new Vector3f(east ? side : -side, (top ? 2 + GAP : 1.5f) - ORIGIN, south ? side : -side));
            parts.add(head);
        }
    }

    public List<ItemDisplayElement> getParts() {
        return parts;
    }

    public List<TextDisplayElement> getCracks() {
        return cracks;
    }

    /**
     * @param stage
     *            from 0 to 9, or NO_CRACKS
     */
    public void setCracks(int stage) {
        if (this.stage == stage)
            return;
        this.stage = stage;
        Component text = stage < 0
                ? Component.empty()
                : Component
                        .object(new AtlasSprite(AtlasSprite.DEFAULT_ATLAS,
                                Identifier.withDefaultNamespace("block/destroy_stage_" + stage)))
                        .withColor(CRACKS_TINT);
        cracks.forEach(element -> element.setText(text));
    }

    /** The head which looks like the centre of the monument, for the item. */
    public static ResolvableProfile getIcon(WaystoneStyle style) {
        return profile(DESIGN.icons.get(style.getId().getPath()));
    }

    private static ItemStack head(String texture) {
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponents.PROFILE, profile(texture));
        return head;
    }

    private static ResolvableProfile profile(String texture) {
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + texture + "\"}}}";
        String property = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        // The game calls the item "Head of ..." when the profile has a name, even an empty one
        String profile = "{\"properties\":{\"textures\":[\"" + property + "\"]}}";
        return ResolvableProfile.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(profile)).getOrThrow();
    }

    private static Design loadDesign() {
        try (InputStreamReader reader = new InputStreamReader(
                Objects.requireNonNull(WaystoneModel.class.getResourceAsStream("/kawamood/waystones.json")),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Design.class);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read the waystone design", exception);
        }
    }

    private record Design(Part pillar, Part collar, Part cap, Map<String, List<String>> skins,
            Map<String, String> icons) {
    }

    /**
     * @param block
     *            what it is made of
     * @param part
     *            where it is
     */
    public record Stone(Block block, Part part) {
    }

    /**
     * @param y
     *            height of its middle, from the ground
     * @param scale
     *            its size, 1 for a block of the world
     */
    public record Part(float y, float scale) {
    }
}

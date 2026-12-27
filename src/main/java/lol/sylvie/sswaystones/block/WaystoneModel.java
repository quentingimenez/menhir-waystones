/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.block;

import com.google.gson.Gson;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The monument drawn over the two blocks of a waystone. The foot is a real slab
 * and the centre a real block, so that they can be mined like any other: the
 * rest is made of displays.
 */
public class WaystoneModel {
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
    private final List<ItemDisplayElement> heads = new ArrayList<>();
    private final List<TextDisplayElement> cracks = new ArrayList<>();
    private int stage = NO_CRACKS;

    public WaystoneModel(WaystoneStyle style) {
        this.addStone(new ItemStack(style.getPillar()), DESIGN.pillar);
        this.addStone(new ItemStack(style.getSlab()), DESIGN.collar);
        this.addStone(new ItemStack(style.getSlab()), DESIGN.cap);

        if (style.isEngraved()) {
            List<String> textures = DESIGN.skins.get(style.getSkin()).heads;
            // Opposite corners share the same texture
            for (int corner = 0; corner < 8; corner++) {
                ItemDisplayElement head = new ItemDisplayElement(head(textures.get(Math.min(corner, 7 - corner))));
                heads.add(head);
                parts.add(head);
            }
            this.placeHeads();
            this.addCracks();
        }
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

    private void addStone(ItemStack stack, Part part) {
        ItemDisplayElement element = new ItemDisplayElement(stack);
        element.setScale(new Vector3f(part.scale));
        element.setTranslation(new Vector3f(0, part.y - ORIGIN, 0));
        parts.add(element);
    }

    private void placeHeads() {
        float side = 0.25f + GAP / 2;
        for (int corner = 0; corner < 8; corner++) {
            boolean top = corner < 4;
            // 0: east north, 1: west north, 2: east south, 3: west south, and the opposite
            // ones below
            int column = top ? corner : 7 - corner;
            boolean east = (column % 2 == 0) == top;
            boolean south = (column >= 2) == top;
            ItemDisplayElement head = heads.get(corner);
            head.setScale(new Vector3f(1 + 2 * GAP));
            head.setTranslation(
                    new Vector3f(east ? side : -side, (top ? 2 + GAP : 1.5f) - ORIGIN, south ? side : -side));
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

    /** What the item looks like in an inventory. */
    public static ItemStack getItem(WaystoneStyle style) {
        return style.isEngraved() ? head(DESIGN.skins.get(style.getSkin()).item) : new ItemStack(style.getCentre());
    }

    private static ItemStack head(String texture) {
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + texture + "\"}}}";
        return new GuiElementBuilder(Items.PLAYER_HEAD)
                .setProfileSkinTexture(Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8)))
                .asStack();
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

    private record Design(Part pillar, Part collar, Part cap, Map<String, Skin> skins) {
    }

    private record Part(float y, float scale) {
    }

    private record Skin(String item, List<String> heads) {
    }
}

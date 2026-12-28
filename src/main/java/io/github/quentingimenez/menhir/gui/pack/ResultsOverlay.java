/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui.pack;

import io.github.quentingimenez.menhir.Menhir;
import io.github.quentingimenez.menhir.gui.ViewerUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.component.CustomModelData;

/**
 * What changes in the search while the player writes: how many waystones are found, and the frames of the favorites. A
 * title could draw it, but a new one sends the whole window again, and the letters written meanwhile would be lost. So
 * it is the model of an item, much larger than its slot. It also hides what an anvil draws over its title.
 */
public final class ResultsOverlay {
    public static final Identifier ID = Menhir.id("menu/results");

    /** The first text of the model. */
    public static final String BACK = "gui.menhir.back";
    /** The words for none, one and several. They are the second text. */
    public static final List<String> WORDS = List.of("gui.menhir.search.found.none", "gui.menhir.search.found.one",
            "gui.menhir.search.found");
    /** The digits are the next texts, from the last one to the first one. */
    public static final int MOST_DIGITS = 3;

    private static final int MOST = 999;

    private ResultsOverlay() {
    }

    /**
     * @param favorites
     *            whether each result in the window is one
     */
    public static CustomModelData describe(ServerPlayer player, int count, List<Boolean> favorites) {
        List<String> texts = new ArrayList<>();
        texts.add(ViewerUtil.translate(player, BACK));
        texts.add(ViewerUtil.translate(player, WORDS.get(Math.min(count, WORDS.size() - 1))));
        for (int left = Math.min(count, MOST); left > 0; left /= 10)
            texts.add(String.valueOf(left % 10));
        return new CustomModelData(List.of(), favorites, texts, List.of());
    }
}

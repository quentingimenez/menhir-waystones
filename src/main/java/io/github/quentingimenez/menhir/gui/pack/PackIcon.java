/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gui.pack;

import io.github.quentingimenez.menhir.Menhir;
import java.util.Locale;
import net.minecraft.resources.Identifier;

/** Our drawings on the buttons, for the players who have the resource pack. */
public enum PackIcon {
    SORT,
    WORLDS,
    FIND,
    PREVIOUS,
    NEXT,
    SETTINGS,
    CLEAR,
    BACK,
    RENAME,
    NAME_SHOWN,
    NAME_HIDDEN,
    DISCOVER,
    PUBLIC,
    PRIVATE,
    PLAYERS,
    TAKE,
    SERVER_ON,
    SERVER_OFF,
    FORGET;

    /** For a button whose picture is a part of the window. */
    public static final Identifier NOTHING = Menhir.id("menu/nothing");

    public Identifier getId() {
        return Menhir.id("menu/" + this.name().toLowerCase(Locale.ROOT));
    }
}

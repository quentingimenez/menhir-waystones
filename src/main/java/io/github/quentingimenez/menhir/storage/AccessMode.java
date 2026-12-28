/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.storage;

import java.util.Arrays;
import java.util.List;

/** Who may travel to a waystone, apart from its owner. */
public enum AccessMode {
    /** Players who found the waystone and touched it. */
    DISCOVER,
    /** Everyone, right away. */
    PUBLIC,
    /** Only the players picked by the owner. */
    PRIVATE;

    public boolean allows(boolean invited, boolean discovered) {
        return switch (this) {
            case DISCOVER -> discovered;
            case PUBLIC -> true;
            case PRIVATE -> invited;
        };
    }

    /** The modes a player may pick, always including the current one. */
    public List<AccessMode> choices(boolean publicAllowed) {
        return Arrays.stream(values()).filter(mode -> mode != PUBLIC || publicAllowed || this == PUBLIC).toList();
    }

    public AccessMode next(boolean publicAllowed) {
        List<AccessMode> choices = this.choices(publicAllowed);
        return choices.get((choices.indexOf(this) + 1) % choices.size());
    }

    public String translationKey() {
        return switch (this) {
            case DISCOVER -> "gui.menhir.access.discover";
            case PUBLIC -> "gui.menhir.access.public";
            case PRIVATE -> "gui.menhir.access.private";
        };
    }

    public String descriptionKey() {
        return this.translationKey() + ".description";
    }

    /** The key of the text which tells who may break the waystone. */
    public String breakingKey() {
        return this.translationKey() + ".breaking";
    }
}

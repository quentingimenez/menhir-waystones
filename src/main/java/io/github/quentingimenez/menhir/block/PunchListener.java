/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.block;

/** Told each time a player swings to hit or mine: every tick while the button is held on a block. */
public interface PunchListener {
    void menhir$onPunch();
}

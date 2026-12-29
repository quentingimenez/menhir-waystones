/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * A game played by a scenario, with one player in it. The scenarios are the same for the game of Mojang and for
 * Horizon, the one of most players.
 */
interface GameClient {
    <T> T askServer(Function<MinecraftServer, T> question);

    default void onServer(Consumer<MinecraftServer> action) {
        askServer(server -> {
            action.accept(server);
            return null;
        });
    }

    default void withPlayer(Consumer<ServerPlayer> action) {
        onServer(server -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    default void command(String command) {
        onServer(server -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
    }

    void waitTicks(int ticks);

    /** Takes a picture without looking at it. */
    Path savePicture(String name);

    default void picture(String name) {
        Path picture = savePicture(name);
        if (Pictures.missesTexture(picture) || Pictures.missesLetter(picture))
            throw new AssertionError("Something is missing in " + picture);
    }

    void showHud(boolean isShown);

    /** Turns the head without releasing the buttons. */
    void turn(float yaw);

    void holdAttack(boolean isHeld);

    /** The button to use a block. */
    void use();

    /** The key to swap hands. */
    void swapHands();

    /** Moves the mouse, from the middle of the window, in pixels of the menus. */
    void point(int x, int y);

    void click();

    boolean hasMenu();

    void closeMenu();

    /** Whether the player sees something in this slot of the menu. */
    boolean seesItem(int slot);

    boolean seesOffhandItem();

    /**
     * Whether the search is drawn as in the game of Mojang. Otherwise its way back is empty without the pack, and the
     * texts of its right side are purple squares with it.
     */
    boolean drawsSearchWell();

    /** Replaces the text of the only field. */
    void write(String text);

    String written();

    /** Points at the first button of a window made of buttons. */
    void pointAtFirstButton();
}

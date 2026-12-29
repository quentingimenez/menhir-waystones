/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import java.nio.file.Path;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.server.MinecraftServer;

/** The game of Mojang, with the tests of Fabric. */
record JavaGameClient(ClientGameTestContext context, TestSingleplayerContext world) implements GameClient {
    // Numbered by SDL
    private static final int LEFT_BUTTON = 1;

    @Override
    public <T> T askServer(Function<MinecraftServer, T> question) {
        return world.getServer().computeOnServer(question::apply);
    }

    @Override
    public void waitTicks(int ticks) {
        context.waitTicks(ticks);
    }

    @Override
    public Path savePicture(String name) {
        return context.takeScreenshot(name);
    }

    @Override
    public void showHud(boolean isShown) {
        context.runOnClient(client -> {
            if (client.gui.hud.isHidden() == isShown)
                client.gui.hud.toggle();
        });
    }

    @Override
    public void turn(float yaw) {
        context.runOnClient(client -> client.player.setYRot(yaw));
    }

    @Override
    public void holdAttack(boolean isHeld) {
        if (isHeld)
            context.getInput().holdKey(options -> options.keyAttack);
        else
            context.getInput().releaseKey(options -> options.keyAttack);
    }

    @Override
    public void use() {
        context.getInput().pressKey(options -> options.keyUse);
    }

    @Override
    public void swapHands() {
        context.getInput().pressKey(options -> options.keySwapOffhand);
    }

    @Override
    public void point(int x, int y) {
        double[] cursor = context.computeOnClient(client -> {
            double scale = client.getWindow().getGuiScale();
            return new double[]{(client.getWindow().getGuiScaledWidth() / 2.0 + x) * scale,
                    (client.getWindow().getGuiScaledHeight() / 2.0 + y) * scale};
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(5);
    }

    @Override
    public void click() {
        context.getInput().pressMouse(LEFT_BUTTON);
    }

    @Override
    public boolean hasMenu() {
        return context.computeOnClient(client -> client.gui.screen() != null);
    }

    @Override
    public void closeMenu() {
        context.setScreen(() -> null);
    }

    @Override
    public boolean seesItem(int slot) {
        return context.computeOnClient(client -> client.player.containerMenu.getSlot(slot).hasItem());
    }

    @Override
    public boolean seesOffhandItem() {
        return context.computeOnClient(client -> !client.player.getOffhandItem().isEmpty());
    }

    @Override
    public boolean keepsLastAnvilSlot() {
        return true;
    }

    @Override
    public void write(String text) {
        write(context, text);
    }

    static void write(ClientGameTestContext context, String text) {
        context.runOnClient(client -> find(client.gui.screen(), EditBox.class).setValue(text));
    }

    @Override
    public String written() {
        return context.computeOnClient(client -> find(client.gui.screen(), EditBox.class).getValue());
    }

    @Override
    public void pointAtFirstButton() {
        double[] cursor = context.computeOnClient(client -> {
            Button button = find(client.gui.screen(), Button.class);
            double scale = client.getWindow().getGuiScale();
            return new double[]{(button.getX() + button.getWidth() / 2.0) * scale,
                    (button.getY() + button.getHeight() / 2.0) * scale};
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(5);
    }

    private static <T> T find(ContainerEventHandler parent, Class<T> type) {
        for (GuiEventListener child : parent.children()) {
            if (type.isInstance(child))
                return type.cast(child);
            T found = child instanceof ContainerEventHandler container ? find(container, type) : null;
            if (found != null)
                return found;
        }
        return null;
    }
}

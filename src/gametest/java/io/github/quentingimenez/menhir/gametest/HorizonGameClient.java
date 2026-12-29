/*
  Menhir Waystones, under the MIT License: see the LICENSE file.
*/
package io.github.quentingimenez.menhir.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;

/** Horizon, the game of most players, driven from outside: it cannot load our tests. */
final class HorizonGameClient implements GameClient, AutoCloseable {
    private static final int SECONDS_TO_ANSWER = 60;
    // Longer than any name of the scenarios
    private static final int LONGEST_TEXT = 20;
    private static final int ANVIL_RESULT = 2;

    private final MinecraftServer server;
    private final Path program;
    private final Path folder;
    private final Path socket;
    private final Process game;
    private boolean hudShown = true;
    private int pictures;
    private double cursorX;
    private double cursorY;

    HorizonGameClient(MinecraftServer server, Path program, Path folder) throws IOException {
        this.server = server;
        this.program = program;
        this.folder = Files.createDirectories(folder.toAbsolutePath());
        // The path of a socket is short
        this.socket = Files.createTempDirectory("menhir").resolve("horizon.sock");
        Files.createDirectories(folder.resolve("screenshots"));
        Files.write(folder.resolve("options.txt"), List.of("lang:fr_fr", "guiScale:3", "enableVsync:false",
                "pauseOnLostFocus:false", "onboardAccessibility:false", "tutorialStep:none", "narrator:0"));
        ProcessBuilder builder = new ProcessBuilder(program.resolve("horizon-client").toString(), "--resources",
                program.resolve("resources").toString(), "--game-dir", this.folder.toString(), "--home",
                this.folder.toString(), "--offscreen", "--control", "--control-socket", socket.toString(), "--width",
                "1280", "--height", "720", "--name", "Tester", "--server", "127.0.0.1:" + server.getPort())
                .directory(folder.toFile()).redirectErrorStream(true)
                .redirectOutput(folder.resolve("game.log").toFile());
        builder.environment().put("HORIZON_NO_AUDIO", "1");
        this.game = builder.start();
    }

    /** Sends a command and gives the answer. */
    JsonObject ask(Object... command) {
        List<String> line = new ArrayList<>(
                List.of(program.resolve("horizon-ctl").toString(), "--socket", socket.toString()));
        for (Object word : command)
            line.add(word.toString());
        try {
            File answer = folder.resolve("answer.json").toFile();
            Process process = new ProcessBuilder(line).redirectErrorStream(true).redirectOutput(answer).start();
            if (!process.waitFor(SECONDS_TO_ANSWER, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new AssertionError("Horizon does not answer to " + List.of(command));
            }
            String text = Files.readString(answer.toPath());
            if (process.exitValue() != 0)
                throw new AssertionError("Horizon refuses " + List.of(command) + ": " + text);
            return JsonParser.parseString(text).getAsJsonObject();
        } catch (IOException | InterruptedException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** Waits until it accepts commands. */
    void waitForGame() {
        for (int i = 0; i < SECONDS_TO_ANSWER * 10 && game.isAlive() && !Files.exists(socket); i++)
            pause(100);
        if (!Files.exists(socket))
            throw new AssertionError("Horizon did not start, see " + folder.resolve("game.log"));
    }

    static void pause(long milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException exception) {
            throw new IllegalStateException(exception);
        }
    }

    @Override
    public <T> T askServer(Function<MinecraftServer, T> question) {
        return server.submit(() -> question.apply(server)).join();
    }

    @Override
    public void waitTicks(int ticks) {
        ask("wait", ticks);
    }

    @Override
    public Path savePicture(String name) {
        Path picture = folder.resolve("screenshots").resolve("%04d_%s.png".formatted(pictures++, name));
        ask("screenshot", picture);
        return picture;
    }

    @Override
    public void showHud(boolean isShown) {
        if (hudShown != isShown)
            ask("key", "f1", "tap");
        hudShown = isShown;
    }

    @Override
    public void turn(float yaw) {
        ask("look", yaw, 5);
    }

    @Override
    public void holdAttack(boolean isHeld) {
        ask("mouse", "left", isHeld ? "down" : "up");
    }

    @Override
    public void use() {
        ask("mouse", "right", "click");
    }

    @Override
    public void swapHands() {
        ask("key", "f", "tap");
    }

    // Zero turns of the wheel: only the mouse moves
    private void moveTo(double x, double y) {
        cursorX = x;
        cursorY = y;
        ask("scroll-at", x, y, 0);
        waitTicks(5);
    }

    @Override
    public void point(int x, int y) {
        JsonArray size = ask("ui").getAsJsonArray("gui_size");
        moveTo(size.get(0).getAsDouble() / 2 + x, size.get(1).getAsDouble() / 2 + y);
    }

    @Override
    public void click() {
        ask("click-at", cursorX, cursorY);
    }

    @Override
    public boolean hasMenu() {
        return !ask("screen").get("screen").getAsString().equals("playing");
    }

    @Override
    public void closeMenu() {
        if (hasMenu())
            ask("key", "esc", "tap");
        waitTicks(5);
    }

    private JsonObject widget(Predicate<JsonObject> wanted) {
        for (JsonElement widget : ask("ui").getAsJsonArray("widgets"))
            if (wanted.test(widget.getAsJsonObject()))
                return widget.getAsJsonObject();
        return null;
    }

    private static boolean isKind(JsonObject widget, String kind) {
        return widget.get("kind").getAsString().equals(kind);
    }

    // In an anvil, the only menu looked at so closely
    @Override
    public boolean seesItem(int slot) {
        int id = slot == ANVIL_RESULT ? 650 : 600 + slot;
        for (JsonElement seen : ask("menu").getAsJsonArray("slots"))
            if (seen.getAsJsonObject().get("slot").getAsInt() == id)
                return true;
        return false;
    }

    @Override
    public boolean seesOffhandItem() {
        JsonElement hand = ask("inventory").get("offhand");
        return !hand.isJsonNull() && !hand.getAsJsonObject().get("item").isJsonNull();
    }

    // A fault still in the nightly a397cae of 2026-12-28: the way back works, but does not show
    @Override
    public boolean keepsLastAnvilSlot() {
        return false;
    }

    @Override
    public void write(String text) {
        if (ask("screen").get("screen").getAsString().equals("dialog")) {
            // Its text is not told
            moveToMiddle(widget(widget -> isKind(widget, "field")));
            click();
            for (int i = 0; i < LONGEST_TEXT; i++)
                ask("key", "backspace", "tap");
        } else {
            for (int i = written().length(); i > 0; i--)
                ask("type-back");
        }
        ask("type", text);
    }

    @Override
    public String written() {
        return ask("menu").get("name").getAsString();
    }

    @Override
    public void pointAtFirstButton() {
        // Every dialog has a small warning too
        JsonObject button = widget(
                widget -> isKind(widget, "button") && !widget.get("id").getAsString().equals("warning"));
        if (button == null)
            throw new AssertionError("No button in " + ask("ui"));
        moveToMiddle(button);
    }

    private void moveToMiddle(JsonObject widget) {
        JsonArray bounds = widget.getAsJsonArray("bounds");
        moveTo(bounds.get(0).getAsDouble() + bounds.get(2).getAsDouble() / 2,
                bounds.get(1).getAsDouble() + bounds.get(3).getAsDouble() / 2);
    }

    @Override
    public void close() throws IOException {
        game.destroy();
        Files.deleteIfExists(socket);
        Files.delete(socket.getParent());
    }
}

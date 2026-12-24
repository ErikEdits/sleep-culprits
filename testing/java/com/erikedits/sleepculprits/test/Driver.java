package com.erikedits.sleepculprits.test;

import com.erikedits.sleepculprits.SleepCulprits;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * In-game test of Sleep Culprits, only in test builds (gradlew ... -PsleepTest, see testing/run_test.py).
 *
 * Creates a world, builds a night scene with a bed and monsters, clicks the bed like a player and checks:
 * the right monsters are marked (one in the open, one behind a wall, one in a cave below), a calm zombified
 * piglin and a far zombie are not, the outline is on with the configured colour, the chat line is there,
 * the "all clear" line comes once they are gone and the player can then sleep.
 *
 * Minecraft is reached through reflection on the Mojang names of the dev runtime, so this one file runs on
 * every version from 1.21.1 to 26.x. Results go to sleeptest-result.txt in the game directory.
 */
public final class Driver implements Runnable {
    private static boolean started;

    private final ClassLoader loader = Driver.class.getClassLoader();
    private Object mc;
    private Path result;
    private int bx, by, bz;
    private final List<String> failures = new ArrayList<>();

    public static synchronized void start() {
        if (started) {
            return;
        }
        started = true;
        Thread t = new Thread(new Driver(), "SleepCulprits-Test");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void run() {
        try {
            mc = cls("net.minecraft.client.Minecraft").getMethod("getInstance").invoke(null);
            File gameDir = (File) field(mc, "gameDirectory");
            result = gameDir.toPath().resolve("sleeptest-result.txt");
            Files.deleteIfExists(result);
            if (Files.exists(gameDir.toPath().resolve("sleeptest-hidden.txt"))) {
                hideWindow();
            }
            steps();
            if (failures.isEmpty()) {
                log("RESULT PASS");
            } else {
                log("RESULT FAIL " + failures.size() + " check(s): " + String.join(" | ", failures));
            }
        } catch (Throwable t) {
            StringWriter w = new StringWriter();
            t.printStackTrace(new PrintWriter(w));
            log("RESULT FAIL " + t);
            log(w.toString());
        } finally {
            try {
                Thread.sleep(1500);
                onMain(() -> call(mc, "stop"));
            } catch (Throwable ignored) {
                Runtime.getRuntime().halt(0);
            }
        }
    }

    private void steps() throws Exception {
        log("waiting for the title screen");
        waitFor(600, "the title screen", () -> {
            Object s = screen();
            return s != null && s.getClass().getName().endsWith("TitleScreen");
        });
        waitFor(600, "the end of resource loading", () -> loadingOverlay() == null);
        log("creating a world");
        mainWait = 300;
        long until = System.currentTimeMillis() + 600_000;
        while (!inWorld()) {
            if (System.currentTimeMillis() > until) {
                throw new IllegalStateException("never got into a world, screen=" + screenName());
            }
            onMain(() -> {
                Object s = screen();
                String n = s == null ? "" : s.getClass().getSimpleName();
                if (n.endsWith("TitleScreen")) {
                    press(s, "menu.singleplayer");
                } else if (n.contains("SelectWorldScreen") || n.contains("CreateWorldScreen")) {
                    press(s, "selectWorld.create");
                } else if (n.contains("ConfirmScreen") || n.contains("Warning") || n.contains("Backup")) {
                    if (!press(s, "gui.yes") && !press(s, "gui.proceed")) {
                        press(s, "gui.continue");
                    }
                }
                return null;
            });
            Thread.sleep(1000);
        }
        mainWait = 30;
        log("in the world");
        Thread.sleep(3000);
        if (Files.exists(((File) field(mc, "gameDirectory")).toPath().resolve("sleeptest-gallery.txt"))) {
            resizeWindow(1600, 900);
            Thread.sleep(2000);
            gallery();
            return;
        }

        // ---- the scene, high in the air so terrain never gets in the way
        Object player = field(mc, "player");
        int px = (int) Math.floor((Double) call(player, "getX"));
        int pz = (int) Math.floor((Double) call(player, "getZ"));
        bx = px;
        by = 200;
        bz = pz;
        server("difficulty hard");
        server("gamerule doDaylightCycle true");
        server("time set 1000");
        server("weather clear");
        server("fill " + (bx - 12) + " " + (by - 6) + " " + (bz - 12) + " " + (bx + 12) + " " + (by + 6) + " " + (bz + 12) + " air");
        server("fill " + (bx - 12) + " " + (by - 1) + " " + (bz - 12) + " " + (bx + 12) + " " + (by - 1) + " " + (bz + 12) + " glass");
        // head of the bed at (bx, by, bz), foot one block south, the bed points north
        server("setblock " + bx + " " + by + " " + bz + " red_bed[part=head,facing=north]");
        server("setblock " + bx + " " + by + " " + (bz + 1) + " red_bed[part=foot,facing=north]");
        // a wall of stone east of the bed, a skeleton behind it
        server("fill " + (bx + 3) + " " + by + " " + (bz - 2) + " " + (bx + 3) + " " + (by + 2) + " " + (bz + 2) + " stone");
        // a stone cave below the glass floor for the creeper
        server("fill " + (bx - 3) + " " + (by - 5) + " " + (bz - 3) + " " + (bx - 1) + " " + (by - 2) + " " + (bz - 1) + " stone hollow");
        String still = "{NoAI:1b,PersistenceRequired:1b,Silent:1b}";
        server("summon zombie " + (bx - 4) + " " + by + " " + (bz - 3) + " " + still);
        server("summon skeleton " + (bx + 5) + " " + by + " " + bz + " " + still);
        server("summon creeper " + (bx - 2) + " " + (by - 4) + " " + (bz - 2) + " " + still);
        server("summon zombified_piglin " + (bx + 2) + " " + by + " " + (bz - 5) + " " + still);
        server("summon zombie " + (bx - 11) + " " + by + " " + (bz + 11) + " " + still);
        // the player stands south of the foot end and looks at the bed
        lookAtBed();

        // ---- bed status by day: the countdown to the night
        waitFor(15, "the bed status by day", () -> statusKey() != null);
        String dayKey = onMain(this::statusKey);
        log("bed status by day: " + dayKey + " = " + onMain(this::statusText));
        check("hud.sleepculprits.wait".equals(dayKey), "by day the bed status is " + dayKey + ", expected the countdown");
        shot("sleepculprits_status_day");

        // ---- night: the status counts the monsters, then a click marks them
        server("time set 18000");
        Thread.sleep(3000);
        log("bed status 3 s after nightfall: " + onMain(this::statusText));
        waitFor(15, "the bed status at night", () -> "hud.sleepculprits.monsters_many".equals(statusKey()));
        log("bed status at night: " + onMain(this::statusText));
        shot("sleepculprits_status_monsters");
        clickBedUntil("the culprits to be marked", () -> markedCount() > 0);
        Thread.sleep(500);

        List<String> marked = onMain(this::markedNames);
        log("marked: " + marked);
        check(marked.contains("minecraft:zombie"), "the zombie next to the bed is not marked");
        check(marked.contains("minecraft:skeleton"), "the skeleton behind the wall is not marked");
        check(marked.contains("minecraft:creeper"), "the creeper in the cave below is not marked");
        check(!marked.contains("minecraft:zombified_piglin"), "the calm zombified piglin is marked");
        check(marked.size() == 3, "expected 3 marked monsters, got " + marked.size());
        boolean glow = onMain(this::allMarkedGlow);
        check(glow, "a marked monster is not drawn with an outline");
        int color = onMain(this::firstMarkedColor);
        check(color == 0xFF4040, String.format("outline colour is #%06X, expected #FF4040", color));
        log(String.format("outline on, colour #%06X", color));

        // a look at the scene from above, outlines through the wall and the floor
        server("tp @p " + (bx + 0.5) + " " + (by + 5) + " " + (bz + 8.5) + " 180 40");
        Thread.sleep(1500);
        shot("sleepculprits_outlines");

        // ---- all monsters gone: the all-clear line, then sleep works
        server("kill @e[type=!player]");
        waitFor(10, "the all-clear (no more marked monsters)", () -> markedCount() == 0);
        lookAtBed();
        waitFor(10, "the bed status 'ready'", () -> "hud.sleepculprits.ready".equals(statusKey()));
        log("bed status without monsters: " + onMain(this::statusText));
        shot("sleepculprits_status_ready");
        clickBedUntil("the player to sleep", () -> (Boolean) call(field(mc, "player"), "isSleeping"));
        log("the player sleeps");
        shot("sleepculprits_chat");

        // ---- the Nether: the status warns that the bed would explode (no click here)
        netherBed(3);
        waitFor(30, "the bed status in the Nether", () -> "hud.sleepculprits.explodes".equals(statusKey()));
        log("bed status in the Nether: " + onMain(this::statusText));
        shot("sleepculprits_status_nether");
    }

    // ---- gallery mode (run_test.py --gallery): nice screenshots for the Modrinth page

    private void gallery() throws Exception {
        Object player = field(mc, "player");
        bx = (int) Math.floor((Double) call(player, "getX"));
        by = 200;
        bz = (int) Math.floor((Double) call(player, "getZ"));
        int x0 = bx - 12, x1 = bx + 12, z0 = bz - 12, z1 = bz + 12;
        server("difficulty hard");
        server("weather clear");
        server("gamerule announceAdvancements false");
        server("time set 11200");
        server("fill " + x0 + " " + (by - 8) + " " + z0 + " " + x1 + " " + (by + 8) + " " + z1 + " air");
        // ground: a dirt island with grass on top and a small stone cave under the room
        server("fill " + x0 + " " + (by - 7) + " " + z0 + " " + x1 + " " + (by - 2) + " " + z1 + " dirt");
        server("fill " + x0 + " " + (by - 1) + " " + z0 + " " + x1 + " " + (by - 1) + " " + z1 + " grass_block");
        server("fill " + (bx - 1) + " " + (by - 5) + " " + (bz - 6) + " " + (bx + 1) + " " + (by - 2) + " " + (bz - 4) + " stone hollow");
        // the room: spruce walls and roof, oak floor, two windows
        // the shell runs from the floor (by - 1) to the roof (by + 4), so the room inside is by .. by + 3
        server("fill " + (bx - 3) + " " + (by - 1) + " " + (bz - 3) + " " + (bx + 3) + " " + (by + 4) + " " + (bz + 4) + " spruce_planks hollow");
        server("fill " + (bx - 2) + " " + (by - 1) + " " + (bz - 2) + " " + (bx + 2) + " " + (by - 1) + " " + (bz + 3) + " oak_planks");
        server("fill " + (bx - 3) + " " + (by + 1) + " " + (bz - 1) + " " + (bx - 3) + " " + (by + 2) + " " + bz + " glass_pane");
        server("fill " + (bx + 3) + " " + (by + 1) + " " + (bz + 1) + " " + (bx + 3) + " " + (by + 2) + " " + (bz + 2) + " glass_pane");
        server("setblock " + bx + " " + by + " " + (bz - 2) + " red_bed[part=head,facing=north]");
        server("setblock " + bx + " " + by + " " + (bz - 1) + " red_bed[part=foot,facing=north]");
        server("setblock " + (bx - 2) + " " + by + " " + (bz - 2) + " lantern");
        server("setblock " + (bx + 2) + " " + by + " " + (bz - 2) + " barrel[facing=up]");
        server("setblock " + (bx + 2) + " " + (by + 1) + " " + (bz - 2) + " lantern");
        server("setblock " + (bx - 2) + " " + by + " " + (bz + 2) + " crafting_table");
        server("setblock " + (bx + 2) + " " + by + " " + (bz + 3) + " chest[facing=west]");
        server("setblock " + bx + " " + (by + 3) + " " + bz + " lantern[hanging=true]");
        // a few trees outside for the wide shot
        server("place feature minecraft:oak " + (bx - 8) + " " + by + " " + (bz + 7));
        server("place feature minecraft:birch " + (bx + 8) + " " + by + " " + (bz - 7));
        Thread.sleep(1500);

        // 1. dusk: the countdown
        galleryLook();
        waitFor(15, "the countdown", () -> "hud.sleepculprits.wait".equals(statusKey()));
        Thread.sleep(500);
        shot("gallery_2_countdown");

        // 2. night with monsters: the status, a click, outlines through the walls and the chat list
        server("time set 18000");
        String still = "{NoAI:1b,PersistenceRequired:1b,Silent:1b}";
        server("summon zombie " + (bx - 4) + " " + by + " " + (bz - 6) + " {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[30f,0f]}");
        server("summon skeleton " + (bx + 5) + " " + by + " " + (bz - 6) + " {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[320f,0f]}");
        server("summon creeper " + (bx + 0.5) + " " + (by - 4) + " " + (bz - 4.5) + " {NoAI:1b,PersistenceRequired:1b,Silent:1b,Rotation:[180f,0f]}");
        Thread.sleep(1500);
        galleryLook();
        waitFor(15, "the monster status", () -> "hud.sleepculprits.monsters_many".equals(statusKey()));
        clickBedUntil("the culprits to be marked", () -> markedCount() > 0);
        Thread.sleep(700);
        shot("gallery_1_culprits");

        // 3. from outside: the creeper in the cave under the floor, the others behind the walls
        server("tp @p " + (bx + 9.5) + " " + (by + 6) + " " + (bz + 9.5) + " 135 28");
        Thread.sleep(2000);
        shot("gallery_3_through_walls");

        // 4. all gone: bed ready and "sweet dreams"
        server("kill @e[type=!player]");
        waitFor(10, "the all-clear", () -> markedCount() == 0);
        galleryLook();
        waitFor(10, "the ready status", () -> "hud.sleepculprits.ready".equals(statusKey()));
        Thread.sleep(500);
        shot("gallery_4_ready");

        // 5. the Nether
        netherBed(6);
        waitFor(30, "the Nether status", () -> "hud.sleepculprits.explodes".equals(statusKey()));
        Thread.sleep(6500); // let the "We Need to Go Deeper" toast slide away
        shot("gallery_5_nether");
    }

    /** Inside the room, south of the bed, looking at its foot end. */
    private void galleryLook() throws Exception {
        server("tp @p " + (bx + 0.5) + " " + by + " " + (bz + 2.5) + " 180 27");
        waitFor(20, "the crosshair on the bed", this::crosshairOnBed);
        Thread.sleep(300);
    }

    /**
     * Puts a bed on a small platform in the Nether and the player in front of it. The Nether chunks
     * only exist a while after the player arrives (longer with several clients at once), so the blocks
     * are set again until the crosshair is on the bed.
     */
    private void netherBed(int r) throws Exception {
        String in = "execute in minecraft:the_nether run ";
        server(in + "tp @a " + (bx + 0.5) + " 110 " + (bz + 3.5) + " 180 40");
        long until = System.currentTimeMillis() + 90_000;
        while (System.currentTimeMillis() < until) {
            Thread.sleep(3000);
            server(in + "fill " + (bx - r) + " 99 " + (bz - r) + " " + (bx + r) + " 105 " + (bz + r + 2) + " air");
            server(in + "fill " + (bx - r) + " 99 " + (bz - r) + " " + (bx + r) + " 99 " + (bz + r + 2) + " crimson_nylium");
            server(in + "setblock " + bx + " 100 " + bz + " red_bed[part=head,facing=north]");
            server(in + "setblock " + bx + " 100 " + (bz + 1) + " red_bed[part=foot,facing=north]");
            server(in + "tp @a " + (bx + 0.5) + " 100 " + (bz + 3.5) + " 180 40");
            Thread.sleep(1500);
            if (onMain(this::crosshairOnBed)) {
                return;
            }
            log("Nether bed not in view yet, setting it again");
        }
        throw new IllegalStateException("timed out building the bed in the Nether");
    }

    /** Makes the (hidden) window bigger, for sharper gallery pictures. */
    private void resizeWindow(int w, int h) throws Exception {
        onMain(() -> {
            ClassLoader wl = call(mc, "getWindow").getClass().getClassLoader();
            try {
                Class.forName("org.lwjgl.glfw.GLFW", true, wl).getMethod("glfwSetWindowSize", long.class, int.class, int.class)
                        .invoke(null, windowHandle(), w, h);
            } catch (Throwable glfwFailed) {
                Class.forName("org.lwjgl.sdl.SDLVideo", true, wl).getMethod("SDL_SetWindowSize", long.class, int.class, int.class)
                        .invoke(null, windowHandle(), w, h);
            }
            return null;
        });
        log("window resized to " + w + "x" + h);
    }

    // ---- looking and clicking

    private void lookAtBed() throws Exception {
        server("tp @p " + (bx + 0.5) + " " + by + " " + (bz + 3.5) + " 180 40");
        waitFor(20, "the crosshair on the bed", this::crosshairOnBed);
        Thread.sleep(300);
    }

    private boolean crosshairOnBed() throws Exception {
        Object hit = field(mc, "hitResult");
        if (hit == null || !hit.getClass().getSimpleName().equals("BlockHitResult")) {
            return false;
        }
        Object pos = call(hit, "getBlockPos");
        Object state = find(field(mc, "level").getClass(), "getBlockState", 1).invoke(field(mc, "level"), pos);
        return String.valueOf(state).contains("_bed");
    }

    /** Right-clicks the bed again every few seconds until the check holds (a click can get lost). */
    private void clickBedUntil(String what, Check check) throws Exception {
        for (int attempt = 1; attempt <= 5; attempt++) {
            waitFor(20, "the crosshair on the bed", this::crosshairOnBed);
            log("clicking the bed (attempt " + attempt + ")");
            onMain(() -> call(mc, "startUseItem"));
            long until = System.currentTimeMillis() + 4000;
            while (System.currentTimeMillis() < until) {
                if (onMain(check::ok)) {
                    return;
                }
                Thread.sleep(250);
            }
        }
        throw new IllegalStateException("timed out waiting for " + what + " after 5 clicks");
    }

    // ---- what the mod sees

    private String statusKey() throws Exception {
        net.minecraft.network.chat.Component line = com.erikedits.sleepculprits.BedStatus.line();
        if (line == null) {
            return null;
        }
        Object contents = line.getContents();
        Method key = find(contents.getClass(), "getKey", 0);
        return key == null ? "?" : String.valueOf(key.invoke(contents));
    }

    private String statusText() throws Exception {
        net.minecraft.network.chat.Component line = com.erikedits.sleepculprits.BedStatus.line();
        return line == null ? "none" : line.getString();
    }

    private List<Object> entities() throws Exception {
        List<Object> list = new ArrayList<>();
        for (Object e : (Iterable<?>) call(field(mc, "level"), "entitiesForRendering")) {
            list.add(e);
        }
        return list;
    }

    private int markedCount() throws Exception {
        int n = 0;
        for (Object e : entities()) {
            if (SleepCulprits.isCulprit((net.minecraft.world.entity.Entity) e)) {
                n++;
            }
        }
        return n;
    }

    private List<String> markedNames() throws Exception {
        List<String> names = new ArrayList<>();
        for (Object e : entities()) {
            if (SleepCulprits.isCulprit((net.minecraft.world.entity.Entity) e)) {
                Object type = call(e, "getType");
                String id = String.valueOf(call(type, "getDescriptionId")).replace("entity.minecraft.", "minecraft:");
                names.add(id);
            }
        }
        return names;
    }

    private boolean allMarkedGlow() throws Exception {
        Method should = find(mc.getClass(), "shouldEntityAppearGlowing", 1);
        for (Object e : entities()) {
            if (SleepCulprits.isCulprit((net.minecraft.world.entity.Entity) e) && !(Boolean) should.invoke(mc, e)) {
                return false;
            }
        }
        return true;
    }

    private int firstMarkedColor() throws Exception {
        for (Object e : entities()) {
            if (SleepCulprits.isCulprit((net.minecraft.world.entity.Entity) e)) {
                return (Integer) call(e, "getTeamColor");
            }
        }
        return -1;
    }

    // ---- game helpers (the same tricks as the JustQuests pack tester)

    private void server(String command) throws Exception {
        Object srv = call(mc, "getSingleplayerServer");
        if (srv == null) {
            throw new IllegalStateException("no integrated server");
        }
        Method execute = null;
        for (Method m : srv.getClass().getMethods()) {
            if (m.getName().equals("execute") && m.getParameterCount() == 1 && m.getParameterTypes()[0] == Runnable.class) {
                execute = m;
            }
        }
        CompletableFuture<Void> done = new CompletableFuture<>();
        execute.invoke(srv, (Runnable) () -> {
            try {
                Object commands = call(srv, "getCommands");
                Object source = call(srv, "createCommandSourceStack");
                find(commands.getClass(), "performPrefixedCommand", 2).invoke(commands, source, command);
                done.complete(null);
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        done.get(30, TimeUnit.SECONDS);
        log("command: /" + command);
        Thread.sleep(100);
    }

    private Object loadingOverlay() throws Exception {
        Field f = findField(mc.getClass(), "overlay");
        if (f != null) {
            return f.get(mc);
        }
        Object gui = field(mc, "gui");
        Field g = findField(gui.getClass(), "overlay");
        return g == null ? null : g.get(gui);
    }

    private Object screen() throws Exception {
        Field f = findField(mc.getClass(), "screen");
        if (f != null) {
            return f.get(mc);
        }
        return call(field(mc, "gui"), "screen");
    }

    private String screenName() {
        try {
            Object s = screen();
            return s == null ? "none" : s.getClass().getName();
        } catch (Exception e) {
            return "?";
        }
    }

    private boolean inWorld() throws Exception {
        return onMain(() -> field(mc, "player") != null && field(mc, "level") != null && screen() == null);
    }

    private boolean press(Object screen, String key) throws Exception {
        for (Object child : (List<?>) call(screen, "children")) {
            Method gm = find(child.getClass(), "getMessage", 0);
            if (gm == null) {
                continue;
            }
            Object contents = call(gm.invoke(child), "getContents");
            Method km = contents == null ? null : find(contents.getClass(), "getKey", 0);
            if (km == null || !key.equals(km.invoke(contents))) {
                continue;
            }
            Method p0 = find(child.getClass(), "onPress", 0);
            if (p0 != null) {
                p0.invoke(child);
            } else {
                Object info = cls("net.minecraft.client.input.MouseButtonInfo").getConstructor(int.class, int.class).newInstance(0, 0);
                find(child.getClass(), "onPress", 1).invoke(child, info);
            }
            log("pressed " + key);
            return true;
        }
        return false;
    }

    private void hideWindow() {
        try {
            long until = System.currentTimeMillis() + 600_000;
            while (System.currentTimeMillis() < until) {
                try {
                    if (call(mc, "getWindow") != null && windowHandle() != 0) {
                        break;
                    }
                } catch (Exception notYet) {
                    // no window yet
                }
                Thread.sleep(100);
            }
            onMain(() -> {
                ClassLoader wl = call(mc, "getWindow").getClass().getClassLoader();
                boolean sdl = false;
                try {
                    Class<?> init = Class.forName("org.lwjgl.sdl.SDLInit", true, wl);
                    int video = init.getField("SDL_INIT_VIDEO").getInt(null);
                    sdl = ((Integer) init.getMethod("SDL_WasInit", int.class).invoke(null, video) & video) != 0;
                } catch (Throwable noSdl) {
                    // GLFW
                }
                if (sdl) {
                    Class.forName("org.lwjgl.sdl.SDLVideo", true, wl).getMethod("SDL_HideWindow", long.class).invoke(null, windowHandle());
                } else {
                    Class.forName("org.lwjgl.glfw.GLFW", true, wl).getMethod("glfwHideWindow", long.class).invoke(null, windowHandle());
                }
                return null;
            });
            log("window hidden");
        } catch (Exception e) {
            log("could not hide the window: " + e);
        }
    }

    private long windowHandle() throws Exception {
        Object w = call(mc, "getWindow");
        Method m = find(w.getClass(), "handle", 0);
        if (m == null || m.getReturnType() != long.class) {
            m = find(w.getClass(), "getWindow", 0);
        }
        return (Long) m.invoke(w);
    }

    private void shot(String name) {
        try {
            String file = name + ".png";
            onMain(() -> {
                Class<?> sc = cls("net.minecraft.client.Screenshot");
                Method best = null;
                for (Method m : sc.getDeclaredMethods()) {
                    if (!m.getName().equals("grab") || !Modifier.isStatic(m.getModifiers())) {
                        continue;
                    }
                    boolean hasName = false;
                    for (Class<?> p : m.getParameterTypes()) {
                        if (p == String.class) {
                            hasName = true;
                        }
                    }
                    if (best == null || hasName) {
                        best = m;
                    }
                }
                Object[] a = new Object[best.getParameterCount()];
                Class<?>[] types = best.getParameterTypes();
                for (int i = 0; i < a.length; i++) {
                    Class<?> t = types[i];
                    if (t == File.class) {
                        a[i] = field(mc, "gameDirectory");
                    } else if (t == String.class) {
                        a[i] = file;
                    } else if (t == int.class) {
                        a[i] = 1;
                    } else if (Consumer.class.isAssignableFrom(t)) {
                        a[i] = (Consumer<Object>) c -> { };
                    } else {
                        Method rt = find(mc.getClass(), "getMainRenderTarget", 0);
                        a[i] = rt != null ? rt.invoke(mc) : call(field(mc, "gameRenderer"), "mainRenderTarget");
                    }
                }
                best.setAccessible(true);
                best.invoke(null, a);
                return null;
            });
            log("screenshot " + file);
            Thread.sleep(800);
        } catch (Throwable t) {
            log("screenshot " + name + " failed: " + t);
        }
    }

    // ---- reflection, threads, logging

    private Class<?> cls(String name) throws ClassNotFoundException {
        return Class.forName(name, true, loader);
    }

    private static Field findField(Class<?> c, String name) {
        for (; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
                // look further up
            }
        }
        return null;
    }

    private static Object field(Object o, String name) throws Exception {
        Field f = findField(o.getClass(), name);
        if (f == null) {
            throw new NoSuchFieldException(o.getClass().getName() + "." + name);
        }
        return f.get(o);
    }

    private static Method find(Class<?> c, String name, int params) {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            for (Method m : k.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == params) {
                    m.setAccessible(true);
                    return m;
                }
            }
        }
        for (Method m : c.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == params) {
                return m;
            }
        }
        return null;
    }

    private static Object call(Object o, String name) throws Exception {
        Method m = find(o.getClass(), name, 0);
        if (m == null) {
            throw new NoSuchMethodException(o.getClass().getName() + "." + name + "()");
        }
        return m.invoke(o);
    }

    private int mainWait = 30;

    private <T> T onMain(Callable<T> task) throws Exception {
        CompletableFuture<T> f = new CompletableFuture<>();
        Method execute = null;
        for (Class<?> k = mc.getClass(); k != null && execute == null; k = k.getSuperclass()) {
            for (Method m : k.getMethods()) {
                if (m.getName().equals("execute") && m.getParameterCount() == 1 && m.getParameterTypes()[0] == Runnable.class) {
                    execute = m;
                }
            }
        }
        execute.invoke(mc, (Runnable) () -> {
            try {
                f.complete(task.call());
            } catch (Throwable t) {
                f.completeExceptionally(t);
            }
        });
        try {
            return f.get(mainWait, TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException e) {
            Throwable c = e.getCause();
            if (c instanceof java.lang.reflect.InvocationTargetException && c.getCause() != null) {
                c = c.getCause();
            }
            if (c instanceof Exception ex) {
                throw ex;
            }
            throw new RuntimeException(c);
        }
    }

    private interface Check {
        boolean ok() throws Exception;
    }

    private void waitFor(int seconds, String what, Check check) throws Exception {
        long until = System.currentTimeMillis() + seconds * 1000L;
        Exception last = null;
        while (System.currentTimeMillis() < until) {
            try {
                if (onMain(check::ok)) {
                    return;
                }
                last = null;
            } catch (Exception e) {
                last = e;
            }
            Thread.sleep(250);
        }
        throw new IllegalStateException("timed out waiting for " + what + (last == null ? "" : ", last error " + last));
    }

    private void check(boolean ok, String message) {
        if (!ok) {
            failures.add(message);
            log("CHECK FAILED: " + message);
        }
    }

    private void log(String line) {
        System.out.println("[SLEEPTEST] " + line);
        if (result == null) {
            return;
        }
        try {
            Files.writeString(result, line + System.lineSeparator(), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception ignored) {
            // logging only
        }
    }
}

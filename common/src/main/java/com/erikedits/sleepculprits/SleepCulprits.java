package com.erikedits.sleepculprits;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Client-side core of Sleep Culprits. When the server refuses to let the player sleep
 * because monsters are nearby, this finds those monsters the same way the server does
 * (a box of 8 x 5 x 8 blocks around the bed), outlines them through walls and lists
 * them in chat. While the outline is active it keeps watching the bed and says so
 * once every monster is gone.
 *
 * Everything here uses only vanilla code that is the same from 1.21.1 to 26.x, so the
 * file is shared by every Fabric and NeoForge build.
 */
public final class SleepCulprits {
    public static final String MOD_ID = "sleepculprits";

    /** The vanilla message "You may not rest now; there are monsters nearby". */
    private static final String NOT_SAFE_KEY = "block.minecraft.bed.not_safe";
    /** Half size of the box the server searches (ServerPlayer#startSleepInBed). */
    private static final double BOX_XZ = 8.0;
    private static final double BOX_Y = 5.0;
    /** Client positions lag a little behind the server, so the box is a bit larger. */
    private static final double SLACK = 0.5;
    /** By name, since the EntityType field is called differently in 26.x. */
    private static final String ZOMBIFIED_PIGLIN = "entity.minecraft.zombified_piglin";
    private static final int RESCAN_TICKS = 10;
    private static final int MAX_LISTED = 6;
    private static final String[] ARROWS = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};

    private static final Set<Integer> culprits = new HashSet<>();
    private static BlockPos bed;
    private static ClientLevel trackedLevel;
    private static long ticksLeft;
    private static long ticks;
    private static long lastTriggerTick = -1;

    private SleepCulprits() {
    }

    // ------------------------------------------------------------------ hooks

    /** Called for every system message and action bar text the server sends. */
    public static void onServerMessage(Component message) {
        if (message == null || !isNotSafeMessage(message)) {
            return;
        }
        if (lastTriggerTick == ticks) {
            return; // the same message can reach more than one hook
        }
        lastTriggerTick = ticks;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) {
            return;
        }
        Config config = Config.get();
        BlockPos bedPos = findBed(mc, player, level);
        List<Monster> found = scan(level, player, bedPos);

        culprits.clear();
        for (Monster monster : found) {
            culprits.add(monster.getId());
        }
        bed = bedPos;
        trackedLevel = level;
        ticksLeft = Math.max(1, config.highlightSeconds) * 20L;

        if (config.listInChat) {
            Compat.chat(player, describe(player, found));
        }
    }

    /** Called at the end of every client tick. */
    public static void tick() {
        ticks++;
        BedStatus.tick(ticks);
        if (culprits.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || level != trackedLevel) {
            stop();
            return;
        }
        if (--ticksLeft <= 0) {
            stop();
            return;
        }
        if (ticks % RESCAN_TICKS != 0) {
            return;
        }
        // Monsters that left the box or died no longer block sleep; new ones do.
        culprits.clear();
        for (Monster monster : scan(level, player, bed)) {
            culprits.add(monster.getId());
        }
        if (culprits.isEmpty()) {
            stop();
            if (Config.get().allClearMessage) {
                Compat.chat(player, prefix().append(text("message.sleepculprits.all_clear",
                        "No more monsters near your bed. Sweet dreams!").withStyle(ChatFormatting.GREEN)));
            }
        }
    }

    /** Whether the entity should get an outline right now. */
    public static boolean isCulprit(Entity entity) {
        return !culprits.isEmpty() && entity != null && entity.level() == trackedLevel && culprits.contains(entity.getId());
    }

    public static int outlineColor() {
        return Config.get().outlineColor;
    }

    // ------------------------------------------------------------------ logic

    private static void stop() {
        culprits.clear();
        bed = null;
        trackedLevel = null;
    }

    private static boolean isNotSafeMessage(Component message) {
        if (containsKey(message, 0)) {
            return true;
        }
        // Some servers translate the message themselves before sending it.
        String translated = I18n.get(NOT_SAFE_KEY);
        String text = message.getString();
        return !translated.equals(NOT_SAFE_KEY) && text.contains(translated)
                || text.contains("You may not rest now; there are monsters nearby");
    }

    private static boolean containsKey(Component component, int depth) {
        if (depth > 8) {
            return false;
        }
        if (component.getContents() instanceof TranslatableContents translatable && NOT_SAFE_KEY.equals(translatable.getKey())) {
            return true;
        }
        for (Component sibling : component.getSiblings()) {
            if (containsKey(sibling, depth + 1)) {
                return true;
            }
        }
        return false;
    }

    /** The bed the player just clicked: the one under the crosshair, else the nearest one. */
    private static BlockPos findBed(Minecraft mc, LocalPlayer player, ClientLevel level) {
        HitResult hit = mc.hitResult;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = blockHit.getBlockPos();
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.BEDS)) {
                return headOf(pos, state);
            }
        }
        BlockPos center = player.blockPosition();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-6, -3, -6), center.offset(6, 3, 6))) {
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.BEDS)) {
                double distance = pos.distSqr(center);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = headOf(pos.immutable(), state);
                }
            }
        }
        return best != null ? best : center;
    }

    /** The server measures from the head half of the bed. */
    static BlockPos headOf(BlockPos pos, BlockState state) {
        if (state.hasProperty(BlockStateProperties.BED_PART) && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                && state.getValue(BlockStateProperties.BED_PART) == BedPart.FOOT) {
            Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            return pos.relative(facing);
        }
        return pos;
    }

    static List<Monster> scan(ClientLevel level, LocalPlayer player, BlockPos bedPos) {
        Vec3 c = Vec3.atBottomCenterOf(bedPos);
        AABB box = new AABB(c.x - BOX_XZ, c.y - BOX_Y, c.z - BOX_XZ, c.x + BOX_XZ, c.y + BOX_Y, c.z + BOX_XZ).inflate(SLACK);
        List<Monster> list = new ArrayList<>(level.getEntitiesOfClass(Monster.class, box,
                monster -> monster.isAlive() && preventsRest(monster)));
        list.sort(Comparator.comparingDouble(monster -> monster.distanceToSqr(player)));
        return list;
    }

    /** Mirrors Monster#isPreventingPlayerRest: zombified piglins only count while angry. */
    private static boolean preventsRest(Monster monster) {
        if (ZOMBIFIED_PIGLIN.equals(monster.getType().getDescriptionId())) {
            return monster.isAggressive();
        }
        return true;
    }

    // ------------------------------------------------------------------ chat text

    private static Component describe(LocalPlayer player, List<Monster> found) {
        MutableComponent line = prefix();
        if (found.isEmpty()) {
            return line.append(text("message.sleepculprits.none_seen",
                    "The server says monsters are near your bed, but none are in sight. They may be hiding in a wall or a cave below.")
                    .withStyle(ChatFormatting.GRAY));
        }
        line.append(found.size() == 1
                ? text("message.sleepculprits.found_one", "1 monster keeps you awake (outlined):").withStyle(ChatFormatting.RED)
                : text("message.sleepculprits.found_many", "%s monsters keep you awake (outlined):", found.size()).withStyle(ChatFormatting.RED));
        int listed = Math.min(MAX_LISTED, found.size());
        for (int i = 0; i < listed; i++) {
            line.append(Component.literal(i == 0 ? " " : ", ").withStyle(ChatFormatting.GRAY));
            line.append(entry(player, found.get(i)));
        }
        if (found.size() > listed) {
            line.append(Component.literal(" ").append(text("message.sleepculprits.more", "+%s more", found.size() - listed))
                    .withStyle(ChatFormatting.GRAY));
        }
        return line;
    }

    private static Component entry(LocalPlayer player, Monster monster) {
        double dx = monster.getX() - player.getX();
        double dy = monster.getY() - player.getY();
        double dz = monster.getZ() - player.getZ();
        int distance = (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));

        // Direction relative to where the player looks: yaw 0 faces +Z, +90 faces -X.
        float targetYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
        float relative = Mth.wrapDegrees(targetYaw - player.getYRot());
        int index = Math.floorMod(Math.round(relative / 45.0f), 8);

        MutableComponent entry = Component.empty();
        entry.append(monster.getName().copy().withStyle(ChatFormatting.YELLOW));
        StringBuilder detail = new StringBuilder(" ").append(ARROWS[index]).append(' ').append(distance).append('m');
        int height = (int) Math.round(dy);
        if (height <= -2) {
            detail.append(" \u25BC").append(-height);
        } else if (height >= 2) {
            detail.append(" \u25B2").append(height);
        }
        entry.append(Component.literal(detail.toString()).withStyle(ChatFormatting.WHITE));
        return entry;
    }

    private static MutableComponent prefix() {
        return Component.literal("[").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal("Sleep Culprits").withStyle(ChatFormatting.GOLD))
                .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Translated text with an English fallback, for Fabric installs without Fabric API. */
    static MutableComponent text(String key, String fallback, Object... args) {
        return Component.translatableWithFallback(key, fallback, args);
    }
}

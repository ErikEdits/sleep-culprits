package com.erikedits.sleepculprits;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * A short line under the crosshair while the player looks at a bed: whether it works in this
 * dimension, how long until night, how many monsters keep the player awake, or that the bed is ready.
 * It is worked out a few times a second in the client tick; the HUD mixins only draw it.
 */
public final class BedStatus {
    private static final int UPDATE_TICKS = 4;
    /**
     * The times of day in which vanilla lets you sleep: it must be dark enough, which in clear weather
     * is 12542 to 23459 and in rain 12010 to 23991; in a thunderstorm you can always sleep. The client's
     * own sky darkness is not kept up to date, so the time of day is used instead.
     */
    private static final long NIGHT_CLEAR = 12542;
    private static final long MORNING_CLEAR = 23460;
    private static final long NIGHT_RAIN = 12010;
    private static final long MORNING_RAIN = 23992;
    /** The clock counts as stopped when it does not move for this many ticks (doDaylightCycle off). */
    private static final int FROZEN_TICKS = 40;

    private static Component line;
    private static long lastDayTime = Long.MIN_VALUE;
    private static long lastClockMove;

    private BedStatus() {
    }

    /** The line to draw this frame, or null. The HUD mixins skip it while F1 hides the HUD. */
    public static Component line() {
        return line;
    }

    /** Where the line goes: centred, a little below the crosshair. */
    public static int y(int guiHeight) {
        return guiHeight / 2 + 12;
    }

    static void tick(long ticks) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) {
            line = null;
            lastDayTime = Long.MIN_VALUE;
            return;
        }
        long dayTime = Compat.dayTime(level);
        if (dayTime != lastDayTime) {
            lastDayTime = dayTime;
            lastClockMove = ticks;
        }
        if (ticks % UPDATE_TICKS != 0) {
            return;
        }
        line = compute(mc, player, level, dayTime, ticks - lastClockMove > FROZEN_TICKS);
    }

    private static Component compute(Minecraft mc, LocalPlayer player, ClientLevel level, long dayTime, boolean clockStopped) {
        if (!Config.get().bedStatus || player.isSpectator() || player.isSleeping()) {
            return null;
        }
        HitResult hit = mc.hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos pos = blockHit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(BlockTags.BEDS)) {
            return null;
        }

        // The same order as the server's checks: dimension, time of day, monsters.
        if (level.dimension() == Level.NETHER || level.dimension() == Level.END) {
            return SleepCulprits.text("hud.sleepculprits.explodes", "\u26A0 Beds explode in this dimension!")
                    .withStyle(ChatFormatting.RED);
        }
        long now = Math.floorMod(dayTime, 24000L);
        boolean rain = level.isRaining();
        long start = rain ? NIGHT_RAIN : NIGHT_CLEAR;
        long end = rain ? MORNING_RAIN : MORNING_CLEAR;
        boolean night = level.isThundering() || (now >= start && now < end);
        if (!night) {
            if (clockStopped) {
                return SleepCulprits.text("hud.sleepculprits.not_night", "\u263D You can only sleep at night")
                        .withStyle(ChatFormatting.GRAY);
            }
            long wait = Math.floorMod(start - now, 24000L);
            long seconds = Math.max(1, wait / 20);
            String time = String.format("%d:%02d", seconds / 60, seconds % 60);
            return SleepCulprits.text("hud.sleepculprits.wait", "\u263D Night falls in ~%s", time)
                    .withStyle(ChatFormatting.YELLOW);
        }
        if (!player.isCreative()) {
            int monsters = SleepCulprits.scan(level, player, SleepCulprits.headOf(pos, state)).size();
            if (monsters == 1) {
                return SleepCulprits.text("hud.sleepculprits.monsters_one", "\u26A0 1 monster nearby").withStyle(ChatFormatting.RED);
            }
            if (monsters > 1) {
                return SleepCulprits.text("hud.sleepculprits.monsters_many", "\u26A0 %s monsters nearby", monsters)
                        .withStyle(ChatFormatting.RED);
            }
        }
        return SleepCulprits.text("hud.sleepculprits.ready", "\u263E Your bed is ready").withStyle(ChatFormatting.GREEN);
    }
}

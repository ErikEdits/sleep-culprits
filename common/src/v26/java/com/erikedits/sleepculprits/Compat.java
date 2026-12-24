package com.erikedits.sleepculprits;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** The few calls that differ between 1.21.x and 26.x: this is the 26.x side. */
final class Compat {
    private Compat() {
    }

    static void chat(LocalPlayer player, Component message) {
        player.sendSystemMessage(message);
    }

    /** Time of day in ticks (0 = sunrise, 24000 a full day); 26.x keeps it in the world clock. */
    static long dayTime(Level level) {
        return level.getOverworldClockTime();
    }
}

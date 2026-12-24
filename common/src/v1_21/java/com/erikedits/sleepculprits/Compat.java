package com.erikedits.sleepculprits;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

/** The few calls that differ between 1.21.x and 26.x: this is the 1.21.x side. */
final class Compat {
    private Compat() {
    }

    static void chat(LocalPlayer player, Component message) {
        player.displayClientMessage(message, false);
    }

    /** Time of day in ticks (0 = sunrise, 24000 a full day). */
    static long dayTime(Level level) {
        return level.getDayTime();
    }
}

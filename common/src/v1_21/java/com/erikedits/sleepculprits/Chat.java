package com.erikedits.sleepculprits;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** Chat output for 1.21.x, where the method is displayClientMessage. */
final class Chat {
    private Chat() {
    }

    static void show(LocalPlayer player, Component message) {
        player.displayClientMessage(message, false);
    }
}

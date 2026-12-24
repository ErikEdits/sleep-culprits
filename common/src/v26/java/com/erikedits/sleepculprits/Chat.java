package com.erikedits.sleepculprits;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** Chat output for 26.x, where displayClientMessage became sendSystemMessage. */
final class Chat {
    private Chat() {
    }

    static void show(LocalPlayer player, Component message) {
        player.sendSystemMessage(message);
    }
}

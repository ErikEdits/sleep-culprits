package com.erikedits.sleepculprits.mixin;

import com.erikedits.sleepculprits.SleepCulprits;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatListener.class)
public abstract class ChatListenerMixin {
    /** Chat and, up to 1.21.11, action bar messages from the server. */
    @Inject(method = "handleSystemMessage", at = @At("HEAD"))
    private void sleepculprits$systemMessage(Component message, boolean overlay, CallbackInfo ci) {
        SleepCulprits.onServerMessage(message);
    }

    /** Action bar messages from 26.1 on; this method does not exist before. */
    @Inject(method = "handleOverlay", at = @At("HEAD"), require = 0, expect = 0)
    private void sleepculprits$overlayMessage(Component message, CallbackInfo ci) {
        SleepCulprits.onServerMessage(message);
    }
}

package com.erikedits.sleepculprits.mixin;

import com.erikedits.sleepculprits.test.Driver;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Test builds only (-PsleepTest): starts the in-game test driver with the first client tick. */
@Mixin(Minecraft.class)
public abstract class TestStartMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void sleepculprits$startTest(CallbackInfo ci) {
        Driver.start();
    }
}

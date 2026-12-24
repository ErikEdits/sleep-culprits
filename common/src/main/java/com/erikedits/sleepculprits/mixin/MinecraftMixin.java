package com.erikedits.sleepculprits.mixin;

import com.erikedits.sleepculprits.SleepCulprits;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    /** Outlines the monsters that keep the player awake, also through walls. */
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void sleepculprits$outline(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (SleepCulprits.isCulprit(entity)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void sleepculprits$tick(CallbackInfo ci) {
        SleepCulprits.tick();
    }
}

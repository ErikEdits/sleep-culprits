package com.erikedits.sleepculprits.mixin;

import com.erikedits.sleepculprits.SleepCulprits;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    /** The outline takes the entity's team colour, so culprits get the configured one. */
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void sleepculprits$outlineColor(CallbackInfoReturnable<Integer> cir) {
        if (SleepCulprits.isCulprit((Entity) (Object) this)) {
            cir.setReturnValue(SleepCulprits.outlineColor());
        }
    }
}

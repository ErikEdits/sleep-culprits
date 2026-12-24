package com.erikedits.sleepculprits.mixin;

import com.erikedits.sleepculprits.BedStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bed status line, 26.2 and 26.3: the HUD is collected in Hud#extractRenderState. */
@Mixin(Hud.class)
public abstract class HudMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void sleepculprits$bedStatus(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
        Component line = BedStatus.line();
        if (line != null) {
            graphics.centeredText(Minecraft.getInstance().font, line, graphics.guiWidth() / 2,
                    BedStatus.y(graphics.guiHeight()), 0xFFFFFFFF);
        }
    }
}

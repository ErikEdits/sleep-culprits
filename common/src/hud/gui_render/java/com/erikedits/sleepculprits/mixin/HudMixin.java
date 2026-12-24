package com.erikedits.sleepculprits.mixin;

import com.erikedits.sleepculprits.BedStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bed status line, 1.21.x: the HUD is drawn in Gui#render. */
@Mixin(Gui.class)
public abstract class HudMixin {
    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V", at = @At("TAIL"))
    private void sleepculprits$bedStatus(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
        Component line = BedStatus.line();
        if (line != null && !Minecraft.getInstance().options.hideGui) {
            graphics.drawCenteredString(Minecraft.getInstance().font, line, graphics.guiWidth() / 2,
                    BedStatus.y(graphics.guiHeight()), 0xFFFFFFFF);
        }
    }
}

package gtnhqol.ingameinfo.fabric.mixin;

import net.minecraft.client.gui.Gui;
//#if <=1.21.1
import gtnhqol.ingameinfo.hud.Hud;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//#endif
//#if 1.21.1
import net.minecraft.client.DeltaTracker;
//#endif
import org.spongepowered.asm.mixin.Mixin;

/**
 * Draws the HUD under the action bar, scoreboard and chat, as GTNH does. From 26.1 Fabric's HUD element registry does
 * it instead.
 */
@Mixin(Gui.class)
public class HudOrderMixin {

    //#if 1.20.1
    // where the action bar's text is first read, right after the F3 screen; the scoreboard and the chat come later
    @Inject(method = "render", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/Gui;overlayMessageString:Lnet/minecraft/network/chat/Component;",
            ordinal = 0))
    private void ingameinfoxml$hud(GuiGraphics graphics, float partialTick, CallbackInfo info) {
        Hud.render(graphics);
    }
    //#elif 1.21.1
    // the first of the scoreboard, action bar, titles and chat, in that order here
    @Inject(method = "renderScoreboardSidebar", at = @At("HEAD"))
    private void ingameinfoxml$hud(GuiGraphics graphics, DeltaTracker delta, CallbackInfo info) {
        Hud.render(graphics);
    }
    //#endif
}

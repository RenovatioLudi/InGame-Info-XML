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

/** Draws the HUD under the chat, as GTNH does. From 26.1 Fabric's HUD element registry does it instead. */
@Mixin(Gui.class)
public class ChatMixin {

    //#if 1.20.1
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/ChatComponent;render(Lnet/minecraft/client/gui/GuiGraphics;III)V"))
    private void ingameinfoxml$hud(GuiGraphics graphics, float partialTick, CallbackInfo info) {
        Hud.render(graphics);
    }
    //#elif 1.21.1
    @Inject(method = "renderChat", at = @At("HEAD"))
    private void ingameinfoxml$hud(GuiGraphics graphics, DeltaTracker delta, CallbackInfo info) {
        Hud.render(graphics);
    }
    //#endif
}

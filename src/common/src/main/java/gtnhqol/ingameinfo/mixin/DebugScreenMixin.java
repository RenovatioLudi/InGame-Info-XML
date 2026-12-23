package gtnhqol.ingameinfo.mixin;

import gtnhqol.ingameinfo.Config;
import net.minecraft.client.gui.components.DebugScreenOverlay;
//#if <=1.21.1
import net.minecraft.client.gui.GuiGraphics;
//#else
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With "replaceDebug" the F3 overlay is not drawn while the HUD shows (InGame Info XML, handler/Ticker.java:21-26). */
@Mixin(DebugScreenOverlay.class)
public class DebugScreenMixin {

    //#if <=1.21.1
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void ingameinfoxml$hide(GuiGraphics graphics, CallbackInfo info) {
    //#else
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void ingameinfoxml$hide(GuiGraphicsExtractor graphics, CallbackInfo info) {
    //#endif
        if (Config.SHOW_HUD.getBoolean() && Config.REPLACE_DEBUG.getBoolean()) info.cancel();
    }
}

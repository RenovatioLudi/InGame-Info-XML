package gtnhqol.ingameinfo.mixin;

import gtnhqol.ingameinfo.Compat;
import gtnhqol.ingameinfo.Config;
import net.minecraft.client.Minecraft;
//#if <=26.3
import net.minecraft.client.gui.components.DebugScreenOverlay;
//#else
import net.minecraft.client.gui.components.debug.DebugColumn;
//#endif
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * With "replaceDebug" the F3 text is not drawn while the HUD shows (InGame Info XML, handler/Ticker.java:21-26). The
 * graphs and the profiler pie chart stay: 1.7.10 draws them apart from the text the original cancels.
 */
//#if <=26.3
@Mixin(DebugScreenOverlay.class)
//#else
@Mixin(DebugColumn.class)
//#endif
public class DebugScreenMixin {

    // Where each version draws the F3 text, both columns.
    //#if <=1.21.1
    @Inject(method = "renderLines", at = @At("HEAD"), cancellable = true)
    //#elif <=26.3
    @Inject(method = "extractLines", at = @At("HEAD"), cancellable = true)
    //#else
    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    //#endif
    private void ingameinfoxml$hide(CallbackInfo info) {
        // Only with F3 open: the game also comes here for the lines set to always show, and the HUD is not there then.
        if (Config.SHOW_HUD.getBoolean() && Config.REPLACE_DEBUG.getBoolean()
                && Compat.debugOpen(Minecraft.getInstance())) {
            info.cancel();
        }
    }
}

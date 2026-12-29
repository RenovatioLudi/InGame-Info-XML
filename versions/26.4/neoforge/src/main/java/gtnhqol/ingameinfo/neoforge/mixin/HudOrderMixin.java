package gtnhqol.ingameinfo.neoforge.mixin;

import gtnhqol.ingameinfo.hud.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the HUD under the scoreboard, action bar, titles and chat, as GTNH does. NeoForge renamed its HUD layer classes
 * during the 26.4 betas, so instead of a layer this hooks the vanilla method that draws the scoreboard sidebar, the
 * first of those, which the builds on both sides of the rename have.
 */
@Mixin(net.minecraft.client.gui.Hud.class)
public class HudOrderMixin {

    @Inject(method = "extractScoreboardSidebar", at = @At("HEAD"))
    private void ingameinfoxml$hud(GuiGraphicsExtractor graphics, CallbackInfo info) {
        Hud.render(graphics);
    }
}

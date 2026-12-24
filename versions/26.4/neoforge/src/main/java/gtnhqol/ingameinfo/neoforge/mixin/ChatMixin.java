package gtnhqol.ingameinfo.neoforge.mixin;

import gtnhqol.ingameinfo.hud.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Draws the HUD under the chat, as GTNH does. NeoForge renamed its HUD layer classes during the 26.4 betas, so instead
 * of a layer this hooks the vanilla method that draws the chat, which the builds on both sides of the rename have. The
 * chat starts a new stratum itself, so it is drawn over the text.
 */
@Mixin(net.minecraft.client.gui.Hud.class)
public class ChatMixin {

    @Inject(method = "extractChat", at = @At("HEAD"))
    private void ingameinfoxml$hud(GuiGraphicsExtractor graphics, CallbackInfo info) {
        Hud.render(graphics);
    }
}

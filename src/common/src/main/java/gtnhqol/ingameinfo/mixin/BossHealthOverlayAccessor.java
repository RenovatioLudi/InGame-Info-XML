package gtnhqol.ingameinfo.mixin;

import java.util.Map;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The boss bars on screen, so the text beside a minimap can stay below them. */
@Mixin(BossHealthOverlay.class)
public interface BossHealthOverlayAccessor {

    @Accessor("events")
    Map<?, ?> ingameinfoxml$events();
}

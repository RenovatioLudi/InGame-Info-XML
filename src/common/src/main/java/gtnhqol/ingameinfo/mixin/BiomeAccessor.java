package gtnhqol.ingameinfo.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The height adjusted temperature, for {localtemperature}. */
@Mixin(Biome.class)
public interface BiomeAccessor {

    @Invoker("getHeightAdjustedTemperature")
    //#if <=1.21.1
    float ingameinfoxml$temperature(BlockPos pos);
    //#else
    float ingameinfoxml$temperature(BlockPos pos, int seaLevel);
    //#endif
}

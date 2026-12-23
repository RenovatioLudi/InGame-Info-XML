package gtnhqol.ingameinfo.smoketest;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod("ingameinfoxml_smoketest")
public final class IgiSmokeForge {
    public IgiSmokeForge() {
        if (FMLEnvironment.dist != Dist.CLIENT) return;
        IgiSmoke core = new IgiSmoke();
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent e) -> {
            if (e.phase == TickEvent.Phase.END) core.tick();
        });
    }
}

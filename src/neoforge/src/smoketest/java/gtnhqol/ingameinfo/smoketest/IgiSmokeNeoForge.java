package gtnhqol.ingameinfo.smoketest;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = "ingameinfoxml_smoketest", dist = Dist.CLIENT)
public final class IgiSmokeNeoForge {
    public IgiSmokeNeoForge() {
        IgiSmoke core = new IgiSmoke();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> core.tick());
    }
}

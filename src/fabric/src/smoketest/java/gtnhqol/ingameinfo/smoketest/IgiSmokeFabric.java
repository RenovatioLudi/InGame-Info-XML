package gtnhqol.ingameinfo.smoketest;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class IgiSmokeFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        IgiSmoke core = new IgiSmoke();
        ClientTickEvents.END_CLIENT_TICK.register(mc -> core.tick());
    }
}

package gtnhqol.ingameinfo.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.ingameinfo.IgiCommand;
import gtnhqol.ingameinfo.InGameInfoXML;
import gtnhqol.ingameinfo.Packets;
import gtnhqol.ingameinfo.tag.Tag;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
//#if <=1.20.1
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
//#endif
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
//#if <=1.21.1
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
//#else
import gtnhqol.ingameinfo.hud.Hud;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;
//#endif
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;

/** The Fabric client entry point (fabric.mod.json, "client"). */
public final class FabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        InGameInfoXML.init(FabricLoader.getInstance().getConfigDir());

        // Unbound by default, as in GTNH.
        //#if <=1.21.1
        InGameInfoXML.toggle = KeyBindingHelper.registerKeyBinding(new KeyMapping(InGameInfoXML.KEY_TOGGLE,
                InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), InGameInfoXML.CATEGORY));
        //#elif <=26.2
        InGameInfoXML.toggle = KeyMappingHelper.registerKeyMapping(new KeyMapping(InGameInfoXML.KEY_TOGGLE,
                InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(),
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath(InGameInfoXML.MODID, "main"))));
        //#else
        InGameInfoXML.toggle = KeyMappingHelper.registerKeyMapping(new KeyMapping(InGameInfoXML.KEY_TOGGLE,
                InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(),
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath(InGameInfoXML.MODID, "main"))));
        //#endif

        ClientTickEvents.END_CLIENT_TICK.register(InGameInfoXML::onClientTick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
                dispatcher.register(IgiCommand.tree(FabricClientCommandSource::sendFeedback)));

        //#if <=1.20.1
        // A proxy moves the player to another server without the world ever going: forget what the last one sent.
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> Tag.leftWorld());
        ClientPlayNetworking.registerGlobalReceiver(Packets.SEED, (client, handler, buf, sender) -> {
            long seed = Packets.Seed.read(buf).seed();
            client.execute(() -> Tag.receiveSeed(seed));
        });
        ClientPlayNetworking.registerGlobalReceiver(Packets.NEXT_RAIN, (client, handler, buf, sender) -> {
            int ticks = Packets.NextRain.read(buf).ticks();
            client.execute(() -> Tag.receiveNextRain(ticks));
        });
        ClientPlayNetworking.registerGlobalReceiver(Packets.EXHAUSTION, (client, handler, buf, sender) -> {
            float level = Packets.Exhaustion.read(buf).level();
            client.execute(() -> Tag.receiveExhaustion(level));
        });
        //#else
        ClientPlayNetworking.registerGlobalReceiver(Packets.Seed.TYPE,
                (packet, context) -> Tag.receiveSeed(packet.seed()));
        ClientPlayNetworking.registerGlobalReceiver(Packets.NextRain.TYPE,
                (packet, context) -> Tag.receiveNextRain(packet.ticks()));
        ClientPlayNetworking.registerGlobalReceiver(Packets.Exhaustion.TYPE,
                (packet, context) -> Tag.receiveExhaustion(packet.level()));
        //#endif

        // Under the scoreboard, action bar, titles, chat and player list; up to 1.21.1 a mixin does it (see HudOrderMixin).
        //#if 26.1.2 26.2 26.3
        HudElementRegistry.attachElementBefore(VanillaHudElements.SCOREBOARD,
                Identifier.fromNamespaceAndPath(InGameInfoXML.MODID, "hud"), (graphics, delta) -> Hud.render(graphics));
        //#elif >=26.4
        HudElementRegistry.attachElementBefore(VanillaHudElements.SCOREBOARD,
                Identifier.fromNamespaceAndPath(InGameInfoXML.MODID, "hud"), graphics -> Hud.render(graphics));
        //#endif
    }
}

package gtnhqol.ingameinfo.fabric;

import gtnhqol.ingameinfo.Packets;
import gtnhqol.ingameinfo.ServerSync;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
//#if <=1.20.1
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.S2CPlayChannelEvents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
//#else
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
//#endif

/** The server's half (fabric.mod.json, "main"): the seed, rain and exhaustion packets, sent to clients that have the mod. */
public final class FabricMain implements ModInitializer {

    @Override
    public void onInitialize() {
        //#if <=1.20.1
        ServerSync.sender = (player, packet) -> {
            FriendlyByteBuf buf = PacketByteBufs.create();
            ResourceLocation id;
            if (packet instanceof Packets.Seed seed) {
                id = Packets.SEED;
                seed.write(buf);
            } else if (packet instanceof Packets.NextRain rain) {
                id = Packets.NEXT_RAIN;
                rain.write(buf);
            } else {
                id = Packets.EXHAUSTION;
                ((Packets.Exhaustion) packet).write(buf);
            }
            if (ServerPlayNetworking.canSend(player, id)) ServerPlayNetworking.send(player, id, buf);
        };
        // A client's channels are only known once it has registered them, just after it joins. Fabric can report them
        // while the player's connection is still being set up, so the packets wait for the server's next turn
        // (execute would run them at once on the server thread).
        S2CPlayChannelEvents.REGISTER.register((handler, sender, server, channels) -> {
            if (channels.contains(Packets.SEED)) {
                server.tell(new TickTask(server.getTickCount(), () -> ServerSync.playerJoined(handler.player)));
            }
        });
        //#elif 1.21.1
        PayloadTypeRegistry.playS2C().register(Packets.Seed.TYPE, Packets.Seed.CODEC);
        PayloadTypeRegistry.playS2C().register(Packets.NextRain.TYPE, Packets.NextRain.CODEC);
        PayloadTypeRegistry.playS2C().register(Packets.Exhaustion.TYPE, Packets.Exhaustion.CODEC);
        //#else
        PayloadTypeRegistry.clientboundPlay().register(Packets.Seed.TYPE, Packets.Seed.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Packets.NextRain.TYPE, Packets.NextRain.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Packets.Exhaustion.TYPE, Packets.Exhaustion.CODEC);
        //#endif

        //#if >1.20.1
        ServerSync.sender = (player, packet) -> {
            CustomPacketPayload payload = (CustomPacketPayload) packet;
            if (ServerPlayNetworking.canSend(player, payload.type())) ServerPlayNetworking.send(player, payload);
        };
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ServerSync.playerJoined(handler.player));
        //#endif

        //#if <=1.21.1
        ServerTickEvents.END_WORLD_TICK.register(ServerSync::levelTicked);
        //#else
        ServerTickEvents.END_LEVEL_TICK.register(ServerSync::levelTicked);
        //#endif
    }
}

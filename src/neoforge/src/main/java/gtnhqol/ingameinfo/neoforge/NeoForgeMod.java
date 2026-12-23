package gtnhqol.ingameinfo.neoforge;

import gtnhqol.ingameinfo.InGameInfoXML;
import gtnhqol.ingameinfo.Packets;
import gtnhqol.ingameinfo.ServerSync;
import gtnhqol.ingameinfo.tag.Tag;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** The part for both sides: the seed and rain packets, sent to clients that have the mod. */
@Mod(InGameInfoXML.MODID)
public final class NeoForgeMod {

    public NeoForgeMod(IEventBus modBus) {
        ServerSync.sender = (player, packet) -> {
            CustomPacketPayload payload = (CustomPacketPayload) packet;
            //#if >=26.1.2
            if (player.connection.hasChannel(payload.type())) PacketDistributor.sendToPlayer(player, payload);
            //#else
            if (player.connection.hasChannel(payload.type().id())) PacketDistributor.sendToPlayer(player, payload);
            //#endif
        };
        // The client handlers name a client class, which only loads when a client runs them.
        modBus.addListener((RegisterPayloadHandlersEvent event) -> {
            PayloadRegistrar registrar = event.registrar("1").optional();
            registrar.playToClient(Packets.Seed.TYPE, Packets.Seed.CODEC,
                    (packet, context) -> Tag.receiveSeed(packet.seed()));
            registrar.playToClient(Packets.NextRain.TYPE, Packets.NextRain.CODEC,
                    (packet, context) -> Tag.receiveNextRain(packet.ticks()));
            registrar.playToClient(Packets.Exhaustion.TYPE, Packets.Exhaustion.CODEC,
                    (packet, context) -> Tag.receiveExhaustion(packet.level()));
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) ServerSync.playerJoined(player);
        });
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post event) -> {
            if (event.getLevel() instanceof ServerLevel level) ServerSync.levelTicked(level);
        });
    }
}

package gtnhqol.ingameinfo.forge;

import com.mojang.blaze3d.platform.InputConstants;
import gtnhqol.ingameinfo.Compat;
import gtnhqol.ingameinfo.Config;
import gtnhqol.ingameinfo.IgiCommand;
import gtnhqol.ingameinfo.InGameInfoXML;
import gtnhqol.ingameinfo.Packets;
import gtnhqol.ingameinfo.ServerSync;
import gtnhqol.ingameinfo.hud.Hud;
import gtnhqol.ingameinfo.screen.ConfigScreen;
import gtnhqol.ingameinfo.tag.Tag;
import io.netty.buffer.Unpooled;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.ICustomPacket;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.event.EventNetworkChannel;
import org.apache.commons.lang3.tuple.Pair;

/** The Forge 1.20.1 entry point: the server only sends the seed, the rain time and exhaustion, the client draws the HUD. */
@Mod(InGameInfoXML.MODID)
public final class ForgeEntry {

    public ForgeEntry() {
        // Neither side needs the mod on the other.
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> IExtensionPoint.DisplayTest.IGNORESERVERONLY,
                        (remote, isServer) -> true));
        EventNetworkChannel seed = channel(Packets.SEED);
        EventNetworkChannel rain = channel(Packets.NEXT_RAIN);
        EventNetworkChannel exhaustion = channel(Packets.EXHAUSTION);
        ServerSync.sender = (player, packet) -> {
            if (packet instanceof Packets.Seed message) {
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                message.write(buf);
                send(seed, Packets.SEED, player, buf);
            } else if (packet instanceof Packets.NextRain message) {
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                message.write(buf);
                send(rain, Packets.NEXT_RAIN, player, buf);
            } else {
                FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
                ((Packets.Exhaustion) packet).write(buf);
                send(exhaustion, Packets.EXHAUSTION, player, buf);
            }
        };
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) ServerSync.playerJoined(player);
        });
        MinecraftForge.EVENT_BUS.addListener((TickEvent.LevelTickEvent event) -> {
            if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
                ServerSync.levelTicked(level);
            }
        });
        if (FMLEnvironment.dist == Dist.CLIENT) {
            Client.init(FMLJavaModLoadingContext.get().getModEventBus(), seed, rain, exhaustion);
        }
    }

    private static EventNetworkChannel channel(ResourceLocation id) {
        return NetworkRegistry.newEventChannel(id, () -> "1", version -> true, version -> true);
    }

    private static void send(EventNetworkChannel channel, ResourceLocation id, ServerPlayer player,
                             FriendlyByteBuf buf) {
        if (!channel.isRemotePresent(player.connection.connection)) return;
        ICustomPacket<Packet<?>> packet = NetworkDirection.PLAY_TO_CLIENT.buildPacket(Pair.of(buf, 0), id);
        player.connection.send(packet.getThis());
    }

    /** Kept in its own class so a server never loads the client classes it names. */
    private static final class Client {
        static void init(IEventBus modBus, EventNetworkChannel seed, EventNetworkChannel rain,
                         EventNetworkChannel exhaustion) {
            InGameInfoXML.init(FMLPaths.CONFIGDIR.get());

            // Unbound by default, as in GTNH.
            InGameInfoXML.toggle = new KeyMapping(InGameInfoXML.KEY_TOGGLE, KeyConflictContext.IN_GAME,
                    InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), InGameInfoXML.CATEGORY);
            modBus.addListener((RegisterKeyMappingsEvent event) -> event.register(InGameInfoXML.toggle));
            // Under the action bar, titles, scoreboard, chat and player list, as GTNH draws it.
            modBus.addListener((RegisterGuiOverlaysEvent event) -> event.registerBelow(
                    VanillaGuiOverlay.RECORD_OVERLAY.id(), "hud",
                    (gui, graphics, partialTick, width, height) -> Hud.render(graphics)));

            seed.addListener((NetworkEvent.ServerCustomPayloadEvent event) -> {
                long value = Packets.Seed.read(event.getPayload()).seed();
                NetworkEvent.Context context = event.getSource().get();
                context.enqueueWork(() -> Tag.receiveSeed(value));
                context.setPacketHandled(true);
            });
            rain.addListener((NetworkEvent.ServerCustomPayloadEvent event) -> {
                int ticks = Packets.NextRain.read(event.getPayload()).ticks();
                NetworkEvent.Context context = event.getSource().get();
                context.enqueueWork(() -> Tag.receiveNextRain(ticks));
                context.setPacketHandled(true);
            });
            exhaustion.addListener((NetworkEvent.ServerCustomPayloadEvent event) -> {
                float level = Packets.Exhaustion.read(event.getPayload()).level();
                NetworkEvent.Context context = event.getSource().get();
                context.enqueueWork(() -> Tag.receiveExhaustion(level));
                context.setPacketHandled(true);
            });

            // A proxy moves the player to another server without the world ever going: forget what the last one sent.
            MinecraftForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn event) -> Tag.leftWorld());
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent event) -> {
                if (event.phase == TickEvent.Phase.END) InGameInfoXML.onClientTick(Minecraft.getInstance());
            });
            // Forge draws the F3 text itself, not through DebugScreenOverlay.render.
            MinecraftForge.EVENT_BUS.addListener((RenderGuiOverlayEvent.Pre event) -> {
                if (event.getOverlay().id().equals(VanillaGuiOverlay.DEBUG_TEXT.id())
                        && Config.SHOW_HUD.getBoolean() && Config.REPLACE_DEBUG.getBoolean()
                        // Forge draws here with F3 closed too: the demo's timer and other mods' lines
                        && Compat.debugOpen(Minecraft.getInstance())) {
                    event.setCanceled(true);
                }
            });
            MinecraftForge.EVENT_BUS.addListener((RegisterClientCommandsEvent event) -> event.getDispatcher().register(
                    IgiCommand.<CommandSourceStack>tree((source, text) -> source.sendSuccess(() -> text, false))));
            ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                    () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new ConfigScreen(parent)));
        }
    }
}

package gtnhqol.ingameinfo;

//#if <=1.20.1
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
//#elif <=1.21.1
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
//#else
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
//#endif

/**
 * What a server with the mod tells its clients, as InGame Info XML does: the seed and when it rains (InGame Info XML,
 * network/message/), and each player's exhaustion, which AppleCore sends in GTNH. All are optional on either side.
 */
public final class Packets {

    private Packets() {
    }

    //#if <=1.20.1
    public static final ResourceLocation SEED = new ResourceLocation(InGameInfoXML.MODID, "seed");
    public static final ResourceLocation NEXT_RAIN = new ResourceLocation(InGameInfoXML.MODID, "next_rain");
    public static final ResourceLocation EXHAUSTION = new ResourceLocation(InGameInfoXML.MODID, "exhaustion");

    public record Exhaustion(float level) {
        public void write(FriendlyByteBuf buf) {
            buf.writeFloat(level);
        }

        public static Exhaustion read(FriendlyByteBuf buf) {
            return new Exhaustion(buf.readFloat());
        }
    }

    public record Seed(long seed) {
        public void write(FriendlyByteBuf buf) {
            buf.writeLong(seed);
        }

        public static Seed read(FriendlyByteBuf buf) {
            return new Seed(buf.readLong());
        }
    }

    public record NextRain(int ticks) {
        public void write(FriendlyByteBuf buf) {
            buf.writeInt(ticks);
        }

        public static NextRain read(FriendlyByteBuf buf) {
            return new NextRain(buf.readInt());
        }
    }
    //#else
    public record Seed(long seed) implements CustomPacketPayload {
        public static final Type<Seed> TYPE = new Type<>(id("seed"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Seed> CODEC =
                StreamCodec.of((buf, packet) -> buf.writeLong(packet.seed()), buf -> new Seed(buf.readLong()));

        @Override
        public Type<Seed> type() {
            return TYPE;
        }
    }

    public record NextRain(int ticks) implements CustomPacketPayload {
        public static final Type<NextRain> TYPE = new Type<>(id("next_rain"));
        public static final StreamCodec<RegistryFriendlyByteBuf, NextRain> CODEC =
                StreamCodec.of((buf, packet) -> buf.writeInt(packet.ticks()), buf -> new NextRain(buf.readInt()));

        @Override
        public Type<NextRain> type() {
            return TYPE;
        }
    }

    public record Exhaustion(float level) implements CustomPacketPayload {
        public static final Type<Exhaustion> TYPE = new Type<>(id("exhaustion"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Exhaustion> CODEC =
                StreamCodec.of((buf, packet) -> buf.writeFloat(packet.level()), buf -> new Exhaustion(buf.readFloat()));

        @Override
        public Type<Exhaustion> type() {
            return TYPE;
        }
    }
    //#endif

    //#if 1.21.1
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(InGameInfoXML.MODID, path);
    }
    //#elif >=26.1.2
    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(InGameInfoXML.MODID, path);
    }
    //#endif
}

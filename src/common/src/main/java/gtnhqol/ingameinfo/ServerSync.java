package gtnhqol.ingameinfo;

import gtnhqol.ingameinfo.mixin.FoodDataAccessor;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
//#if <=1.21.1
import net.minecraft.world.level.storage.ServerLevelData;
//#endif

/** The server's half (InGame Info XML, handler/PlayerHandler.java and WorldHandler.java). No client classes here. */
public final class ServerSync {

    /** Set by the loader module: sends a {@link Packets} record to a player who can read it. */
    public static BiConsumer<ServerPlayer, Object> sender = (player, packet) -> { };

    /** AppleCore's default: a player is told when their exhaustion has moved this much. */
    private static final float EXHAUSTION_STEP = 0.01F;
    /** What each player was last told. */
    private static final Map<UUID, Float> EXHAUSTION = new HashMap<>();

    private ServerSync() {
    }

    public static void playerJoined(ServerPlayer player) {
        EXHAUSTION.remove(player.getUUID());
        sender.accept(player, new Packets.Seed(((ServerLevel) player.level()).getSeed()));
    }

    /**
     * Tells each player of a level their exhaustion when it has changed, and every second how long until the rain starts or stops.
     */
    public static void levelTicked(ServerLevel level) {
        if (level.players().isEmpty()) return;
        for (ServerPlayer player : level.players()) {
            float now = ((FoodDataAccessor) player.getFoodData()).ingameinfoxml$exhaustion();
            Float last = EXHAUSTION.get(player.getUUID());
            if (last == null || Math.abs(last - now) >= EXHAUSTION_STEP) {
                EXHAUSTION.put(player.getUUID(), now);
                sender.accept(player, new Packets.Exhaustion(now));
            }
        }
        if (level.getGameTime() % 20 != 0) return;
        Packets.NextRain rain = new Packets.NextRain(rainTime(level));
        for (ServerPlayer player : level.players()) sender.accept(player, rain);
    }

    /**
     * Ticks left until the rain starts or stops. After {@code /weather clear} that is the clear timer, which 1.7.10
     * kept in the rain time itself.
     */
    public static int rainTime(ServerLevel level) {
        //#if <=1.21.1
        ServerLevelData weather = (ServerLevelData) level.getLevelData();
        //#else
        var weather = level.getWeatherData();
        //#endif
        int clear = weather.getClearWeatherTime();
        return clear > 0 ? clear : weather.getRainTime();
    }
}

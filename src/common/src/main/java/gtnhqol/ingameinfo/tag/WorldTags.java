package gtnhqol.ingameinfo.tag;

import gtnhqol.ingameinfo.Compat;
import gtnhqol.ingameinfo.ServerSync;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.WorldgenRandom;

/** The world, weather and biome (InGame Info XML, tag/TagWorld.java). */
final class WorldTags {

    private WorldTags() {
    }

    static void register() {
        add("worldname", () -> {
            MinecraftServer server = Tag.mc.getSingleplayerServer();
            return server == null ? "MpServer" : server.getWorldData().getLevelName();
        });
        // 1.7.10 worlds keep no size on disk, so GTNH always shows 0.
        add("worldsize", () -> "0");
        add("worldsizemb", () -> "0.0");
        add("seed", () -> String.valueOf(Tag.seed));
        add("difficulty", () -> difficulty().getDisplayName().getString());
        add("difficultyid", () -> String.valueOf(difficulty().getId()));
        add("dimension", () -> dimensionName(Compat.dimension(Tag.level)));
        add("dimensionid", () -> {
            String id = Compat.dimension(Tag.level);
            return switch (id) {
                case "minecraft:overworld" -> "0";
                case "minecraft:the_nether" -> "-1";
                case "minecraft:the_end" -> "1";
                default -> id;
            };
        });
        add("biome", () -> Compat.englishBiome(biomeId()));
        add("biomeid", () -> String.valueOf(Compat.biomeNumber(Tag.level, biome().value())));
        // As GTNH asks both: the biome can have rain at all, and some rainfall.
        add("biomeprecipitation",
                () -> String.valueOf(precipitates() && Compat.downfall(Tag.level, biome().value()) > 0));
        add("daytime", () -> {
            Tag.level.updateSkyBrightness();
            return String.valueOf(Tag.level.getSkyDarken() < 4);
        });
        add("raining", () -> String.valueOf(Tag.level.isRaining() && precipitates() && !snowy()));
        add("thundering", () -> String.valueOf(Tag.level.isThundering() && precipitates() && !snowy()));
        add("snowing", () -> String.valueOf(Tag.level.isRaining() && precipitates() && snowy()));
        add("nextrain", WorldTags::nextRain);
        add("slimes", () -> String.valueOf(
                Tag.hasSeed && slimeChunk(Tag.seed, Tag.x >> 4, Tag.z >> 4) || biomeId().equals("minecraft:swamp")));
        add("hardcore", () -> String.valueOf(Tag.level.getLevelData().isHardcore()));
        add("temperature", () -> format("%.0f", biome().value().getBaseTemperature() * 100));
        add("localtemperature", () -> format("%.2f", Compat.temperature(Tag.level, biome().value(),
                new BlockPos(Tag.x, (int) Math.round(Tag.player.getY()), Tag.z)) * 100));
        add("humidity", () -> format("%.0f", Compat.downfall(Tag.level, biome().value()) * 100));
    }

    private static void add(String name, Supplier<String> value) {
        Tag.add("world", name, value);
    }

    private static String format(String format, float value) {
        return String.format(Locale.ENGLISH, format, value);
    }

    private static Holder<Biome> biome() {
        return Tag.level.getBiome(Tag.position());
    }

    private static String biomeId() {
        return Compat.id(biome());
    }

    private static boolean precipitates() {
        return biome().value().hasPrecipitation();
    }

    /** As on 1.7.10, the biome decides between rain and snow, whatever the player's height. */
    private static boolean snowy() {
        return biome().value().getBaseTemperature() < 0.15F;
    }

    private static Difficulty difficulty() {
        ServerLevel server = serverLevel();
        return server != null ? server.getDifficulty() : Tag.level.getDifficulty();
    }

    private static ServerLevel serverLevel() {
        MinecraftServer server = Tag.mc.getSingleplayerServer();
        return server == null ? null : server.getLevel(Tag.level.dimension());
    }

    private static String dimensionName(String id) {
        return switch (id) {
            case "minecraft:overworld" -> "Overworld";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "The End";
            default -> Compat.title(id);
        };
    }

    private static String nextRain() {
        // Asking for an unloaded chunk would load it from the client tick.
        if (!Tag.level.hasChunkAt(Tag.position())) return "?";
        if (weatherless(Tag.level)) return "none";
        ServerLevel server = serverLevel();
        int ticks = server != null ? ServerSync.rainTime(server) : Tag.nextRain;
        if (ticks < 0) return "?";
        int seconds = ticks / 20;
        if (seconds < 60) return seconds + "s";
        if (seconds < 3600) return seconds / 60 + "m";
        return seconds / 3600 + "h";
    }

    /**
     * 1.7.10 asks the dimension (Forge's canDoRainSnowIce), which says yes unless a mod's own dimension overrides it, so
     * the Nether and the End count down to the Overworld's rain. Here only another mod's dimension without a sky or with a
     * roof says no.
     */
    private static boolean weatherless(Level level) {
        return !Compat.dimension(level).startsWith("minecraft:")
                && (!level.dimensionType().hasSkyLight() || level.dimensionType().hasCeiling());
    }

    /** The game's own slime chunk formula, which is also the one in LunatriusCore's ChunkHelper. */
    private static boolean slimeChunk(long seed, int x, int z) {
        return WorldgenRandom.seedSlimeChunk(x, z, seed, 987234911L).nextInt(10) == 0;
    }
}

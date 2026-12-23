package gtnhqol.ingameinfo.tag;

import java.util.Locale;
import java.util.function.Supplier;
import gtnhqol.ingameinfo.mixin.FoodDataAccessor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;

/** Light, health, food, experience and states (InGame Info XML, tag/TagPlayerGeneral.java). */
final class PlayerTags {

    private PlayerTags() {
    }

    static void register() {
        add("light", () -> String.valueOf(light(Tag.position())));
        add("lightfeet", () -> String.valueOf(light(feet())));
        add("lightnosun", () -> String.valueOf(Tag.level.getBrightness(LightLayer.BLOCK, Tag.position())));
        add("lightnosunfeet", () -> String.valueOf(Tag.level.getBrightness(LightLayer.BLOCK, feet())));
        add("lightsun", () -> String.valueOf(sunLight(Tag.position())));
        add("lightsunfeet", () -> String.valueOf(sunLight(feet())));
        add("score", () -> String.valueOf(Tag.player.getScore()));
        add("gamemode",
                () -> I18n.get("selectWorld.gameMode." + Tag.mc.gameMode.getPlayerMode().getName()));
        add("gamemodeid", () -> String.valueOf(Tag.mc.gameMode.getPlayerMode().getId()));
        add("health", () -> decimal(Tag.player.getHealth()), "healthpoints");
        add("maxhealth", () -> decimal(Tag.player.getMaxHealth()), "maxhealthpoints");
        add("armor", () -> String.valueOf(Tag.player.getArmorValue()), "armorpoints");
        add("foodlevel", () -> String.valueOf(Tag.player.getFoodData().getFoodLevel()), "foodpoints");
        add("maxfoodlevel", () -> "20", "maxfoodpoints");
        add("saturation", () -> decimal(Tag.player.getFoodData().getSaturationLevel()), "foodsaturation");
        add("exhaustion", () -> decimal(exhaustion()), "foodexhaustion");
        add("airticks", () -> String.valueOf(Tag.player.getAirSupply()));
        add("maxairticks", () -> "300");
        add("playerlevel", () -> String.valueOf(Tag.player.experienceLevel));
        add("xpthislevel", () -> String.valueOf(
                (int) Math.ceil(Tag.player.experienceProgress * Tag.player.getXpNeededForNextLevel())));
        add("xpuntilnext", () -> String.valueOf(
                (int) Math.floor((1.0 - Tag.player.experienceProgress) * Tag.player.getXpNeededForNextLevel())));
        add("xpcap", () -> String.valueOf(Tag.player.getXpNeededForNextLevel()));
        add("username", () -> Tag.player.getScoreboardName());
        flag("inwater", () -> Tag.player.isInWater(), "underwater");
        flag("wet", () -> Tag.player.isInWaterOrRain());
        flag("alive", () -> Tag.player.isAlive());
        flag("burning", () -> Tag.player.isOnFire());
        flag("riding", () -> Tag.player.isPassenger());
        flag("sneaking", () -> Tag.player.isShiftKeyDown());
        flag("sprinting", () -> Tag.player.isSprinting());
        flag("invisible", () -> Tag.player.isInvisible());
        flag("eating", () -> Tag.player.isUsingItem());
        flag("invulnerable", () -> Tag.player.isInvulnerable());
    }

    private static void add(String name, Supplier<String> value, String... aliases) {
        Tag.add("playergeneral", name, value, aliases);
    }

    private static void flag(String name, Supplier<Boolean> value, String... aliases) {
        add(name, () -> String.valueOf(value.get()), aliases);
    }

    /**
     * The game never tells a client its exhaustion. In singleplayer this reads the server's player; otherwise it is what
     * a server with the mod sends (GTNH syncs it with AppleCore), and 0 without one.
     */
    private static float exhaustion() {
        if (Tag.mc.getSingleplayerServer() != null) {
            Player server = Tag.mc.getSingleplayerServer().getPlayerList().getPlayer(Tag.player.getUUID());
            if (server != null) return ((FoodDataAccessor) server.getFoodData()).ingameinfoxml$exhaustion();
        }
        return Tag.receivedExhaustion;
    }

    private static String decimal(float value) {
        return String.format(Locale.ENGLISH, "%.2f", value);
    }

    private static BlockPos feet() {
        return new BlockPos(Tag.x, (int) Math.round(Tag.player.getY()), Tag.z);
    }

    /** The higher of block light and sky light after darkness. */
    private static int light(BlockPos pos) {
        Tag.level.updateSkyBrightness();
        return Tag.level.getRawBrightness(pos, Tag.level.getSkyDarken());
    }

    private static int sunLight(BlockPos pos) {
        Tag.level.updateSkyBrightness();
        return Math.max(0, Math.min(15, Tag.level.getBrightness(LightLayer.SKY, pos) - Tag.level.getSkyDarken()));
    }
}

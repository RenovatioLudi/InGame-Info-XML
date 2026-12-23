package gtnhqol.ingameinfo.tag;

import gtnhqol.ingameinfo.hud.Line;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/**
 * A {name} in a template, and the registry of all of them (InGame Info XML, tag/Tag.java and registry/TagRegistry.java).
 * A tag either gives text, or puts a picture in the line that uses it.
 */
public final class Tag {

    private static final Map<String, Tag> BY_NAME = new HashMap<>();
    private static final List<Tag> ALL = new ArrayList<>();
    /** 1.7.10's player position was the eye, 1.62 above the feet, whether sneaking or not. */
    static final double EYE = 1.62;

    static Minecraft mc;
    static ClientLevel level;
    static LocalPlayer player;
    /** The player's block; y is the eye's. */
    static int x;
    static int y;
    static int z;
    static float motionX;
    static float motionY;
    static float motionZ;
    static long seed;
    static boolean hasSeed;
    @Nullable
    private static Long receivedSeed;
    /** Ticks until it rains, as the server last said, or -1. */
    static int nextRain = -1;
    /** What a server with the mod last said; 0 without one. */
    static float receivedExhaustion;

    private final String name;
    private final String category;
    private final int maximumIndex;
    private final Supplier<String> value;
    @Nullable
    private final Function<Line, String> picture;

    private Tag(String name, String category, int maximumIndex, Supplier<String> value,
            @Nullable Function<Line, String> picture) {
        this.name = name;
        this.category = category;
        this.maximumIndex = maximumIndex;
        this.value = value;
        this.picture = picture;
    }

    static {
        FormattingTags.register();
        MiscTags.register();
        MouseOverTags.register();
        NearbyPlayerTags.register();
        EquipmentTags.register();
        PlayerTags.register();
        PositionTags.register();
        PotionTags.register();
        RidingTags.register();
        TimeTags.register();
        WorldTags.register();
    }

    private static void put(Tag tag, String... names) {
        ALL.add(tag);
        for (String key : names) BY_NAME.put(key.toLowerCase(Locale.ENGLISH), tag);
    }

    static void add(String category, String name, Supplier<String> value, String... aliases) {
        String[] names = new String[aliases.length + 1];
        names[0] = name;
        System.arraycopy(aliases, 0, names, 1, aliases.length);
        put(new Tag(name, category, -1, value, null), names);
    }

    static void picture(String category, String name, Function<Line, String> picture) {
        put(new Tag(name, category, -1, () -> "", picture), name);
    }

    /** name0, name1 and so on up to count - 1, listed once as name[0..max]. */
    static void indexed(String category, String name, int count, IntFunction<Supplier<String>> value) {
        for (int i = 0; i < count; i++) {
            put(new Tag(name, category, count - 1, value.apply(i), null), name + i);
        }
    }

    static void indexedPicture(String category, String name, int count, IntFunction<Function<Line, String>> picture) {
        for (int i = 0; i < count; i++) {
            put(new Tag(name, category, count - 1, () -> "", picture.apply(i)), name + i);
        }
    }

    @Nullable
    public static Tag get(String name) {
        return BY_NAME.get(name.toLowerCase(Locale.ENGLISH));
    }

    /** Every tag, for the tag list screen. */
    public static List<Tag> all() {
        return ALL;
    }

    public String getValue() {
        return value.get();
    }

    /** What a picture tag puts in the line that uses it; empty for other tags. */
    public String getValue(Line line) {
        return picture == null ? "" : picture.apply(line);
    }

    public String listName() {
        return maximumIndex < 0 ? name : name + "[0.." + maximumIndex + "]";
    }

    public String listCategory() {
        return I18n.get("ingameinfoxml.tag.category." + category + ".name");
    }

    public String listDescription() {
        return I18n.get("ingameinfoxml.tag." + name + ".desc");
    }

    /** Takes the game's state for this tick. */
    public static void update(Minecraft minecraft) {
        mc = minecraft;
        level = minecraft.level;
        player = minecraft.player;
        NearbyPlayerTags.release();
        PotionTags.release();
        if (level == null || player == null) return;

        x = Mth.floor(player.getX());
        y = Mth.floor(player.getY() + EYE);
        z = Mth.floor(player.getZ());
        motionX = (float) (player.getX() - player.xo);
        motionY = (float) (player.getY() - player.yo);
        motionZ = (float) (player.getZ() - player.zo);

        MinecraftServer server = minecraft.getSingleplayerServer();
        if (server != null) {
            seed = server.overworld().getSeed();
            hasSeed = true;
        } else {
            hasSeed = receivedSeed != null;
            seed = hasSeed ? receivedSeed : 0;
        }
    }

    static BlockPos position() {
        return new BlockPos(x, y, z);
    }

    public static void receiveSeed(long value) {
        receivedSeed = value;
    }

    public static void receiveNextRain(int ticks) {
        nextRain = ticks;
    }

    public static void receiveExhaustion(float value) {
        receivedExhaustion = value;
    }

    public static void leftWorld() {
        NearbyPlayerTags.release();
        PotionTags.release();
        level = null;
        player = null;
        receivedSeed = null;
        hasSeed = false;
        seed = 0;
        nextRain = -1;
        receivedExhaustion = 0;
    }
}

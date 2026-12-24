package gtnhqol.ingameinfo;

import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import gtnhqol.ingameinfo.mixin.BiomeAccessor;
import gtnhqol.ingameinfo.mixin.BossHealthOverlayAccessor;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.Unit;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
//#if <=1.21.1
import net.minecraft.resources.ResourceLocation;
//#else
import net.minecraft.resources.Identifier;
//#endif
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** The calls that differ between Minecraft versions, and a few small helpers the tags share. */
public final class Compat {

    /** Colour names in the order of their formatting codes, 0 to f. */
    private static final List<String> COLOURS = List.of("black", "dark_blue", "dark_green", "dark_aqua", "dark_red",
            "dark_purple", "gold", "gray", "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow",
            "white");
    //#if <=26.3
    private static final Pattern ENTITIES = Pattern.compile("(\\d+)/(\\d+)");
    //#endif
    private static final Map<Biome, Float> DOWNFALL = new IdentityHashMap<>();
    @Nullable
    private static ClientLanguage english;
    /** 1.7.10 name and damage to today's item; empty for a name the game's upgrader does not know either. */
    private static final Map<String, Optional<Item>> OLD_ITEMS = new HashMap<>();

    private Compat() {
    }

    /** Drops what was read from the game data or resources. */
    public static void forget() {
        DOWNFALL.clear();
        english = null;
    }

    // ---- screens ----

    /** Whether the loading overlay of a resource reload is up. */
    public static boolean overlayOpen(Minecraft mc) {
        //#if <=26.1.2
        return mc.getOverlay() != null;
        //#else
        return mc.gui.overlay() != null;
        //#endif
    }

    public static boolean profilerChart(Minecraft mc) {
        //#if <=1.20.1
        return mc.options.renderDebug && mc.options.renderDebugCharts;
        //#else
        return mc.getDebugOverlay().showProfilerChart();
        //#endif
    }

    public static boolean debugOpen(Minecraft mc) {
        //#if <=1.20.1
        return mc.options.renderDebug;
        //#elif <=1.21.1
        return mc.getDebugOverlay().showDebugScreen();
        //#else
        // Not showDebugScreen(): that is also true while any F3 line is set to always show, such as hitboxes (F3+B).
        return mc.debugEntries.isOverlayVisible();
        //#endif
    }

    public static boolean guiHidden(Minecraft mc) {
        //#if <=26.1.2
        return mc.options.hideGui;
        //#else
        return mc.gui.hud.isHidden();
        //#endif
    }

    /** Whether a boss bar is up. */
    public static boolean bossBar(Minecraft mc) {
        //#if <=26.1.2
        Object overlay = mc.gui.getBossOverlay();
        //#else
        Object overlay = mc.gui.hud.getBossOverlay();
        //#endif
        return !((BossHealthOverlayAccessor) overlay).ingameinfoxml$events().isEmpty();
    }

    @Nullable
    public static Screen screen(Minecraft mc) {
        //#if <=26.1.2
        return mc.screen;
        //#else
        return mc.gui.screen();
        //#endif
    }

    public static void setScreen(Minecraft mc, @Nullable Screen screen) {
        //#if <=26.1.2
        mc.setScreen(screen);
        //#else
        mc.gui.setScreen(screen);
        //#endif
    }

    /** Entities drawn and entities known, as F3 counts them. */
    public static int[] entityCounts(Minecraft mc) {
        //#if <=26.1.2
        Matcher matcher = ENTITIES.matcher(String.valueOf(mc.levelRenderer.getEntityStatistics()));
        //#elif <=26.3
        Matcher matcher = ENTITIES.matcher(String.valueOf(mc.levelExtractor.entityStatistics()));
        //#else
        return new int[] {mc.levelExtractor.getRenderedEntityCount(), mc.levelExtractor.getTotalEntityCount()};
        //#endif
        //#if <=26.3
        if (!matcher.find()) return new int[] {0, 0};
        return new int[] {Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2))};
        //#endif
    }

    // ---- items ----

    @Nullable
    public static Item item(String name) {
        //#if <=1.21.1
        ResourceLocation key = ResourceLocation.tryParse(name);
        return key != null && BuiltInRegistries.ITEM.containsKey(key) ? BuiltInRegistries.ITEM.get(key) : null;
        //#else
        Identifier key = Identifier.tryParse(name);
        return key != null && BuiltInRegistries.ITEM.containsKey(key) ? BuiltInRegistries.ITEM.getValue(key) : null;
        //#endif
    }

    public static Item itemById(int id) {
        return BuiltInRegistries.ITEM.byId(id);
    }

    /**
     * What the pack's own templates name that is not here any more, and what the templates shipped with this port put
     * in its place, so that a copied one looks the same.
     */
    private static final Map<String, String> PACK_NAMES = Map.of(
            "HardcoreEnderExpansion:temple_end_portal", "minecraft:end_portal_frame",
            "witchery:mooncharm", "minecraft:glowstone_dust",
            "textures/items/slimeball.png", "textures/item/slime_ball.png",
            "tinker:textures/items/parts/obsidian_toughbind.png", "textures/item/filled_map.png",
            "tinker:textures/items/parts/netherrack_toughbind.png", "textures/item/filled_map.png",
            "thaumcraft:textures/aspects/aqua.png", "textures/item/water_bucket.png",
            "thaumcraft:textures/aspects/gelum.png", "textures/item/snowball.png",
            "thaumcraft:textures/aspects/tempestas.png", "textures/item/trident.png",
            "thaumcraft:textures/aspects/aer.png", "textures/item/feather.png");

    private static final Map<Integer, String> OLD_EGGS = Map.ofEntries(
            Map.entry(50, "creeper"), Map.entry(51, "skeleton"), Map.entry(52, "spider"), Map.entry(54, "zombie"),
            Map.entry(55, "slime"), Map.entry(56, "ghast"), Map.entry(57, "zombified_piglin"),
            Map.entry(58, "enderman"), Map.entry(59, "cave_spider"), Map.entry(60, "silverfish"),
            Map.entry(61, "blaze"), Map.entry(62, "magma_cube"), Map.entry(65, "bat"), Map.entry(66, "witch"),
            Map.entry(90, "pig"), Map.entry(91, "sheep"), Map.entry(92, "cow"), Map.entry(93, "chicken"),
            Map.entry(94, "squid"), Map.entry(95, "wolf"), Map.entry(96, "mooshroom"), Map.entry(98, "ocelot"),
            Map.entry(100, "horse"), Map.entry(120, "villager"));

    public static String packName(String name) {
        return PACK_NAMES.getOrDefault(name, name);
    }

    public static ItemStack stack(String name, int damage) {
        Item item = item(packName(name));
        if (item == null) item = oldItem(name, damage);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    /**
     * A 1.7.10 item name that is gone ({@code minecraft:skull}, damage 4) as the item it became, asked of the upgrader
     * the game uses on old worlds. Null for a name it does not know.
     */
    @Nullable
    public static Item oldItem(String name, int damage) {
        // 1.20.1's upgrader throws on a lone spawn egg or calls it a wither's, so those go by 1.7.10's mob numbers.
        if (name.equals("minecraft:spawn_egg") || name.equals("spawn_egg")) {
            String mob = OLD_EGGS.get(damage);
            return mob == null ? null : item("minecraft:" + mob + "_spawn_egg");
        }
        return OLD_ITEMS.computeIfAbsent(name + " " + damage, key -> {
            CompoundTag tag = new CompoundTag();
            tag.putString("id", name.indexOf(':') < 0 ? "minecraft:" + name : name);
            tag.putShort("Damage", (short) damage);
            tag.putByte("Count", (byte) 1);
            //#if <=1.21.1
            int now = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
            //#else
            int now = SharedConstants.getCurrentVersion().dataVersion().version();
            //#endif
            // 99 is the version of a world from before data versions, 1.7.10 among them.
            Dynamic<?> upgraded = DataFixers.getDataFixer()
                    .update(References.ITEM_STACK, new Dynamic<>(NbtOps.INSTANCE, tag), 99, now);
            return Optional.ofNullable(item(upgraded.get("id").asString("")));
        }).orElse(null);
    }

    /** How many of the item the player carries; a damage of -1 counts every one. */
    public static int count(Player player, Item item, int damage) {
        if (item == Items.AIR) return 0;
        Inventory inventory = player.getInventory();
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.getItem() == item && (damage == -1 || stack.getDamageValue() == damage)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public static ItemStack pickBlock(Level level, BlockPos pos, BlockState state) {
        //#if <=1.21.1
        return state.getBlock().getCloneItemStack(level, pos, state);
        //#else
        return state.getCloneItemStack(level, pos, false);
        //#endif
    }

    // ---- names and ids ----

    /** A component as 1.7.10's formatted text: codes before each part and a reset after it. */
    public static String legacy(Component component) {
        StringBuilder out = new StringBuilder();
        FormattedText.StyledContentConsumer<Unit> append = (style, text) -> {
            TextColor colour = style.getColor();
            int code = colour == null ? -1 : COLOURS.indexOf(colour.serialize());
            if (code >= 0) out.append('§').append(Integer.toHexString(code));
            if (style.isBold()) out.append("§l");
            if (style.isItalic()) out.append("§o");
            if (style.isUnderlined()) out.append("§n");
            if (style.isObfuscated()) out.append("§k");
            if (style.isStrikethrough()) out.append("§m");
            out.append(text).append("§r");
            return Optional.empty();
        };
        //#if <=26.3
        component.visit(append, Style.EMPTY);
        //#else
        component.visitWithoutResult(append, Style.EMPTY);
        //#endif
        return out.toString();
    }

    public static String dimension(Level level) {
        //#if <=1.21.1
        return level.dimension().location().toString();
        //#else
        return level.dimension().identifier().toString();
        //#endif
    }

    public static String id(Holder<Biome> biome) {
        //#if <=1.21.1
        return biome.unwrapKey().map(key -> key.location().toString()).orElse("");
        //#else
        return biome.unwrapKey().map(key -> key.identifier().toString()).orElse("");
        //#endif
    }

    public static int biomeNumber(Level level, Biome biome) {
        //#if <=1.21.1
        return level.registryAccess().registryOrThrow(Registries.BIOME).getId(biome);
        //#else
        return level.registryAccess().lookupOrThrow(Registries.BIOME).getId(biome);
        //#endif
    }

    /** "mod:old_growth_forest" as "Old Growth Forest". */
    public static String title(String id) {
        StringBuilder out = new StringBuilder();
        for (String word : id.substring(id.indexOf(':') + 1).split("[_/]")) {
            if (word.isEmpty()) continue;
            if (out.length() > 0) out.append(' ');
            out.append(Character.toUpperCase(word.charAt(0))).append(word, 1, word.length());
        }
        return out.toString();
    }

    /** 1.7.10's biome names were always English. */
    public static String englishBiome(String id) {
        if (english == null) {
            english = ClientLanguage.loadFrom(Minecraft.getInstance().getResourceManager(), List.of("en_us"), false);
        }
        String key = "biome." + id.replace(':', '.').replace('/', '.');
        return english.has(key) ? english.getOrDefault(key) : title(id);
    }

    // ---- weather and time ----

    /** The biome's temperature at that height. */
    public static float temperature(Level level, Biome biome, BlockPos pos) {
        BiomeAccessor accessor = (BiomeAccessor) (Object) biome;
        //#if <=1.21.1
        return accessor.ingameinfoxml$temperature(pos);
        //#else
        return accessor.ingameinfoxml$temperature(pos, level.getSeaLevel());
        //#endif
    }

    /** The biome's rainfall, which only its codec gives out. */
    public static float downfall(Level level, Biome biome) {
        return DOWNFALL.computeIfAbsent(biome, b -> Biome.NETWORK_CODEC
                .encodeStart(RegistryOps.create(JsonOps.INSTANCE, level.registryAccess()), b)
                .result()
                .map(json -> json.getAsJsonObject().get("downfall").getAsFloat())
                .orElse(0f));
    }

    public static long dayTime(Level level) {
        //#if <=1.21.1
        return level.getDayTime();
        //#else
        return level.getOverworldClockTime();
        //#endif
    }
}

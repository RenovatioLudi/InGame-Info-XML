package gtnhqol.ingameinfo;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

/**
 * The options, kept in a file written the way Forge 1.7.10 wrote {@code InGameInfoXML.cfg}. Each option has the mod's
 * own default (what the config screen calls "default") and the value a new file starts with, which is the GT New
 * Horizons pack's.
 */
public final class Config {

    public enum Type { STRING, BOOLEAN, INTEGER }

    /** One option. */
    public static final class Option {
        public final String category;
        public final String name;
        public final Type type;
        public final String comment;
        public final String defaultValue;
        private final String packValue;
        public final int min;
        public final int max;
        public final boolean restart;
        private String value;

        private Option(String category, String name, Type type, String modDefault, String packValue, String comment,
                       int min, int max, boolean restart) {
            this.category = category;
            this.name = name;
            this.type = type;
            this.defaultValue = modDefault;
            this.packValue = packValue;
            this.value = packValue;
            this.comment = comment;
            this.min = min;
            this.max = max;
            this.restart = restart;
        }

        public String get() {
            return value;
        }

        /** Stores a value if it is valid for the option's type; otherwise the old value stays. */
        public void set(String newValue) {
            if (!valid(newValue)) return;
            value = newValue;
            apply();
        }

        public boolean valid(String text) {
            switch (type) {
                case BOOLEAN:
                    return text.equalsIgnoreCase("true") || text.equalsIgnoreCase("false");
                case INTEGER:
                    try {
                        int i = Integer.parseInt(text.trim());
                        return i >= min && i <= max;
                    } catch (NumberFormatException e) {
                        return false;
                    }
                default:
                    return !category.equals("alignment") || OFFSET.matcher(text).matches();
            }
        }

        public boolean getBoolean() {
            return Boolean.parseBoolean(value);
        }

        public int getInt() {
            return Integer.parseInt(value.trim());
        }

        private void apply() {
            if (category.equals("alignment")) Alignment.valueOf(name.toUpperCase(Locale.ENGLISH)).setXY(value);
        }
    }

    private static final Pattern OFFSET = Pattern.compile("-?\\d+ -?\\d+");
    private static final List<Option> OPTIONS = new ArrayList<>();

    public static final Option FILENAME = general("filename", Type.STRING, "InGameInfo.xml", "InGameInfo.xml",
            "The configuration that should be loaded on startup.", 0, 0, true);
    public static final Option SHOW_HUD = general("ShowHUD", Type.BOOLEAN, "true", "true",
            "If this is true, it will render the info overlay", 0, 0, false);
    public static final Option REPLACE_DEBUG = general("replaceDebug", Type.BOOLEAN, "false", "false",
            "Replace the debug overlay (F3) with the InGameInfoXML overlay.", 0, 0, false);
    public static final Option SHOW_IN_CHAT = general("showInChat", Type.BOOLEAN, "true", "false",
            "Display the overlay in chat.", 0, 0, false);
    public static final Option SHOW_ON_PLAYER_LIST = general("showOnPlayerList", Type.BOOLEAN, "true", "false",
            "Display the overlay on the player list.", 0, 0, false);
    public static final Option SCALE = general("scale(new)", Type.INTEGER, "10", "5",
            "The overlay will be scaled by this amount.(use this one, the other is deprecated)", 1, 20, false);
    public static final Option FILE_INTERVAL = general("fileInterval", Type.INTEGER, "5", "5",
            "The interval between file reads for the 'file' tag (in seconds).", 1, 60, false);

    static {
        for (Alignment alignment : Alignment.values()) {
            String name = alignment.name().toLowerCase(Locale.ENGLISH);
            String pack = alignment == Alignment.TOPLEFT ? "2 50" : alignment.defaultXY;
            Option option = new Option("alignment", name, Type.STRING, alignment.defaultXY, pack,
                    "Offsets for " + alignment.name() + " (X<space>Y).", 0, 0, false);
            OPTIONS.add(option);
            option.apply();
        }
    }

    private static Path file;
    private static String keyName = FILENAME.value;

    private Config() {
    }

    /** A file of the mod's own beside the options file; null before the options are read. */
    @Nullable
    public static Path besideOptions(String name) {
        return file == null ? null : file.resolveSibling(name);
    }

    /** Whether the top-left offsets are still the ones a new file starts with, so the player has not placed them. */
    public static boolean topLeftUntouched() {
        Option option = options("alignment").get(Alignment.TOPLEFT.ordinal());
        return option.value.equals(option.packValue);
    }

    private static Option general(String name, Type type, String modDefault, String pack, String comment, int min,
                                  int max, boolean restart) {
        Option option = new Option("general", name, type, modDefault, pack, comment, min, max, restart);
        OPTIONS.add(option);
        return option;
    }

    /** The options of one category, in the file's (and the screen's) order. */
    public static List<Option> options(String category) {
        List<Option> result = new ArrayList<>();
        for (Option option : OPTIONS) {
            if (option.category.equals(category)) result.add(option);
        }
        return result;
    }

    /** Sets the file and reads it. */
    public static void init(Path path) {
        file = path;
        load();
    }

    /** The options file's name, which a copy from 1.7.10 spells InGameInfoXML.cfg. */
    public static String fileName() {
        return file == null ? InGameInfoXML.MODID + ".cfg" : file.getFileName().toString();
    }

    /**
     * A file's text, with U+FFFD for what is not UTF-8, as Forge 1.7.10 reads it: one letter saved in another
     * encoding must not lose every setting.
     */
    public static String read(Path path) throws IOException {
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    public static void load() {
        if (file == null) return;
        if (Files.exists(file)) {
            try {
                String category = "";
                for (String raw : (Iterable<String>) read(file).lines()::iterator) {
                    String line = raw.replace("\uFEFF", "").trim();
                    if (line.startsWith("#") || line.isEmpty()) continue;
                    if (line.endsWith("{")) {
                        category = line.substring(0, line.length() - 1).trim();
                        continue;
                    }
                    int eq = line.indexOf('=');
                    if (eq < 2 || line.charAt(1) != ':') continue;
                    String key = line.substring(2, eq).replace("\"", "").trim();
                    for (Option option : OPTIONS) {
                        if (option.category.equals(category) && option.name.equalsIgnoreCase(key)) {
                            option.set(line.substring(eq + 1));
                        }
                    }
                }
            } catch (IOException e) {
                InGameInfoXML.LOGGER.error("Could not read {}", file, e);
            }
        }
        for (Option option : OPTIONS) option.apply();
        readKeyName();
        save();
    }

    /**
     * The template name the toggle key works from. {@code /igi load} stores its name in the file without changing this:
     * only reading the options again or saving a change in the config screen does (InGame Info XML, ConfigurationHandler.configName).
     */
    public static String keyName() {
        return keyName;
    }

    public static void readKeyName() {
        keyName = FILENAME.value;
    }

    public static void save() {
        if (file == null) return;
        StringBuilder out = new StringBuilder("# Configuration file\n\n");
        for (String category : new String[] {"alignment", "general"}) {
            List<Option> sorted = options(category);
            sorted.sort(Comparator.comparing(o -> o.name));
            out.append(category).append(" {\n");
            for (int i = 0; i < sorted.size(); i++) {
                Option o = sorted.get(i);
                if (i > 0) out.append('\n');
                String key = o.name.matches("[A-Za-z0-9._-]+") ? o.name : "\"" + o.name + "\"";
                out.append("    # ").append(o.comment).append('\n');
                out.append("    ").append(o.type == Type.BOOLEAN ? 'B' : o.type == Type.INTEGER ? 'I' : 'S')
                        .append(':').append(key).append('=').append(o.value).append('\n');
            }
            out.append("}\n\n\n");
        }
        try {
            Files.createDirectories(file.getParent());
            String text = out.toString();
            if (!Files.exists(file) || !read(file).equals(text)) {
                Files.writeString(file, text, StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            InGameInfoXML.LOGGER.error("Could not write {}", file, e);
        }
    }

    public static float hudScale() {
        Minecraft mc = Minecraft.getInstance();
        return SCALE.getInt() / 10.0F * (chosenGuiScale(mc) / (float) mc.getWindow().getGuiScale());
    }

    /** The screen's size in HUD units. */
    public static int hudSize(int pixels) {
        int guiSize = (int) Math.ceil(pixels / (double) chosenGuiScale(Minecraft.getInstance()));
        return (int) (guiSize / (SCALE.getInt() / 10.0F));
    }

    /**
     * The GUI scale as the player chose it. With Force Unicode Font this game raises an odd one by one, which
     * GT New Horizons did not, so the HUD keeps the chosen size.
     */
    private static int chosenGuiScale(Minecraft mc) {
        return mc.options.forceUnicodeFont().get()
                ? mc.getWindow().calculateScale(mc.options.guiScale().get(), false)
                : (int) mc.getWindow().getGuiScale();
    }
}

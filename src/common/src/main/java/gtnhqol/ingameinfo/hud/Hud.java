package gtnhqol.ingameinfo.hud;

import gtnhqol.ingameinfo.Alignment;
import gtnhqol.ingameinfo.Compat;
import gtnhqol.ingameinfo.Config;
import gtnhqol.ingameinfo.InGameInfoXML;
import gtnhqol.ingameinfo.parser.TemplateParser;
import gtnhqol.ingameinfo.parser.TemplatePrinter;
import gtnhqol.ingameinfo.tag.Tag;
import gtnhqol.ingameinfo.value.Value;
import gtnhqol.ingameinfo.value.Values;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
//#if <=1.21.1
import net.minecraft.client.gui.GuiGraphics;
//#else
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#endif
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
//#if <=1.20.1
import net.minecraft.world.scores.Scoreboard;
//#else
import net.minecraft.world.scores.DisplaySlot;
//#endif
import org.jetbrains.annotations.Nullable;

/** The HUD: the loaded template, its lines and when they are drawn (InGame Info XML, InGameInfoCore.java). */
public final class Hud {

    /** The templates shipped with the mod, copied into the folder when it does not exist yet. */
    private static final String[] TEMPLATES = {
            "InGameInfo.xml", "InGameInfo_de_DE.xml", "InGameInfo_es_ES.xml", "InGameInfo_fr_FR.xml",
            "InGameInfo_ja_JP.xml", "InGameInfo_ko_KR.xml", "InGameInfo_pl_PL.xml", "InGameInfo_pt_BR.xml",
            "InGameInfo_ru_RU.xml", "InGameInfo_tr_TR.xml", "InGameInfo_zh_CN.xml"};
    private static final String BUILT_IN = "/assets/ingameinfoxml/templates/";
    /** SHA-256 of layout() of InGameInfo_zh_CN.xml as 0.1.0 and 0.1.1 shipped it, naming biomes by 1.7.10's numbers. */
    private static final String OLD_ZH_CN = "af180ebdf31a1fe6b91d9c528849812cb7a5e73ea699a3c9ba471b8e87b637cd";

    private static Path directory;
    @Nullable
    private static Path templateFile;
    @Nullable
    private static String baseName;
    private static String extension = ".xml";
    private static boolean started;
    private static boolean needsRefresh;
    private static boolean shippedTemplate;
    private static boolean minimapChecked;
    private static final Map<Alignment, List<List<Value>>> FORMAT = new EnumMap<>(Alignment.class);
    private static final Map<Alignment, List<Line>> LINES = new EnumMap<>(Alignment.class);

    private Hud() {
    }

    /** Sets the template folder and, on the first run, puts the pack's templates in it. */
    public static void init(Path folder) {
        directory = folder;
        if (Files.exists(folder)) {
            updateOldTemplate(folder.resolve("InGameInfo_zh_CN.xml"));
            return;
        }
        try {
            Files.createDirectories(folder);
            for (String name : TEMPLATES) {
                try (InputStream in = Hud.class.getResourceAsStream(BUILT_IN + name)) {
                    if (in != null) Files.copy(in, folder.resolve(name));
                }
            }
        } catch (IOException e) {
            InGameInfoXML.LOGGER.error("Could not write the templates to {}", folder, e);
        }
    }

    /** Replaces a template an earlier version of the mod wrote, unless someone has changed it since. */
    private static void updateOldTemplate(Path file) {
        if (!Files.isRegularFile(file)) return;
        try (InputStream in = Hud.class.getResourceAsStream(BUILT_IN + file.getFileName())) {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(layout(Config.read(file)).getBytes(StandardCharsets.UTF_8));
            if (in != null && HexFormat.of().formatHex(hash).equals(OLD_ZH_CN)) {
                Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | NoSuchAlgorithmException e) {
            InGameInfoXML.LOGGER.error("Could not update {}", file, e);
        }
    }

    public static Path directory() {
        return directory;
    }

    /** The name with the game's language before the extension. */
    private static String localeName(String filename) {
        String[] parts = filename.split("\\.", 2);
        String language = Minecraft.getInstance().options.languageCode;
        return parts[0] + "_" + language + (parts.length > 1 ? "." + parts[1] : "");
    }

    /**
     * The path of that name in the template folder, or null where it cannot name a file: Windows allows no
     * {@code ? * : " < > |} and no trailing space, and a typed name may have them.
     */
    @Nullable
    public static Path file(String name) {
        try {
            return directory.resolve(name);
        } catch (InvalidPathException e) {
            return null;
        }
    }

    /** The file of that name in the folder, or null. Case matters where the file system says so, as in 1.7.10. */
    @Nullable
    private static Path find(String name) {
        Path file = file(name);
        return file != null && Files.isRegularFile(file) ? file : null;
    }

    /** The language's file. Case is ignored: modern language codes are lower case and the pack's file names are not. */
    @Nullable
    private static Path findLocale(String name) {
        Path direct = find(name);
        if (direct != null) return direct;
        if (name.indexOf('/') >= 0 || name.indexOf('\\') >= 0) return null;
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(p -> p.getFileName().toString().equalsIgnoreCase(name) && Files.isRegularFile(p))
                    .findFirst().orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    public static boolean hasFileWithLocale(String filename) {
        return findLocale(localeName(filename)) != null || find(filename) != null;
    }

    public static void setFileWithLocale(String filename) {
        Path localised = findLocale(localeName(filename));
        if (localised != null) {
            setFile(localised, localised.getFileName().toString(), filename);
        } else {
            setFile(find(filename), filename, filename);
        }
    }

    private static boolean setFile(@Nullable Path file, String name, String base) {
        if (file != null) {
            templateFile = file;
            baseName = base;
            if (name.endsWith(".xml")) extension = ".xml";
            else if (name.endsWith(".json")) extension = ".json";
            else if (name.endsWith(".txt")) extension = ".txt";
            return true;
        }
        templateFile = null;
        extension = ".xml";
        baseName = null;
        return false;
    }

    @Nullable
    public static String baseName() {
        return baseName;
    }

    /** {@code /igi load}: switches to the named file and reads it. */
    public static boolean load(String filename) {
        return setFile(find(filename), filename, filename) && reload();
    }

    /** Reads the current template file, or the mod's built-in one when there is none. */
    public static boolean reload() {
        needsRefresh = true;
        FORMAT.clear();
        shippedTemplate = isShippedTemplate();
        try (InputStream in = open()) {
            if (in != null && TemplateParser.parse(in, extension, FORMAT)) return true;
        } catch (IOException e) {
            InGameInfoXML.LOGGER.error("Could not read the template", e);
        }
        FORMAT.clear();
        return false;
    }

    @Nullable
    private static InputStream open() throws IOException {
        if (templateFile != null && Files.isRegularFile(templateFile)) return Files.newInputStream(templateFile);
        // InGame Info XML's own default, not the pack's template.
        return Hud.class.getResourceAsStream("/assets/ingameinfoxml/InGameInfo.xml");
    }

    /** Whether the template about to be read is one the mod came with, comments and line ends aside. */
    private static boolean isShippedTemplate() {
        if (templateFile == null || !Files.isRegularFile(templateFile)) return true;
        // Where the file system ignores case, the file is named here as the game spells its language.
        String name = templateFile.getFileName().toString();
        for (String shipped : TEMPLATES) {
            if (!shipped.equalsIgnoreCase(name)) continue;
            try (InputStream in = Hud.class.getResourceAsStream(BUILT_IN + shipped)) {
                return in != null && layout(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                        .equals(layout(Config.read(templateFile)));
            } catch (IOException e) {
                return false;
            }
        }
        return false;
    }

    private static String layout(String xml) {
        return xml.replaceAll("(?s)<!--.*?-->", "").replace("\r", "");
    }

    /**
     * Once per install: puts Xaero's Minimap in the top-right corner, where GT New Horizons has its map, if the map and
     * the top-left text are both still where they started. A file records that this was looked at, so a player who
     * moves the map back is left alone.
     */
    private static void moveMinimapOnce() {
        if (minimapChecked || !XaeroMinimap.installed()) return;
        Path marker = Config.besideOptions(InGameInfoXML.MODID + "-xaero.txt");
        if (marker == null) return;
        if (Files.exists(marker)) {
            minimapChecked = true;
            return;
        }
        Boolean untouched = XaeroMinimap.whereXaeroPutIt();
        if (untouched == null) return;
        minimapChecked = true;
        try {
            Files.writeString(marker, "InGame Info XML has looked at where Xaero's Minimap is and will not move it again.\n",
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            InGameInfoXML.LOGGER.error("Could not write {}; leaving Xaero's Minimap where it is", marker, e);
            return;
        }
        if (untouched && shippedTemplate && Config.topLeftUntouched()) XaeroMinimap.moveToTopRight();
    }

    /**
     * Moves the top-left block right of a minimap in that corner, and up level with it unless a boss bar needs
     * the top of the screen. GT New Horizons had no map there, so this is only for a shipped template at the shipped
     * offsets: a layout the player has set up stays where they put it.
     */
    private static void avoidMinimap(Minecraft mc, List<Line> lines) {
        if (!shippedTemplate || !Config.topLeftUntouched()) return;
        XaeroMinimap.Bounds map = XaeroMinimap.bounds(mc);
        if (map == null) return;
        float scale = Config.hudScale();
        int top = Alignment.TOPLEFT.getY(0, 0);
        boolean inTheCorner = map.left() / scale < 100
                && map.top() / scale < Alignment.TOPLEFT.getY(0, lines.size() * 10)
                && map.bottom() / scale > top;
        if (!inTheCorner) return;
        int right = (int) Math.ceil(map.right() / scale);
        int up = Compat.bossBar(mc) ? 0 : Math.min(0, (int) (map.mapTop() / scale) - top);
        for (Line line : lines) {
            line.x += right;
            line.y += up;
        }
    }

    /** {@code /igi save}: writes the loaded template in the format the name asks for. */
    public static boolean save(String filename) {
        Path file = file(filename);
        return file != null && TemplatePrinter.print(file, filename, FORMAT);
    }

    /** Chooses the file for the language and reads it; on the first tick and after every resource reload. */
    public static void restart() {
        if (!started) {
            started = true;
            setFileWithLocale(Config.FILENAME.get());
        } else if (baseName != null) {
            setFileWithLocale(baseName);
        }
        reload();
        HudText.forget();
    }

    public static boolean started() {
        return started;
    }

    /** Spaces at least as wide as {@code width}. */
    static String spaces(int width) {
        StringBuilder spaces = new StringBuilder();
        while (Minecraft.getInstance().font.width(spaces.toString()) < width) spaces.append(' ');
        return spaces.toString();
    }

    /** Works out every line; called at the end of a client tick while the HUD shows. */
    public static void tick(Minecraft mc) {
        int width = Config.hudSize(mc.getWindow().getWidth());
        int height = Config.hudSize(mc.getWindow().getHeight());
        Tag.update(mc);

        if (needsRefresh) {
            needsRefresh = false;
            LINES.clear();
            for (Alignment alignment : Alignment.values()) {
                List<Line> lines = new ArrayList<>();
                for (List<Value> line : FORMAT.getOrDefault(alignment, List.of())) lines.add(new Line(alignment, line));
                LINES.put(alignment, lines);
            }
        }

        for (Alignment alignment : Alignment.values()) {
            int active = 0;
            for (Line line : LINES.getOrDefault(alignment, List.of())) {
                line.update(active, width, height, HudText::width);
                if (line.active) active++;
            }
        }
        moveMinimapOnce();
        avoidMinimap(mc, LINES.getOrDefault(Alignment.TOPLEFT, List.of()));
        Values.FileValue.tick();
    }

    /** Whether the HUD shows right now (InGame Info XML, handler/Ticker.java). */
    public static boolean shows(Minecraft mc) {
        if (!Config.SHOW_HUD.getBoolean() || mc.level == null || mc.player == null) return false;
        if (Compat.profilerChart(mc)) return true;
        if (Config.REPLACE_DEBUG.getBoolean() != Compat.debugOpen(mc)) return false;
        if (Compat.guiHidden(mc)) return false;
        if (!Config.SHOW_ON_PLAYER_LIST.getBoolean() && mc.options.keyPlayerList.isDown()) {
            //#if <=1.20.1
            boolean listObjective = mc.level.getScoreboard().getDisplayObjective(Scoreboard.DISPLAY_SLOT_LIST) != null;
            //#else
            boolean listObjective = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.LIST) != null;
            //#endif
            if (!mc.hasSingleplayerServer() || mc.player.connection.getOnlinePlayers().size() > 1 || listObjective) {
                return false;
            }
        }
        Screen screen = Compat.screen(mc);
        if (screen == null) return true;
        return Config.SHOW_IN_CHAT.getBoolean() && screen instanceof ChatScreen;
    }

    //#if <=1.21.1
    public static void render(GuiGraphics graphics) {
    //#else
    public static void render(GuiGraphicsExtractor graphics) {
    //#endif
        Minecraft mc = Minecraft.getInstance();
        if (!shows(mc)) return;
        float scale = Config.hudScale();
        HudText.startFrame();
        boolean items = false;
        for (Alignment alignment : Alignment.values()) {
            for (Line line : LINES.getOrDefault(alignment, List.of())) {
                if (line.active) HudText.draw(graphics, line.text, line.x, line.y, scale);
                for (Icon icon : line.shown) {
                    Draw.icon(graphics, icon, line.x + icon.x, line.y, scale);
                    items |= icon instanceof Icon.Item;
                }
            }
        }
        //#if <=1.21.1
        if (items) Draw.forgetDepth(graphics);
        //#endif
    }

    /** Forgets everything about the world that was left. */
    public static void leftWorld() {
        for (List<Line> lines : LINES.values()) {
            for (Line line : lines) {
                line.active = false;
                line.shown.clear();
            }
        }
        Tag.leftWorld();
    }
}

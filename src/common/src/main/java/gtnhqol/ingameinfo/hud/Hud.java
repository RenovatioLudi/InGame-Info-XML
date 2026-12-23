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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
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

    private static Path directory;
    @Nullable
    private static Path templateFile;
    @Nullable
    private static String baseName;
    private static String extension = ".xml";
    private static boolean started;
    private static boolean needsRefresh;
    private static final Map<Alignment, List<List<Value>>> FORMAT = new EnumMap<>(Alignment.class);
    private static final Map<Alignment, List<Line>> LINES = new EnumMap<>(Alignment.class);

    private Hud() {
    }

    /** Sets the template folder and, on the first run, puts the pack's templates in it. */
    public static void init(Path folder) {
        directory = folder;
        if (Files.exists(folder)) return;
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

    public static Path directory() {
        return directory;
    }

    /** The name with the game's language before the extension. */
    private static String localeName(String filename) {
        String[] parts = filename.split("\\.", 2);
        String language = Minecraft.getInstance().options.languageCode;
        return parts[0] + "_" + language + (parts.length > 1 ? "." + parts[1] : "");
    }

    /** The file of that name in the folder, or null. Case matters where the file system says so, as in 1.7.10. */
    @Nullable
    private static Path find(String name) {
        Path file = directory.resolve(name);
        return Files.isRegularFile(file) ? file : null;
    }

    /** The language's file. Case is ignored: modern language codes are lower case and the pack's file names are not. */
    @Nullable
    private static Path findLocale(String name) {
        Path direct = directory.resolve(name);
        if (Files.isRegularFile(direct)) return direct;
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

    /** {@code /igi save}: writes the loaded template in the format the name asks for. */
    public static boolean save(String filename) {
        return TemplatePrinter.print(directory.resolve(filename), filename, FORMAT);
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
        for (Alignment alignment : Alignment.values()) {
            for (Line line : LINES.getOrDefault(alignment, List.of())) {
                if (line.active) HudText.draw(graphics, line.text, line.x, line.y, scale);
                for (Icon icon : line.shown) Draw.icon(graphics, icon, line.x + icon.x, line.y, scale);
            }
        }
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

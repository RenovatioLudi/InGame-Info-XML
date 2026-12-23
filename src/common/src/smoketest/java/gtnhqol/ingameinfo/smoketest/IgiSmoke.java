package gtnhqol.ingameinfo.smoketest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import gtnhqol.ingameinfo.Alignment;
import gtnhqol.ingameinfo.Config;
import gtnhqol.ingameinfo.InGameInfoXML;
import gtnhqol.ingameinfo.hud.Hud;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * InGame Info XML smoke test driver, built into its own dev-only jar. It runs the commands of
 * ingameinfoxml-smoketest/script.txt one per tick and writes out.log and shots/ next to it.
 */
public final class IgiSmoke {

    private static final Logger LOG = LoggerFactory.getLogger("IGI-SMOKE");
    private static final String WORLD = "ingameinfoxmltest";

    private final Deque<String> queue = new ArrayDeque<>();
    private final Path dir = Path.of("ingameinfoxml-smoketest").toAbsolutePath();
    private final Path out = dir.resolve("out.log");
    private final Map<String, int[]> frames = new HashMap<>();
    private int waitTicks, menuTicks, worldTicks, errors, passes, fails;
    private boolean started, waitingForWorld;
    private volatile boolean shotPending;
    private int frameWidth;
    private Runnable restoreOthers = () -> { };

    public IgiSmoke() {
        try {
            Files.createDirectories(dir.resolve("shots"));
            Files.writeString(out, "");
            Path script = dir.resolve("script.txt");
            if (Files.exists(script)) queue.addAll(Files.readAllLines(script));
        } catch (IOException e) {
            throw new RuntimeException("InGame Info XML smoke test: cannot set up " + dir, e);
        }
        report("driver loaded");
    }

    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!started) {
            if (!SmokeVersion.menuUp(mc)) {
                menuTicks = 0;
                return;
            }
            if (++menuTicks < 40) return;
            started = true;
            report("READY title screen");
        }
        if (waitingForWorld) {
            if (mc.player == null || mc.level == null || SmokeVersion.screen(mc) != null) {
                if (++worldTicks == 2400) {
                    errors++;
                    report("ERROR the world did not open");
                    quit(mc);
                }
                return;
            }
            waitingForWorld = false;
            waitTicks = 60;
            report("IN_WORLD " + WORLD);
            return;
        }
        if (shotPending) return;
        if (waitTicks > 0) {
            waitTicks--;
            return;
        }
        while (!queue.isEmpty()) {
            String line = queue.poll().strip();
            if (line.isEmpty() || line.startsWith("#")) continue;
            try {
                run(mc, line);
            } catch (Throwable t) {
                errors++;
                StringWriter sw = new StringWriter();
                t.printStackTrace(new PrintWriter(sw));
                report("ERROR in '" + line + "': " + sw);
            }
            break;
        }
    }

    private void oldConfig(Minecraft mc, String source) throws IOException {
        Path config = mc.gameDirectory.toPath().resolve("config");
        if (!source.equals("off")) {
            // Under the mod's name, so the runner removes it after the run.
            Path copy = config.resolve(InGameInfoXML.MODID + "-1710");
            Path templates = copy.resolve("InGameInfoXML");
            Files.createDirectories(templates);
            if (source.isEmpty()) {
                copyResource("1710/InGameInfoXML.cfg", copy.resolve("InGameInfoXML.cfg"));
                copyResource("1710/Old.xml", templates.resolve("Old.xml"));
            } else {
                Path from = Path.of(source);
                try (Stream<Path> files = Files.walk(from)) {
                    for (Path file : files.filter(Files::isRegularFile).toList()) {
                        Files.copy(file, copy.resolve(from.relativize(file).toString()),
                                StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            config = copy;
        }
        InGameInfoXML.init(config);
        // What a game start does with that folder: the configured file, not the one shown last.
        Hud.setFileWithLocale(Config.FILENAME.get());
        Hud.restart();
        report("config folder " + config);
        waitTicks = 20;
    }

    private void copyResource(String name, Path to) throws IOException {
        try (InputStream in = IgiSmoke.class.getResourceAsStream("/ingameinfoxml-smoketest/" + name)) {
            Files.copy(in, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void run(Minecraft mc, String line) throws Exception {
        String[] a = line.split("\\s+");
        String rest = line.substring(a[0].length()).strip();
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "section" -> report("== " + rest);
            case "world" -> {
                SmokeVersion.openWorld(mc, WORLD);
                waitingForWorld = true;
                report("opening world " + WORLD);
            }
            case "wait" -> waitTicks = Integer.parseInt(a[1]);
            case "hidemods" -> hideMods(mc);
            case "cmd" -> command(mc, rest);
            case "client" -> {
                mc.player.connection.sendCommand(rest);
                report("client /" + rest);
                waitTicks = 10;
            }
            // tab <name> <command...>: what Tab in the chat box would offer for the command typed so far
            case "tab" -> {
                String typed = rest.substring(a[1].length()).strip();
                var connection = mc.player.connection;
                //#if >=26.4
                var offered = connection.commandSuggestions()
                        .parse(typed, connection.getSuggestionsProvider()).computeSuggestions();
                //#else
                var dispatcher = connection.getCommands();
                var offered = dispatcher.getCompletionSuggestions(
                        dispatcher.parse(typed, connection.getSuggestionsProvider()));
                //#endif
                List<String> names = offered.isDone()
                        ? offered.join().getList().stream().map(suggestion -> suggestion.getText()).toList()
                        : List.of();
                check("tab /" + typed + " offers " + a[1], names.contains(a[1]), names.toString());
            }
            case "look" -> {
                mc.player.setYRot(Float.parseFloat(a[1]));
                mc.player.setXRot(Float.parseFloat(a[2]));
                mc.player.yRotO = mc.player.getYRot();
                mc.player.xRotO = mc.player.getXRot();
            }
            case "ready" -> ready(mc);
            case "template" -> {
                try (InputStream in = IgiSmoke.class.getResourceAsStream("/ingameinfoxml-smoketest/" + a[1])) {
                    Files.copy(in, Hud.directory().resolve(a[1]), StandardCopyOption.REPLACE_EXISTING);
                }
                check("load " + a[1], Hud.load(a[1]), Hud.directory().toString());
                waitTicks = 10;
            }
            // the game's Force Unicode Font option
            case "forceunicode" -> mc.options.forceUnicodeFont().set(Boolean.parseBoolean(a[1]));
            // oldconfig [folder|off]: read options and templates as from a config folder copied from 1.7.10, this
            // driver's small one without a folder; off goes back to the instance's own
            case "oldconfig" -> oldConfig(mc, rest);
            case "guiscale" -> {
                mc.options.guiScale().set(Integer.parseInt(a[1]));
                SmokeVersion.resizeGui(mc);
                waitTicks = 20;
                check("gui scale " + a[1], mc.getWindow().getGuiScale() == Integer.parseInt(a[1]),
                        mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
            }
            case "cleartoasts" -> SmokeVersion.clearOverlays(mc);
            case "shot" -> shot(mc, Arrays.copyOfRange(a, 1, a.length));
            case "same" -> same(a[1], a[2], Integer.parseInt(a[3]), Integer.parseInt(a[4]),
                    Integer.parseInt(a[5]), Integer.parseInt(a[6]));
            case "expect" -> {
                String text = hudLine(Alignment.valueOf(a[1].toUpperCase(Locale.ROOT)), Integer.parseInt(a[2]));
                String want = a.length > 3 ? line.split("\\s+", 4)[3] : "";
                want = want.replace("$user", mc.player.getScoreboardName());
                check("HUD " + a[1] + " line " + a[2] + " is '" + want + "'", want.equals(text), "'" + text + "'");
            }
            case "match" -> {
                String text = hudLine(Alignment.valueOf(a[1].toUpperCase(Locale.ROOT)), Integer.parseInt(a[2]));
                String want = line.split("\\s+", 4)[3];
                check("HUD " + a[1] + " line " + a[2] + " matches '" + want + "'", text.matches(want), "'" + text + "'");
            }
            // icons <anchor> <line> <count>: how many pictures that line draws
            case "icons" -> {
                Field lines = Hud.class.getDeclaredField("LINES");
                lines.setAccessible(true);
                Object line2 = ((List<?>) ((Map<?, ?>) lines.get(null))
                        .get(Alignment.valueOf(a[1].toUpperCase(Locale.ROOT)))).get(Integer.parseInt(a[2]));
                Field shown = line2.getClass().getDeclaredField("shown");
                shown.setAccessible(true);
                int count = ((Collection<?>) shown.get(line2)).size();
                check("HUD " + a[1] + " line " + a[2] + " draws " + a[3] + " icons", count == Integer.parseInt(a[3]),
                        String.valueOf(count));
            }
            case "file" -> {
                Path file = Hud.directory().resolve(a[1]);
                check("file " + a[1] + " written", Files.isRegularFile(file) && Files.size(file) > 0, file.toString());
            }
            case "hud" -> {
                boolean want = a[1].equals("on");
                check("HUD is " + a[1], Config.SHOW_HUD.getBoolean() == want, String.valueOf(Config.SHOW_HUD.getBoolean()));
            }
            case "presskey" -> {
                // The toggle key has no default: give it F19 for one press. A key another mod also has would reach
                // only one of the two on Fabric.
                InputConstants.Key spare = InputConstants.getKey("key.keyboard.f19");
                InGameInfoXML.toggle.setKey(spare);
                KeyMapping.resetMapping();
                KeyMapping.click(spare);
                InGameInfoXML.toggle.setKey(InputConstants.UNKNOWN);
                KeyMapping.resetMapping();
                waitTicks = 5;
            }
            case "screen" -> {
                Screen s = SmokeVersion.screen(mc);
                String name = s == null ? "none" : s.getClass().getSimpleName();
                check("screen is " + a[1], name.equals(a[1]), name);
            }
            case "category" -> openCategory(mc, Integer.parseInt(a[1]));
            case "layout" -> layout(mc, a[1]);
            case "locked" -> locked(mc);
            case "mouse" -> mouse(mc);
            case "search" -> ((EditBox) field(SmokeVersion.screen(mc), "searchBox")).setValue(rest);
            case "nosearch" -> {
                String kept = ((EditBox) field(SmokeVersion.screen(mc), "searchBox")).getValue();
                check("the search box is empty", kept.isEmpty(), "'" + kept + "'");
            }
            case "type" -> {
                for (GuiEventListener child : SmokeVersion.screen(mc).children()) {
                    if (child instanceof EditBox box) {
                        box.setValue(rest);
                        report("typed " + rest);
                        waitTicks = 5;
                        return;
                    }
                }
                check("a text field to type '" + rest + "' into", false, "none");
            }
            case "close" -> {
                Screen s = SmokeVersion.screen(mc);
                if (s != null) s.onClose();
                waitTicks = 10;
            }
            // the config screen's Done button
            case "done" -> {
                Screen s = SmokeVersion.screen(mc);
                Method done = s.getClass().getDeclaredMethod("done");
                done.setAccessible(true);
                done.invoke(s);
                waitTicks = 10;
            }
            case "quit" -> quit(mc);
            default -> {
                errors++;
                report("ERROR unknown command '" + line + "'");
            }
        }
    }

    private void quit(Minecraft mc) {
        restoreOthers.run();
        report("QUIT errors=" + errors + " passes=" + passes + " fails=" + fails);
        queue.clear();
        mc.stop();
    }

    /**
     * Turns off what other parts of the game draw over the HUD: the autosave icon, and FTB Chunks' minimap, which is
     * switched back before the game closes.
     */
    private void hideMods(Minecraft mc) {
        mc.options.showAutosaveIndicator().set(false);
        try {
            Class<?> config;
            try {
                config = Class.forName("dev.ftb.mods.ftbchunks.client.FTBChunksClientConfig");
            } catch (ClassNotFoundException moved) {
                // where FTB Chunks 26.1 keeps it
                config = Class.forName("dev.ftb.mods.ftbchunks.config.FTBChunksClientConfig");
            }
            Object value = config.getField("MINIMAP_ENABLED").get(null);
            Method get = value.getClass().getMethod("get");
            Method set = null;
            for (Method m : value.getClass().getMethods()) {
                if (m.getName().equals("set") && m.getParameterCount() == 1) set = m;
            }
            Object before = get.invoke(value);
            Method setter = set;
            setter.invoke(value, Boolean.FALSE);
            restoreOthers = () -> {
                try {
                    setter.invoke(value, before);
                } catch (ReflectiveOperationException e) {
                    report("ERROR could not turn the minimap back on: " + e);
                }
            };
            report("FTB Chunks minimap off until quit");
        } catch (ClassNotFoundException e) {
            report("no FTB Chunks minimap");
        } catch (ReflectiveOperationException | RuntimeException e) {
            report("could not turn off the FTB Chunks minimap: " + e);
        }
    }

    private void command(Minecraft mc, String command) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> server.getCommands()
                .performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command));
        report("server /" + command);
        waitTicks = 5;
    }

    /** The state the GTNH reference shots were taken in: blind, looking straight up at black wool. */
    private void ready(Minecraft mc) {
        check("window 1280x720", mc.getWindow().getScreenWidth() == 1280 && mc.getWindow().getScreenHeight() == 720,
                mc.getWindow().getScreenWidth() + "x" + mc.getWindow().getScreenHeight());
        check("blindness", mc.player.hasEffect(MobEffects.BLINDNESS), "");
        BlockPos above = BlockPos.containing(mc.player.getX(), mc.player.getY() + 2.5, mc.player.getZ());
        String block = mc.level.getBlockState(above).getBlock().getDescriptionId();
        check("black wool overhead", block.endsWith("black_wool"), block + " at " + above);
        check("looking up", mc.player.getXRot() == -90, String.valueOf(mc.player.getXRot()));
    }

    private void shot(Minecraft mc, String[] names) {
        shotPending = true;
        waitTicks = 8;
        SmokeVersion.screenshot(mc, image -> {
            try (image) {
                for (String name : names) image.writeToFile(dir.resolve("shots").resolve(name + ".png"));
                int[] pixels = new int[image.getWidth() * image.getHeight()];
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) pixels[y * image.getWidth() + x] = SmokeVersion.argb(image, x, y);
                }
                frameWidth = image.getWidth();
                for (String name : names) frames.put(name, pixels);
                report("SHOT " + String.join(" ", names) + " " + image.getWidth() + "x" + image.getHeight());
            } catch (IOException e) {
                errors++;
                report("ERROR shot " + names[0] + ": " + e);
            } finally {
                shotPending = false;
            }
        });
    }

    /** Two shots of this run look the same inside a rectangle, as pixdiff.py counts it, and something is drawn in it. */
    private void same(String first, String second, int x, int y, int w, int h) {
        int[] a = frames.get(first), b = frames.get(second);
        if (a == null || b == null) {
            check(first + " and " + second + " taken", false, "");
            return;
        }
        int different = 0, lit = 0;
        for (int py = y; py < y + h; py++) {
            for (int px = x; px < x + w; px++) {
                int i = py * frameWidth + px;
                for (int shift = 0; shift <= 16; shift += 8) {
                    if (Math.abs((a[i] >> shift & 255) - (b[i] >> shift & 255)) > 24) {
                        different++;
                        break;
                    }
                }
                if ((a[i] & 0x808080) != 0) lit++;
            }
        }
        check(second + " equals " + first + " in " + x + "," + y + "," + w + "," + h, different == 0 && lit > 0,
                different + " pixels differ, " + lit + " lit");
    }

    /** The worked out text of a HUD line without its colour codes. */
    private static String hudLine(Alignment alignment, int index) throws ReflectiveOperationException {
        Field lines = Hud.class.getDeclaredField("LINES");
        lines.setAccessible(true);
        List<?> list = (List<?>) ((Map<?, ?>) lines.get(null)).get(alignment);
        if (list == null || index >= list.size()) return "(no line)";
        Object hudLine = list.get(index);
        Field text = hudLine.getClass().getDeclaredField("text");
        text.setAccessible(true);
        return ((String) text.get(hudLine)).replaceAll("§.", "");
    }

    /** Clicks the nth category button of the config screen: the 300 wide ones, which draw their own label. */
    private void openCategory(Minecraft mc, int index) {
        Screen screen = SmokeVersion.screen(mc);
        int seen = 0;
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget && widget.getWidth() == 300 && seen++ == index) {
                SmokeVersion.click(screen, widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0,
                        false);
                report("clicked category " + index);
                waitTicks = 10;
                return;
            }
        }
        check("category button " + index, false, screen.getClass().getSimpleName() + " has " + seen);
    }

    /** Positions and sizes of the screens' controls. */
    private void layout(Minecraft mc, String which) throws ReflectiveOperationException {
        Screen screen = SmokeVersion.screen(mc);
        int width = screen.width, height = screen.height;
        List<AbstractWidget> widgets = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget) widgets.add(widget);
        }
        if (which.equals("taglist")) {
            EditBox search = widgets.stream().filter(EditBox.class::isInstance).map(EditBox.class::cast).findFirst().orElseThrow();
            rect("search box", search, width / 2 - 155, height - 24, 150, 18);
            AbstractWidget done = widgets.stream().filter(w -> !(w instanceof EditBox)).findFirst().orElseThrow();
            rect("Done button", done, width / 2 + 5, height - 25, 150, 20);
            Object scroll = field(screen, "scroll");
            int listWidth = Math.min(Math.max(width, 400), 440);
            String got = field(scroll, "top") + " " + field(scroll, "bottom") + " " + field(scroll, "slot") + " "
                    + field(scroll, "barX");
            String want = 18 + " " + (height - 30) + " " + 24 + " " + (width / 2 + listWidth / 2 - 6);
            check("list top, bottom, row height, scroll bar x = " + want, want.equals(got), got);
            return;
        }

        boolean category = which.equals("category");
        List<AbstractWidget> undoReset = widgets.stream().filter(w -> w.getWidth() == 18 && w.getHeight() == 18).toList();
        int rows = undoReset.size() / 2;
        int top = category ? 33 : 23;
        int space = rows * 20 - (height - 32 - top - 4);
        int first = top + 4 - (space < 0 ? space / 2 : 0);
        forgeColumns(mc, screen, category, first);
        check((category ? "category" : "root") + " screen has rows", rows > 0 && undoReset.size() % 2 == 0,
                String.valueOf(undoReset.size()));
        for (int i = 0; i < rows; i++) {
            AbstractWidget undo = undoReset.get(2 * i), reset = undoReset.get(2 * i + 1);
            check("row " + i + " undo and reset at y " + (first + i * 20) + ", 22 apart",
                    undo.getY() == first + i * 20 && reset.getY() == first + i * 20 && reset.getX() - undo.getX() == 22,
                    undo.getX() + "," + undo.getY() + " " + reset.getX() + "," + reset.getY());
        }

        List<AbstractWidget> bottom = widgets.stream().filter(w -> w.getY() == height - 29 && w.getHeight() == 20)
                .sorted(Comparator.comparingInt(AbstractWidget::getX)).toList();
        check("three buttons at the bottom", bottom.size() == 3, String.valueOf(bottom.size()));
        for (int i = 1; i < bottom.size(); i++) {
            int gap = bottom.get(i).getX() - bottom.get(i - 1).getX() - bottom.get(i - 1).getWidth();
            check("bottom buttons " + (i - 1) + " and " + i + " are 5 apart", gap == 5, String.valueOf(gap));
        }

        EditBox search = null;
        for (AbstractWidget w : widgets) {
            if (w instanceof EditBox box && box.getY() == 5) search = box;
        }
        int searchX = width / 2 + mc.font.width(screen.getTitle()) / 2 + 10;
        check("search box right of the title, y 5, 12 high, up to 10 from the right", search != null
                && search.getHeight() == 12 && search.getX() == searchX && search.getX() + search.getWidth() == width - 10,
                search == null ? "none" : search.getX() + "," + search.getY() + " " + search.getWidth() + "x" + search.getHeight());

        if (!category) {
            List<AbstractWidget> buttons = widgets.stream().filter(w -> w.getWidth() == 300).toList();
            check("two category buttons", buttons.size() == 2, String.valueOf(buttons.size()));
            for (int i = 0; i < buttons.size(); i++) {
                rect("category button " + i, buttons.get(i), width / 2 - 150, first + i * 20, 300, 18);
            }
        }
    }

    /**
     * Where Forge 1.7.10 puts the config screen's columns and bottom row (GuiConfig.initGui and GuiConfigEntries): the
     * label, the control, undo and reset, and the four things at the bottom, centred and 5 apart.
     */
    private void forgeColumns(Minecraft mc, Screen screen, boolean category, int first) throws ReflectiveOperationException {
        int width = screen.width, height = screen.height;
        List<?> rows = (List<?>) field(screen, "rows");
        int scrollBarX = width / 2 + 200;
        if (category) {
            int label = 0;
            for (Object row : rows) label = Math.max(label, mc.font.width((String) field(row, "label")));
            int viewWidth = label + 8 + width / 2;
            int labelX = width / 2 - viewWidth / 2;
            int controlX = labelX + label + 8;
            int right = width / 2 - 45 + viewWidth / 2 + 40;
            int controlWidth = right - controlX - 45;
            scrollBarX = right + 5;
            check("labels at x " + labelX, (int) field(screen, "labelX") == labelX, field(screen, "labelX").toString());
            for (int i = 0; i < rows.size(); i++) {
                Object row = rows.get(i);
                AbstractWidget control = (AbstractWidget) field(row, "control");
                boolean text = control instanceof EditBox;
                int y = first + i * 20;
                String got = control.getX() + " " + control.getY() + " " + control.getWidth() + " " + control.getHeight();
                String want = text ? (controlX + 2) + " " + (y + 1) + " " + (controlWidth - 4) + " 16"
                        : controlX + " " + y + " " + controlWidth + " 18";
                check("control of '" + field(row, "label") + "' x, y, width, height " + want, want.equals(got), got);
            }
        }
        for (Object row : rows) {
            int undo = ((AbstractWidget) field(row, "undo")).getX(), reset = ((AbstractWidget) field(row, "reset")).getX();
            check("undo and reset at x " + (scrollBarX - 44) + " and " + (scrollBarX - 22),
                    undo == scrollBarX - 44 && reset == scrollBarX - 22, undo + " " + reset);
        }

        int done = Math.max(mc.font.width(I18n.get("gui.done")) + 20, 100);
        int undo = mc.font.width(" " + I18n.get("ingameinfoxml.configgui.tooltip.undoChanges")) + mc.font.width("\u21B6") * 2 + 20;
        int reset = mc.font.width(" " + I18n.get("ingameinfoxml.configgui.tooltip.resetToDefault")) + mc.font.width("\u2604") * 2 + 20;
        int check = mc.font.width(I18n.get("ingameinfoxml.configgui.applyGlobally")) + 13;
        int left = width / 2 - (done + 5 + undo + 5 + reset + 5 + check) / 2;
        List<AbstractWidget> bottom = new ArrayList<>();
        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget w && w.getY() == height - 29 && w.getHeight() == 20) bottom.add(w);
        }
        bottom.sort(Comparator.comparingInt(AbstractWidget::getX));
        if (bottom.size() == 3) {
            rect("Done", bottom.get(0), left, height - 29, done, 20);
            rect("Undo Changes", bottom.get(1), left + done + 5, height - 29, undo, 20);
            rect("Reset to Default", bottom.get(2), left + done + 5 + undo + 5, height - 29, reset, 20);
        }
        rect("Apply globally box", (AbstractWidget) field(screen, "checkbox"), left + done + 5 + undo + 5 + reset + 5,
                height - 24, 11, 11);
    }

    /** On the config screen the left button ticks the checkbox and the right one empties the search box. */
    private void mouse(Minecraft mc) throws ReflectiveOperationException {
        Screen screen = SmokeVersion.screen(mc);
        AbstractWidget checkbox = (AbstractWidget) field(screen, "checkbox");
        EditBox search = (EditBox) field(screen, "searchBox");
        boolean before = (boolean) field(screen, "applyGlobally");
        SmokeVersion.click(screen, checkbox.getX() + 5, checkbox.getY() + 5, false);
        check("a left click ticks Apply globally", (boolean) field(screen, "applyGlobally") != before, "no change");
        SmokeVersion.click(screen, checkbox.getX() + 5, checkbox.getY() + 5, false);
        search.setValue("name");
        SmokeVersion.click(screen, search.getX() + 5, search.getY() + 5, false);
        check("a left click keeps the search", search.getValue().equals("name"), "'" + search.getValue() + "'");
        SmokeVersion.click(screen, search.getX() + 5, search.getY() + 5, true);
        check("a right click empties the search", search.getValue().isEmpty(), "'" + search.getValue() + "'");
    }

    /** The config screen's file name field cannot be edited while a world is loaded. */
    private void locked(Minecraft mc) {
        for (GuiEventListener child : SmokeVersion.screen(mc).children()) {
            if (child instanceof EditBox box && box.getValue().endsWith(".xml")) {
                box.setFocused(true);
                boolean editable = box.canConsumeInput();
                box.setFocused(false);
                check("the filename field is locked in a world", !editable, "editable");
                return;
            }
        }
        check("a filename field", false, "none");
    }

    private void rect(String name, AbstractWidget w, int x, int y, int width, int height) {
        String want = x + "," + y + " " + width + "x" + height;
        String got = w.getX() + "," + w.getY() + " " + w.getWidth() + "x" + w.getHeight();
        check(name + " at " + want, want.equals(got), got);
    }

    private static Object field(Object target, String name) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    private void check(String what, boolean ok, String got) {
        if (ok) {
            passes++;
            report("PASS " + what);
        } else {
            fails++;
            report("FAIL " + what + " (got " + got + ")");
        }
    }

    private void report(String text) {
        LOG.info(text);
        try {
            Files.writeString(out, text + System.lineSeparator(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOG.error("Could not write {}", out, e);
        }
    }
}

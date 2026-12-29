package gtnhqol.ingameinfo;

import com.mojang.logging.LogUtils;
import gtnhqol.ingameinfo.hud.Hud;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The shared part of the mod. The loader modules (fabric/, neoforge/, and forge/ for 1.20.1) register the key, the
 * commands, the HUD layer and the packets, and call the hooks below.
 */
public final class InGameInfoXML {

    public static final String MODID = "ingameinfoxml";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final String KEY_TOGGLE = MODID + ".key.toggle";
    //#if <=1.21.1
    /** The controls screen section: a translation key before 26.1, a KeyMapping.Category made by the loader after. */
    public static final String CATEGORY = MODID + ".key.category";
    //#endif

    /** Set by the loader module before key registration. */
    public static KeyMapping toggle;

    private static boolean reloading;
    private static boolean inWorld;
    @Nullable
    private static Supplier<Screen> laterScreen;
    private static int laterTicks;

    private InGameInfoXML() {
    }

    /** Reads the options and sets up the template folder; the client only. */
    public static void init(Path configDir) {
        Config.init(existing(configDir, MODID + ".cfg"));
        Hud.init(existing(configDir, MODID));
        moveTemplate(configDir);
    }

    /**
     * As GTNH does at start: a template lying in config/ itself under the configured name is moved into the folder,
     * over the one there.
     */
    private static void moveTemplate(Path configDir) {
        String name = Config.FILENAME.get();
        if (!name.matches("[^/\\\\]+\\.(xml|json|txt)")) return;
        try {
            Path source = configDir.resolve(name);
            if (Files.isRegularFile(source)) {
                Files.move(source, Hud.directory().resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | InvalidPathException e) {
            LOGGER.error("Could not move {} into the template folder", name, e);
        }
    }

    /**
     * 1.7.10 named these InGameInfoXML. Where the file system minds case, a copied one keeps that name, and it is used
     * while there is none under the new one.
     */
    private static Path existing(Path configDir, String name) {
        Path wanted = configDir.resolve(name);
        if (Files.exists(wanted)) return wanted;
        try (Stream<Path> files = Files.list(configDir)) {
            return files.filter(p -> p.getFileName().toString().equalsIgnoreCase(name)).findFirst().orElse(wanted);
        } catch (IOException e) {
            return wanted;
        }
    }

    /** Called at the end of every client tick. */
    public static void onClientTick(Minecraft mc) {
        boolean loading = Compat.overlayOpen(mc);
        // The template is read on the first tick, and again after every resource reload, which a language change is.
        if (!loading && (reloading || !Hud.started())) {
            Compat.forget();
            Hud.restart();
        }
        reloading = loading;
        if (loading) return;

        if (mc.level != null) {
            inWorld = true;
        } else if (inWorld) {
            inWorld = false;
            Hud.leftWorld();
            Compat.forget();
        }

        while (toggle != null && toggle.consumeClick()) {
            if (Compat.screen(mc) == null) toggleHud();
        }
        if (laterScreen != null && --laterTicks < 0) {
            Compat.setScreen(mc, laterScreen.get());
            laterScreen = null;
        }
        if (Hud.shows(mc)) Hud.tick(mc);
    }

    /** Opens a screen after that many more ticks, once the chat that asked for it has closed. */
    public static void openLater(Supplier<Screen> screen, int ticks) {
        laterScreen = screen;
        laterTicks = ticks;
    }

    /**
     * The key shows and hides the HUD. With a second template (InGameInfo2.xml next to InGameInfo.xml) it goes hidden,
     * first, second and hidden again (InGame Info XML, handler/KeyInputHandler.java).
     */
    private static void toggleHud() {
        String primary = Config.keyName();
        String secondary = secondName(primary);
        if (!Hud.hasFileWithLocale(secondary)) {
            showHud(!Config.SHOW_HUD.getBoolean());
            return;
        }
        if (!Config.SHOW_HUD.getBoolean()) {
            showHud(true);
            Hud.setFileWithLocale(primary);
            Hud.reload();
            return;
        }
        String current = Hud.baseName();
        if (current != null && secondary.equalsIgnoreCase(current)) {
            showHud(false);
            return;
        }
        Hud.setFileWithLocale(secondary);
        Hud.reload();
    }

    static String secondName(String primary) {
        if (primary.isEmpty()) return "InGameInfo2.xml";
        int dot = primary.lastIndexOf('.');
        return dot < 0 ? primary + "2" : primary.substring(0, dot) + "2" + primary.substring(dot);
    }

    public static void showHud(boolean show) {
        Config.SHOW_HUD.set(String.valueOf(show));
        Config.save();
    }
}

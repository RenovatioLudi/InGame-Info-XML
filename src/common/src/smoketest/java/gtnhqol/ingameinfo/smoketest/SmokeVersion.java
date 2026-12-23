package gtnhqol.ingameinfo.smoketest;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
//#if <=1.21.1
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
//#else
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
//#endif
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** The calls of the test driver that differ between Minecraft versions. */
final class SmokeVersion {

    private SmokeVersion() {
    }

    static Screen screen(Minecraft mc) {
        //#if <=26.1.2
        return mc.screen;
        //#else
        return mc.gui.screen();
        //#endif
    }

    static void setScreen(Minecraft mc, Screen screen) {
        //#if <=26.1.2
        mc.setScreen(screen);
        //#else
        mc.gui.setScreen(screen);
        //#endif
    }

    static boolean menuUp(Minecraft mc) {
        //#if <=1.21.1
        return mc.getOverlay() == null && mc.level == null && mc.screen != null;
        //#else
        return mc.isGameLoadFinished() && mc.level == null && screen(mc) != null;
        //#endif
    }

    static void resizeGui(Minecraft mc) {
        //#if <=1.21.1
        mc.resizeDisplay();
        //#else
        mc.resizeGui();
        //#endif
    }

    /** A new flat-seed world in spectator mode, so no hand or hotbar is drawn. */
    static void openWorld(Minecraft mc, String name) {
        if (mc.getLevelSource().levelExists(name)) {
            //#if 1.20.1
            mc.createWorldOpenFlows().loadLevel(new TitleScreen(), name);
            //#else
            mc.createWorldOpenFlows().openWorld(name, () -> setScreen(mc, new TitleScreen()));
            //#endif
            return;
        }
        //#if <=1.21.1
        LevelSettings settings = new LevelSettings(name, GameType.SPECTATOR, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        //#else
        LevelSettings settings = new LevelSettings(name, GameType.SPECTATOR,
                new LevelSettings.DifficultySettings(net.minecraft.world.Difficulty.PEACEFUL, false, false),
                true, WorldDataConfiguration.DEFAULT);
        //#endif
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(12345L, false, false),
                //#if 1.20.1
                WorldPresets::createNormalWorldDimensions);
                //#else
                WorldPresets::createNormalWorldDimensions, new TitleScreen());
                //#endif
    }

    static void screenshot(Minecraft mc, Consumer<NativeImage> then) {
        //#if <=1.21.1
        then.accept(Screenshot.takeScreenshot(mc.getMainRenderTarget()));
        //#elif 26.1.2
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), then);
        //#else
        Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(), then);
        //#endif
    }

    static int argb(NativeImage image, int x, int y) {
        //#if <=1.21.1
        int p = image.getPixelRGBA(x, y);
        return (p & 0xFF00FF00) | ((p >> 16) & 255) | ((p & 255) << 16);
        //#else
        return image.getPixel(x, y);
        //#endif
    }

    /** Removes toasts and chat lines, which are drawn over the HUD. */
    static void clearOverlays(Minecraft mc) {
        //#if <=1.21.1
        mc.getToasts().clear();
        mc.gui.getChat().clearMessages(false);
        //#elif 26.1.2
        mc.getToastManager().clear();
        mc.gui.getChat().clearMessages(false);
        //#else
        mc.gui.toastManager().clear();
        mc.gui.hud.getChat().clearMessages(false);
        //#endif
    }

    /** A click with the left or right button; the numbers differ, SDL's from 26.3 on. */
    static void click(Screen screen, double x, double y, boolean right) {
        int button = right ? InputConstants.MOUSE_BUTTON_RIGHT : InputConstants.MOUSE_BUTTON_LEFT;
        //#if <=1.21.1
        screen.mouseClicked(x, y, button);
        screen.mouseReleased(x, y, button);
        //#else
        MouseButtonEvent event = new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0));
        screen.mouseClicked(event, false);
        screen.mouseReleased(event);
        //#endif
    }
}

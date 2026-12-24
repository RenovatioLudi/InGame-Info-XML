package gtnhqol.ingameinfo.hud;

import gtnhqol.ingameinfo.Compat;
import gtnhqol.ingameinfo.InGameInfoXML;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

/**
 * Xaero's Minimap, asked and moved through its own classes. Reflection keeps it out of the build; without that mod, or
 * with one whose insides have changed, there is simply no map.
 */
final class XaeroMinimap {

    /** The map's rectangle in GUI pixels, margin and all; {@code mapTop} is where the map itself starts. */
    record Bounds(double left, double top, double right, double bottom, double mapTop) {
    }

    @Nullable
    private static final Object MODULE = module();
    /** The map at its usual size, so the text stays put while the enlarge key is held. */
    @Nullable
    private static Bounds usual;

    private XaeroMinimap() {
    }

    @Nullable
    private static Object module() {
        try {
            return Class.forName("xaero.hud.minimap.BuiltInHudModules").getField("MINIMAP").get(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    static boolean installed() {
        return MODULE != null;
    }

    /**
     * Whether the map is where Xaero first puts it, the top-left corner; null while that cannot be told yet (no world,
     * or a position from an old Xaero version not converted).
     */
    @Nullable
    static Boolean whereXaeroPutIt() {
        if (MODULE == null) return null;
        try {
            if (MODULE.getClass().getMethod("getCurrentSession").invoke(MODULE) == null) return null;
            Object at = MODULE.getClass().getMethod("getConfirmedTransform").invoke(MODULE);
            if (flag(at, "fromOldSystem")) return null;
            return at.getClass().getField("x").getInt(at) == 0 && at.getClass().getField("y").getInt(at) == 0
                    && !flag(at, "centered") && !flag(at, "fromRight") && !flag(at, "fromBottom");
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    private static boolean flag(Object transform, String name) throws ReflectiveOperationException {
        return transform.getClass().getField(name).getBoolean(transform);
    }

    /** Applies Xaero's own "Top-Right Corner" preset and saves it, as its position editor does. */
    static void moveToTopRight() {
        try {
            Object preset = Class.forName("xaero.hud.xminimap.preset.BuiltInHudPresets").getField("TOP_RIGHT").get(null);
            preset.getClass().getMethod("applyAndConfirm").invoke(preset);
            Object mod = Class.forName("xaero.common.HudMod").getField("INSTANCE").get(null);
            Object settings = mod.getClass().getMethod("getSettings").invoke(mod);
            settings.getClass().getMethod("saveSettings").invoke(settings);
        } catch (ReflectiveOperationException | LinkageError e) {
            InGameInfoXML.LOGGER.warn("Could not move Xaero's Minimap", e);
        }
    }

    /**
     * Where the map is, or null when there is none. A map that Xaero's no-minimap effects or a server's rule keep from
     * drawing still counts, so the text does not move when that happens.
     */
    @Nullable
    static Bounds bounds(Minecraft mc) {
        if (MODULE == null) return null;
        try {
            Object session = MODULE.getClass().getMethod("getCurrentSession").invoke(MODULE);
            if (session == null || !(boolean) session.getClass().getMethod("isActive").invoke(session)) return null;
            if (Compat.debugOpen(mc)
                    && (boolean) session.getClass().getMethod("getHideMinimapUnderF3").invoke(session)) return null;
            Object processor = session.getClass().getMethod("getProcessor").invoke(session);
            if ((boolean) processor.getClass().getMethod("isEnlargedMap").invoke(processor)) return usual;
            double scale = mc.getWindow().getGuiScale();
            int x = (int) session.getClass().getMethod("getEffectiveX", int.class, double.class)
                    .invoke(session, mc.getWindow().getGuiScaledWidth(), scale);
            int y = (int) session.getClass().getMethod("getEffectiveY", int.class, double.class)
                    .invoke(session, mc.getWindow().getGuiScaledHeight(), scale);
            int width = (int) session.getClass().getMethod("getWidth", double.class).invoke(session, scale);
            int height = (int) session.getClass().getMethod("getHeight", double.class).invoke(session, scale);
            // Xaero's configured width is the map and a 9 unit margin on each side.
            int units = (int) session.getClass().getMethod("getConfiguredWidth").invoke(session);
            usual = new Bounds(x, y, x + width, y + height, y + 9.0 * width / units);
            return usual;
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }
}

package gtnhqol.ingameinfo.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import gtnhqol.ingameinfo.InGameInfoXML;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.IntFunction;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.minecraft.client.Minecraft;
//#if <=1.21.1
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
//#elif <=26.3
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
//#else
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.TextureResources;
//#endif
import org.jetbrains.annotations.Nullable;

/**
 * Puts HUD text on screen pixel for pixel: {@link TextRaster} works out the smoothed line, which is kept as a texture
 * until it has not been used for a while (obfuscated text is worked out again every frame). Text the rasterizer cannot
 * match (a pack with other glyph widths or another kind of font, right to left scripts) is left to the game's own text
 * drawing.
 */
final class HudText {

    private record Key(String text, boolean unicode, double scale, double phaseX, double phaseY) {
    }

    /** One drawn line: a texture and where it goes. */
    private static final class Drawn {
        final int left;
        final int top;
        final int width;
        final int height;
        //#if <=1.21.1
        final DynamicTexture texture;
        final ResourceLocation id;
        //#elif <=26.3
        final DynamicTexture texture;
        //#else
        final TextureResources texture;
        final NativeImage pixels;
        //#endif

        Drawn(TextRaster.Image image) {
            left = image.left();
            top = image.top();
            width = image.width();
            height = image.height();
            NativeImage pixels = new NativeImage(width, height, false);
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    int argb = image.argb()[y * width + x];
                    //#if <=1.21.1
                    pixels.setPixelRGBA(x, y, argb & 0xFF00FF00 | (argb & 0xFF) << 16 | argb >>> 16 & 0xFF);
                    //#else
                    pixels.setPixel(x, y, argb);
                    //#endif
                }
            }
            //#if <=1.20.1
            texture = new DynamicTexture(pixels);
            id = new ResourceLocation(InGameInfoXML.MODID, "text/" + next++);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            //#elif <=1.21.1
            texture = new DynamicTexture(pixels);
            id = ResourceLocation.fromNamespaceAndPath(InGameInfoXML.MODID, "text/" + next++);
            Minecraft.getInstance().getTextureManager().register(id, texture);
            //#elif <=26.3
            String name = InGameInfoXML.MODID + " text " + next++;
            texture = new DynamicTexture(() -> name, pixels);
            //#else
            String name = InGameInfoXML.MODID + " text " + next++;
            this.pixels = pixels;
            texture = TextureResources.from2dImage(() -> name, pixels);
            //#endif
        }

        void close() {
            //#if <=1.21.1
            Minecraft.getInstance().getTextureManager().release(id);
            texture.close();
            //#elif <=26.3
            texture.close();
            //#else
            texture.close();
            pixels.close();
            //#endif
        }
    }

    private static final int CACHE_SIZE = 256;
    private static int next;
    private static final List<Drawn> RETIRED = new ArrayList<>();
    private static final Map<Key, Drawn> CACHE = new LinkedHashMap<>(64, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Drawn> eldest) {
            if (size() <= CACHE_SIZE) return false;
            // It may already be queued for this frame, so it is closed before the next one.
            RETIRED.add(eldest.getValue());
            return true;
        }
    };

    private static final Random SCRAMBLE = new Random();
    @Nullable
    private static TextRaster.Sheet sheet;
    private static boolean loaded;
    /** Whether the unifont was read with the Japanese glyph variants. */
    private static boolean japanese;

    private HudText() {
    }

    /** Drops the font and every line drawn with it; called on a resource reload. */
    static void forget() {
        RETIRED.addAll(CACHE.values());
        CACHE.clear();
        loaded = false;
        sheet = null;
    }

    static void startFrame() {
        RETIRED.forEach(Drawn::close);
        RETIRED.clear();
    }

    /** A line's width as 1.7.10 measures it, which is what places it on the HUD. */
    static int width(String text) {
        Minecraft mc = Minecraft.getInstance();
        TextRaster.Widths widths = widths(mc, text);
        return widths != null ? widths.layout() : mc.font.width(text);
    }

    /** The widths of a line the rasterizer draws the way the game would lay it out, else null. */
    @Nullable
    private static TextRaster.Widths widths(Minecraft mc, String text) {
        TextRaster.Sheet glyphs = sheet(mc);
        if (glyphs == null) return null;
        TextRaster.Widths widths = TextRaster.measure(glyphs, text, mc.options.forceUnicodeFont().get());
        return widths != null && widths.game() == mc.font.width(text) ? widths : null;
    }

    /** The widest line we make a picture of, in screen pixels: graphics cards take textures this wide or wider. */
    private static final int MAX_WIDTH = 8192;

    /** Draws the line with its shadow at {@code x, y} in HUD units, the HUD being {@code scale} of the screen's size. */
    //#if <=1.21.1
    static void draw(GuiGraphics graphics, String text, int x, int y, float scale) {
        var matrix = graphics.pose().last().pose();
        double sx = matrix.m00();
        double sy = matrix.m11();
        double tx = matrix.m30();
        double ty = matrix.m31();
    //#else
    static void draw(GuiGraphicsExtractor graphics, String text, int x, int y, float scale) {
        var matrix = graphics.pose();
        double sx = matrix.m00();
        double sy = matrix.m11();
        double tx = matrix.m20();
        double ty = matrix.m21();
    //#endif
        boolean turned = matrix.m01() != 0 || matrix.m10() != 0;
        Minecraft mc = Minecraft.getInstance();
        double guiScale = mc.getWindow().getGuiScale();
        double pixels = sx * scale * guiScale;
        TextRaster.Widths widths = turned || sx <= 0 || Math.abs(sx - sy) > 1.0E-4 ? null : widths(mc, text);
        // A picture wider than the graphics card's textures would crash the game; its font draws a line of any length.
        if (widths == null || (widths.layout() + 8) * pixels > MAX_WIDTH) {
            Draw.vanillaText(graphics, text, x, y, scale);
            return;
        }
        double originX = (tx + sx * scale * x) * guiScale;
        double originY = (ty + sy * scale * y) * guiScale;
        double pixelX = Math.floor(originX + 1.0E-3);
        double pixelY = Math.floor(originY + 1.0E-3);
        Key key = new Key(text, mc.options.forceUnicodeFont().get(), pixels, round(originX - pixelX),
                round(originY - pixelY));
        boolean scrambled = text.contains("§k");
        Drawn entry = scrambled ? null : CACHE.get(key);
        if (entry == null) {
            TextRaster.Image image =
                    TextRaster.draw(sheet, text, key.unicode(), pixels, key.phaseX(), key.phaseY(), SCRAMBLE);
            if (image == null) return;
            entry = new Drawn(image);
            // an obfuscated line changes its letters every frame, so its picture is closed before the next one
            if (scrambled) {
                RETIRED.add(entry);
            } else {
                CACHE.put(key, entry);
            }
        }

        // One unit of the pose becomes one screen pixel.
        float moveX = (float) (((pixelX + entry.left) / guiScale - tx) / sx);
        float moveY = (float) (((pixelY + entry.top) / guiScale - ty) / sy);
        float shrink = (float) (1 / (guiScale * sx));
        Draw.push(graphics);
        Draw.translate(graphics, moveX, moveY);
        Draw.scale(graphics, shrink);
        //#if <=1.21.1
        Draw.texture(graphics, entry.id, 0, 0, entry.width, entry.height, 0, 0, 1, 1);
        //#elif <=26.3
        graphics.blit(entry.texture.getTextureView(), entry.texture.getSampler(), 0, 0, entry.width, entry.height,
                0, 1, 0, 1);
        //#else
        graphics.blit(entry.texture.textureView(), entry.texture.sampler(), 0, 0, entry.width, entry.height, 0, 1, 0, 1);
        //#endif
        Draw.pop(graphics);
    }

    private static double round(double value) {
        return Math.max(0, Math.round(value * 1024) / 1024.0);
    }

    private static boolean japaneseVariants(Minecraft mc) {
        //#if >=1.21.1
        return mc.options.japaneseGlyphVariants().get();
        //#else
        return false;
        //#endif
    }

    /** The default font's bitmaps and their cell layout, from the font definition, with the unifont behind them. */
    @Nullable
    private static TextRaster.Sheet sheet(Minecraft mc) {
        if (loaded && japanese == japaneseVariants(mc)) return sheet;
        if (loaded) forget();
        loaded = true;
        japanese = japaneseVariants(mc);
        try (Reader in = new InputStreamReader(mc.getResourceManager()
                .getResourceOrThrow(Draw.location("minecraft:font/include/default.json")).open(), StandardCharsets.UTF_8)) {
            TextRaster.Sheet bitmaps = new TextRaster.Sheet();
            boolean ascii = false;
            for (JsonElement element : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("providers")) {
                JsonObject provider = element.getAsJsonObject();
                if (!"bitmap".equals(provider.get("type").getAsString())) continue;
                List<String> rows = new ArrayList<>();
                for (JsonElement row : provider.getAsJsonArray("chars")) rows.add(row.getAsString());
                String file = provider.get("file").getAsString();
                ascii |= file.endsWith("font/ascii.png");
                add(mc, bitmaps, file.replace(":", ":textures/"),
                        provider.has("height") ? provider.get("height").getAsInt() : 8,
                        provider.get("ascent").getAsInt(), rows);
            }
            if (ascii) {
                bitmaps.unifont(new Unifont(mc));
                sheet = bitmaps;
            }
        } catch (Exception e) {
            InGameInfoXML.LOGGER.warn("Could not read the font, drawing HUD text the game's way", e);
            sheet = null;
        }
        return sheet;
    }

    private static void add(Minecraft mc, TextRaster.Sheet bitmaps, String file, int fontHeight, int ascent,
                            List<String> rows) throws IOException {
        try (InputStream in = mc.getResourceManager().getResourceOrThrow(Draw.location(file)).open();
                NativeImage image = NativeImage.read(in)) {
            int width = image.getWidth();
            int height = image.getHeight();
            float[] alpha = new float[width * height];
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    //#if <=1.21.1
                    alpha[y * width + x] = (image.getPixelRGBA(x, y) >>> 24) / 255.0F;
                    //#else
                    alpha[y * width + x] = (image.getPixel(x, y) >>> 24) / 255.0F;
                    //#endif
                }
            }
            bitmaps.add(alpha, width, height, fontHeight, ascent, rows);
        }
    }

    /** The game's unifont, read from its font definition when a character first needs it. */
    private static final class Unifont implements IntFunction<TextRaster.Hex> {

        /** A character's rows as written in the file, and the columns the font definition gives it, if any. */
        private record Line(String dots, int[] columns) {
        }

        private final Minecraft mc;
        private final Map<Integer, TextRaster.Hex> glyphs = new HashMap<>();
        @Nullable
        private Map<Integer, Line> lines;

        private Unifont(Minecraft mc) {
            this.mc = mc;
        }

        @Override
        @Nullable
        public TextRaster.Hex apply(int code) {
            if (lines == null) lines = read();
            TextRaster.Hex glyph = glyphs.get(code);
            if (glyph != null) return glyph;
            Line line = lines.get(code);
            if (line == null) return null;
            int digits = line.dots().length() / 16;
            int bits = digits * 4;
            int[] rows = new int[16];
            int ink = 0;
            for (int row = 0; row < 16; row++) {
                rows[row] = Integer.parseUnsignedInt(line.dots(), row * digits, (row + 1) * digits, 16);
                ink |= rows[row];
            }
            int left = 0;
            int right = bits - 1;
            if (line.columns() != null) {
                left = line.columns()[0];
                right = line.columns()[1];
            } else if (ink != 0) {
                left = Integer.numberOfLeadingZeros(ink) - (32 - bits);
                right = bits - 1 - Integer.numberOfTrailingZeros(ink);
            }
            glyph = new TextRaster.Hex(rows, bits, left, right);
            glyphs.put(code, glyph);
            return glyph;
        }

        private Map<Integer, Line> read() {
            Map<Integer, Line> found = new HashMap<>();
            try (Reader in = new InputStreamReader(open("minecraft:font/include/unifont.json"), StandardCharsets.UTF_8)) {
                for (JsonElement element : JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("providers")) {
                    JsonObject provider = element.getAsJsonObject();
                    if (!"unihex".equals(provider.get("type").getAsString())) continue;
                    if (provider.has("filter")) {
                        JsonElement jp = provider.getAsJsonObject("filter").get("jp");
                        if (jp != null && jp.getAsBoolean() != japanese) continue;
                    }
                    read(provider, found);
                }
            } catch (Exception e) {
                InGameInfoXML.LOGGER.warn("Could not read the unifont, drawing its characters the game's way", e);
            }
            return found;
        }

        /** Adds one provider's characters; as in the game, the first provider with a character keeps it. */
        private void read(JsonObject provider, Map<Integer, Line> found) throws IOException {
            List<int[]> overrides = new ArrayList<>();
            if (provider.has("size_overrides")) {
                for (JsonElement element : provider.getAsJsonArray("size_overrides")) {
                    JsonObject range = element.getAsJsonObject();
                    overrides.add(new int[] {range.get("from").getAsString().codePointAt(0),
                            range.get("to").getAsString().codePointAt(0), range.get("left").getAsInt(),
                            range.get("right").getAsInt()});
                }
            }
            try (ZipInputStream zip = new ZipInputStream(open(provider.get("hex_file").getAsString()))) {
                for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                    if (!entry.getName().endsWith(".hex")) continue;
                    // not closed: that would close the zip
                    BufferedReader text = new BufferedReader(new InputStreamReader(zip, StandardCharsets.US_ASCII));
                    for (String line = text.readLine(); line != null; line = text.readLine()) {
                        int colon = line.indexOf(':');
                        if (colon < 0) continue;
                        int code = Integer.parseInt(line, 0, colon, 16);
                        int[] columns = null;
                        for (int[] range : overrides) {
                            if (code >= range[0] && code <= range[1]) columns = new int[] {range[2], range[3]};
                        }
                        found.putIfAbsent(code, new Line(line.substring(colon + 1), columns));
                    }
                }
            }
        }

        private InputStream open(String file) throws IOException {
            return mc.getResourceManager().getResourceOrThrow(Draw.location(file)).open();
        }
    }
}

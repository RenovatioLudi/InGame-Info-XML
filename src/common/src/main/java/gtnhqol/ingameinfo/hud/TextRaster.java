package gtnhqol.ingameinfo.hud;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.IntFunction;
import org.jetbrains.annotations.Nullable;

/**
 * A line of text with shadow as GTNH draws it, worked out per screen pixel. GTNH draws all text through Angelica
 * 2.2.43: its {@code BatchingFontRenderer} lays out the quads and its {@code fontFilter.fsh} smooths them (16 samples
 * around each pixel, a brightness curve, normal blending), with the pack's {@code fontAAMode=2},
 * {@code fontAAStrength=6}, {@code fontBrightness=0.6} and {@code boldCopies=2}. Characters the font's bitmaps do not
 * hold come from the unifont, as do all of them with Force Unicode Font on. No Minecraft classes, so it can be run on
 * its own.
 */
public final class TextRaster {

    /** Sample offsets of aaMode 2, in units of the sample spacing. */
    private static final int[][] SAMPLES = {
            {1, 1}, {-1, -3}, {-3, 2}, {4, -1}, {-5, -2}, {2, 5}, {5, 3}, {3, -5},
            {-2, 6}, {0, -7}, {-4, -6}, {-6, 4}, {-8, 0}, {7, -4}, {6, 7}, {-7, -8}};
    /** fontAAStrength / 120, in screen pixels. */
    private static final double SPACING = 6 / 120.0;
    /** 0.625 * fontBrightness + 0.1875. */
    private static final double BRIGHTNESS = 0.625 * 0.6 + 0.1875;
    private static final double ALPHA_TEST = 0.1;
    /** How far Angelica grows each glyph quad, in font pixels: the widest sample offset, 8 spacings, plus 0.5. */
    private static final double REACH = 8 * SPACING + 0.5;
    /** The 1.7.10 colour codes 0 to f. */
    private static final int[] COLOURS = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

    /** One bitmap of the font: 16 cells across, {@code fontHeight} font pixels high, its baseline {@code ascent} down. */
    private record Page(float[] alpha, int width, int cellWidth, int cellHeight, int fontHeight, int ascent) {
    }

    /**
     * A unifont character: 16 rows of {@code bits} dots, the leftmost in the highest bit, of which the columns
     * {@code left} to {@code right} are used.
     */
    public record Hex(int[] rows, int bits, int left, int right) {
    }

    /** A character's picture, in font pixels. */
    private interface Shape {
        /** How far the pen moves. 1.7.10 measures strings with the whole part of this. */
        double advance();

        double width();

        double height();

        /** How far below the line's top the picture starts. */
        double top();

        /** The shadow's offset; the bold copies reach as far. */
        double shadow();

        /** The opacity at a point inside the picture. */
        float alpha(double u, double v);
    }

    private record Cell(Page page, int x, int y, int ink) implements Shape {

        @Override
        public double advance() {
            if (page == null) return ink;
            return (int) (0.5F + ink * ((float) page.fontHeight / page.cellHeight)) + 1;
        }

        @Override
        public double width() {
            return advance() - 1.01;
        }

        @Override
        public double height() {
            return page.fontHeight;
        }

        @Override
        public double top() {
            return 7 - page.ascent;
        }

        @Override
        public double shadow() {
            return 1;
        }

        @Override
        public float alpha(double u, double v) {
            double height = page.fontHeight;
            double texels = page.cellHeight / height;
            // The 1e-6 settles samples that fall exactly on a texel edge the way GTNH's screenshots mostly do.
            int tx = Math.min(page.cellWidth - 1, (int) (u * texels + 1e-6));
            int ty = Math.min(page.cellHeight - 1, (int) (v * (height - 0.01) / height * texels + 1e-6));
            return page.alpha[(y + ty) * page.width + x + tx];
        }
    }

    /** A unifont glyph: its 16 rows drawn 8 font pixels high (Angelica's FontProviderUnicode). */
    private record Unicode(Hex hex) implements Shape {

        private int span() {
            return hex.right - hex.left + 1;
        }

        @Override
        public double advance() {
            return span() / 2.0 + 1;
        }

        @Override
        public double width() {
            return (span() - 0.02) / 2;
        }

        @Override
        public double height() {
            return 8;
        }

        @Override
        public double top() {
            return 0;
        }

        @Override
        public double shadow() {
            return 0.5;
        }

        @Override
        public float alpha(double u, double v) {
            int tx = Math.min(hex.right, (int) (hex.left + 0.01 + u / width() * (span() - 0.04) + 1e-6));
            int ty = Math.min(15, (int) (0.01 + v / 8 * 15.98 + 1e-6));
            return tx >= 0 && tx < hex.bits ? hex.rows[ty] >>> (hex.bits - 1 - tx) & 1 : 0;
        }
    }

    /** The space: it moves the pen and draws nothing. */
    private static final Cell SPACE = new Cell(null, 0, 0, 4);

    /** The font's bitmaps and which characters sit in them, and the unifont behind them. */
    public static final class Sheet {

        private final Map<Integer, Cell> glyphs = new HashMap<>();
        private final Map<Page, Map<Double, List<Cell>>> sameWidth = new HashMap<>();
        private IntFunction<Hex> unifont = code -> null;

        /** Where characters without a bitmap come from; {@code null} for one the unifont does not have either. */
        public void unifont(IntFunction<Hex> source) {
            unifont = source;
        }

        /**
         * Adds a bitmap; a character keeps the cell of the first bitmap that had it, as in the game.
         *
         * @param rows the font definition's {@code chars}: one string per row of 16 cells, U+0000 for an unused cell
         */
        public void add(float[] alpha, int width, int height, int fontHeight, int ascent, List<String> rows) {
            int cellWidth = width / 16;
            int cellHeight = height / Math.max(1, rows.size());
            Page page = new Page(alpha, width, cellWidth, cellHeight, fontHeight, ascent);
            for (int row = 0; row < rows.size(); row++) {
                int[] points = rows.get(row).codePoints().toArray();
                for (int column = 0; column < points.length && column < 16; column++) {
                    if (points[column] == 0 || points[column] == ' ') continue;
                    int x = column * cellWidth;
                    int y = row * cellHeight;
                    int ink = cellWidth;
                    while (ink > 0 && emptyColumn(page, x + ink - 1, y)) ink--;
                    Cell cell = new Cell(page, x, y, ink);
                    if (glyphs.putIfAbsent(points[column], cell) == null) {
                        sameWidth.computeIfAbsent(page, key -> new HashMap<>())
                                .computeIfAbsent(cell.advance(), key -> new ArrayList<>()).add(cell);
                    }
                }
            }
        }

        private static boolean emptyColumn(Page page, int x, int top) {
            for (int y = top; y < top + page.cellHeight; y++) {
                if (page.alpha[y * page.width + x] != 0) return false;
            }
            return true;
        }

        /** The picture of a character, or null if neither the bitmaps nor the unifont have it. */
        @Nullable
        private Shape shape(int c, boolean unicodeOnly) {
            if (c == ' ') return SPACE;
            if (!unicodeOnly) {
                Cell cell = glyphs.get(c);
                if (cell != null) return cell;
            }
            // Right to left scripts are reordered by the game, and 1.7.10 knew no characters past the first 65536.
            byte direction = Character.getDirectionality(c);
            if (c > 0xFFFF || direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT
                    || direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC) {
                return null;
            }
            Hex hex = unifont.apply(c);
            return hex == null ? null : new Unicode(hex);
        }

        /** What obfuscated text shows instead: a random character as wide as this one, from the same bitmap or page. */
        private Shape scramble(int c, Shape shape, Random random) {
            if (shape instanceof Cell cell) {
                List<Cell> pool = sameWidth.get(cell.page).get(cell.advance());
                return pool.get(random.nextInt(pool.size()));
            }
            for (int i = 0; i < 64; i++) {
                Hex hex = unifont.apply((c & ~0xFF) + random.nextInt(256));
                if (hex != null) {
                    Unicode other = new Unicode(hex);
                    if (other.advance() == shape.advance()) return other;
                }
            }
            return shape;
        }
    }

    /**
     * A string's width in font pixels: {@code layout} as 1.7.10 measures it, which places the HUD's lines, and
     * {@code game} as this Minecraft does, to tell whether it draws the same characters we would.
     */
    public record Widths(int layout, int game) {
    }

    /**
     * The drawn line.
     *
     * @param left the first column, in screen pixels from the pixel that holds the text's origin
     * @param top  the first row, the same way
     * @param argb straight alpha, row by row
     */
    public record Image(int left, int top, int width, int height, int[] argb) {
    }

    private static final class Canvas {
        private final int left;
        private final int top;
        private final int width;
        private final int height;
        private final float[] red;
        private final float[] green;
        private final float[] blue;
        private final float[] through;

        private Canvas(int left, int top, int width, int height) {
            this.left = left;
            this.top = top;
            this.width = width;
            this.height = height;
            red = new float[width * height];
            green = new float[width * height];
            blue = new float[width * height];
            through = new float[width * height];
            java.util.Arrays.fill(through, 1);
        }

        private void blend(int x, int y, int rgb, double a) {
            int p = (y - top) * width + x - left;
            if (x < left || y < top || x >= left + width || y >= top + height) return;
            red[p] = (float) ((rgb >> 16 & 0xFF) * a + red[p] * (1 - a));
            green[p] = (float) ((rgb >> 8 & 0xFF) * a + green[p] * (1 - a));
            blue[p] = (float) ((rgb & 0xFF) * a + blue[p] * (1 - a));
            through[p] *= (float) (1 - a);
        }

        private Image image() {
            int[] argb = new int[width * height];
            for (int i = 0; i < argb.length; i++) {
                float a = 1 - through[i];
                if (a <= 0) continue;
                argb[i] = Math.round(a * 255) << 24 | channel(red[i] / a) << 16 | channel(green[i] / a) << 8
                        | channel(blue[i] / a);
            }
            return new Image(left, top, width, height, argb);
        }

        private static int channel(float value) {
            return Math.min(255, Math.max(0, Math.round(value)));
        }
    }

    /** An underline or strikethrough rectangle, in font pixels; like 1.7.10 it starts one pixel early. */
    private record Bar(double from, double to, int y, int rgb, int after) {
    }

    private record Glyph(Shape shape, double pen, int rgb, boolean bold, boolean italic) {
    }

    /** A line taken apart: its glyphs and bars, how far the pen went, and its two widths. */
    private record Line(List<Glyph> glyphs, List<Bar> bars, double end, Widths widths) {
    }

    private TextRaster() {
    }

    /** The string's widths, or null if it has a character we cannot draw. */
    @Nullable
    public static Widths measure(Sheet sheet, String text, boolean unicodeOnly) {
        Line line = layout(sheet, text, unicodeOnly, null);
        return line == null ? null : line.widths;
    }

    @Nullable
    private static Line layout(Sheet sheet, String text, boolean unicodeOnly, @Nullable Random random) {
        List<Glyph> glyphs = new ArrayList<>();
        List<Bar> bars = new ArrayList<>();
        double pen = 0;
        int whole = 0;
        double game = 0;
        int rgb = COLOURS[15];
        boolean bold = false;
        boolean italic = false;
        boolean underline = false;
        boolean strike = false;
        boolean obfuscated = false;
        double underlineFrom = 0;
        double strikeFrom = 0;
        for (int i = 0; i < text.length(); ) {
            int c = text.codePointAt(i);
            i += Character.charCount(c);
            if (c == '§' && i < text.length()) {
                char code = Character.toLowerCase(text.charAt(i++));
                int index = "0123456789abcdefklmnor".indexOf(code);
                if (index == 16) {
                    obfuscated = true;
                } else if (index == 17) {
                    bold = true;
                } else if (index == 18) {
                    if (!strike) strikeFrom = pen - 1;
                    strike = true;
                } else if (index == 19) {
                    if (!underline) underlineFrom = pen - 1;
                    underline = true;
                } else if (index == 20) {
                    italic = true;
                } else {
                    // a colour, reset or an unknown code: all styles end
                    if (strike) bars.add(new Bar(strikeFrom, pen, 3, rgb, glyphs.size()));
                    if (underline) bars.add(new Bar(underlineFrom, pen, 8, rgb, glyphs.size()));
                    bold = italic = underline = strike = obfuscated = false;
                    rgb = index >= 0 && index < 16 ? COLOURS[index] : COLOURS[15];
                }
                continue;
            }
            Shape shape = sheet.shape(c, unicodeOnly);
            if (shape == null) return null;
            if (c != ' ') {
                Shape drawn = obfuscated && random != null ? sheet.scramble(c, shape, random) : shape;
                glyphs.add(new Glyph(drawn, pen, rgb, bold, italic));
            }
            pen += shape.advance() + (bold ? 1 : 0);
            whole += (int) shape.advance() + (bold ? 1 : 0);
            // This game moves a bold unifont character on by half a pixel. Only 26.2 keeps the half pixel of an odd
            // glyph width; the other versions drop it.
            //#if 26.2
            double advance = shape.advance();
            //#else
            double advance = (int) shape.advance();
            //#endif
            game += advance + (bold ? shape instanceof Unicode ? 0.5 : 1 : 0);
        }
        if (strike) bars.add(new Bar(strikeFrom, pen, 3, rgb, glyphs.size()));
        if (underline) bars.add(new Bar(underlineFrom, pen, 8, rgb, glyphs.size()));
        return new Line(glyphs, bars, pen, new Widths(whole, (int) Math.ceil(game)));
    }

    /**
     * Draws the line.
     *
     * @param pixelsPerUnit screen pixels per font pixel (1.5 at GUI scale 3 with a HUD scale of 0.5)
     * @param phaseX        fraction of a screen pixel by which the text starts right of a pixel edge, 0 to 1
     * @param phaseY        the same downwards
     * @param random        picks the letters of obfuscated text
     * @return the picture, or null if {@link #measure} cannot read the text
     */
    @Nullable
    public static Image draw(Sheet sheet, String text, boolean unicodeOnly, double pixelsPerUnit, double phaseX,
                             double phaseY, Random random) {
        double f = pixelsPerUnit;
        Line line = layout(sheet, text, unicodeOnly, random);
        if (line == null) return null;
        List<Glyph> glyphs = line.glyphs;
        List<Bar> bars = line.bars;
        int left = (int) Math.floor(phaseX - 2 * f) - 1;
        // Accented letters reach 3 font pixels above the line.
        int top = (int) Math.floor(phaseY - 4 * f) - 1;
        Canvas canvas = new Canvas(left, top, (int) Math.ceil(phaseX + (line.end + 4) * f) + 1 - left,
                (int) Math.ceil(phaseY + 11 * f) + 1 - top);

        int bar = 0;
        for (int i = 0; i <= glyphs.size(); i++) {
            while (bar < bars.size() && bars.get(bar).after == i) fill(canvas, bars.get(bar++), f, phaseX, phaseY);
            if (i == glyphs.size()) break;
            Glyph glyph = glyphs.get(i);
            int shadow = (glyph.rgb & 0xFCFCFC) >> 2;
            double offset = glyph.shape.shadow();
            quad(canvas, glyph, glyph.pen + offset, offset, shadow, f, phaseX, phaseY);
            if (glyph.bold) quad(canvas, glyph, glyph.pen + 2 * offset, offset, shadow, f, phaseX, phaseY);
            quad(canvas, glyph, glyph.pen, 0, glyph.rgb, f, phaseX, phaseY);
            if (glyph.bold) {
                quad(canvas, glyph, glyph.pen + offset / 2, 0, glyph.rgb, f, phaseX, phaseY);
                quad(canvas, glyph, glyph.pen + offset, 0, glyph.rgb, f, phaseX, phaseY);
            }
        }
        return canvas.image();
    }

    private static void fill(Canvas canvas, Bar bar, double f, double phaseX, double phaseY) {
        int x0 = (int) Math.ceil(phaseX + bar.from * f - 0.5);
        int x1 = (int) Math.ceil(phaseX + bar.to * f - 0.5);
        // A pixel centre exactly on the top edge is outside and one on the bottom edge inside, as GTNH's GPU drew it.
        int y0 = (int) Math.floor(phaseY + bar.y * f - 0.5) + 1;
        int y1 = (int) Math.floor(phaseY + (bar.y + 1) * f - 0.5) + 1;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) canvas.blend(x, y, bar.rgb, 1);
        }
    }

    /**
     * One glyph quad at {@code (qx, qy)} font pixels: the glyph's own size, italic sheared by 1, and grown by
     * {@link #REACH} on every side. Samples count only inside the glyph itself.
     */
    private static void quad(Canvas canvas, Glyph glyph, double qx, double qy, int rgb, double f, double phaseX,
                             double phaseY) {
        Shape shape = glyph.shape;
        double right = shape.width();
        double height = shape.height();
        double top = qy + shape.top();
        double du = (glyph.italic ? 1.25 : 1) * SPACING / f;
        double dv = SPACING / f;
        int x0 = (int) Math.floor(phaseX + (qx - REACH - 2) * f);
        int x1 = (int) Math.ceil(phaseX + (qx + right + REACH + 2) * f);
        int y0 = (int) Math.floor(phaseY + (top - REACH) * f);
        int y1 = (int) Math.ceil(phaseY + (top + height + REACH) * f);
        for (int py = y0; py < y1; py++) {
            double v = (py + 0.5 - phaseY) / f - top;
            if (v < -REACH || v >= height + REACH) continue;
            double shear = glyph.italic ? 1 - v / 4 : 0;
            for (int px = x0; px < x1; px++) {
                double u = (px + 0.5 - phaseX) / f - qx - shear;
                if (u < -REACH || u >= right + REACH) continue;
                double sum = 0;
                for (int[] sample : SAMPLES) {
                    double su = u + sample[0] * du;
                    double sv = v + sample[1] * dv;
                    if (su < 0 || su > right || sv < 0 || sv > height) continue;
                    sum += shape.alpha(su, sv);
                }
                if (sum == 0) continue;
                double r = sum / SAMPLES.length;
                double a = BRIGHTNESS * r / (BRIGHTNESS * r + (1 - BRIGHTNESS) * (1 - r));
                if (a > ALPHA_TEST) canvas.blend(px, py, rgb, a);
            }
        }
    }
}

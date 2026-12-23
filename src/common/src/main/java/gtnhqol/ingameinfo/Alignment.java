package gtnhqol.ingameinfo;

import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/** The nine screen anchors, with their offsets (InGame Info XML, Alignment.java). */
public enum Alignment {
    TOPLEFT(2, 2),
    TOPCENTER(0, 2),
    TOPRIGHT(-2, 2),
    MIDDLELEFT(2, 0),
    MIDDLECENTER(0, 0),
    MIDDLERIGHT(-2, 0),
    BOTTOMLEFT(2, -2),
    BOTTOMCENTER(0, -45),
    BOTTOMRIGHT(-2, -2);

    public final String defaultXY;
    private int x;
    private int y;

    Alignment(int x, int y) {
        this.x = x;
        this.y = y;
        this.defaultXY = x + " " + y;
    }

    /** "top", "mid" or "bot" followed by "left", "center" or "right", any case; null for anything else. */
    @Nullable
    public static Alignment parse(String name) {
        String s = name.toLowerCase(Locale.ENGLISH);
        int row = s.startsWith("top") ? 0 : s.startsWith("mid") ? 1 : s.startsWith("bot") ? 2 : -1;
        int column = s.endsWith("left") ? 0 : s.endsWith("center") ? 1 : s.endsWith("right") ? 2 : -1;
        return row < 0 || column < 0 ? null : values()[row * 3 + column];
    }

    /** Takes "X Y"; anything else keeps the old offsets. */
    public void setXY(String xy) {
        String[] parts = xy.split(" ");
        try {
            if (parts.length == 2) {
                int nx = Integer.parseInt(parts[0]);
                y = Integer.parseInt(parts[1]);
                x = nx;
            }
        } catch (NumberFormatException e) {
            InGameInfoXML.LOGGER.error("Invalid offset \"{}\" for {}", xy, this);
        }
    }

    public boolean isBottom() {
        return ordinal() >= BOTTOMLEFT.ordinal();
    }

    public int getX(int screenWidth, int textWidth) {
        return switch (ordinal() % 3) {
            case 0 -> x;
            case 1 -> x + (screenWidth - textWidth) / 2;
            default -> x + screenWidth - textWidth;
        };
    }

    public int getY(int screenHeight, int height) {
        return switch (ordinal() / 3) {
            case 0 -> y + height;
            case 1 -> y + height + screenHeight / 2;
            default -> y + screenHeight - height;
        };
    }
}

package gtnhqol.ingameinfo.tag;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.util.Mth;

/** Position, speed and direction (InGame Info XML, tag/TagPlayerPosition.java). */
final class PositionTags {

    private static final String[] ROUGH = {"South", "West", "North", "East"};
    private static final String[] FINE = {
            "South", "South West", "West", "North West", "North", "North East", "East", "South East"};
    private static final String[] ABR_ROUGH = {"S", "W", "N", "E"};
    private static final String[] ABR_FINE = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
    private static final int TICKS = 20;

    private PositionTags() {
    }

    static void register() {
        add("chunkx", () -> String.valueOf(Tag.x >> 4));
        add("chunkz", () -> String.valueOf(Tag.z >> 4));
        add("chunkoffsetx", () -> String.valueOf(Tag.x & 15));
        add("chunkoffsetz", () -> String.valueOf(Tag.z & 15));
        add("x", () -> format("%.2f", Tag.player.getX()), "xr");
        add("y", () -> format("%.2f", Tag.player.getY() + Tag.EYE), "yr");
        add("yfeet", () -> format("%.2f", Tag.player.getY()), "yfeetr");
        add("z", () -> format("%.2f", Tag.player.getZ()), "zr");
        add("xi", () -> String.valueOf(Tag.x));
        add("yi", () -> String.valueOf(Tag.y));
        add("yfeeti", () -> String.valueOf(Mth.floor(Tag.player.getY())));
        add("zi", () -> String.valueOf(Tag.z));
        add("speed", () -> speed(Math.sqrt(
                Tag.motionX * Tag.motionX + Tag.motionY * Tag.motionY + Tag.motionZ * Tag.motionZ)));
        add("speedx", () -> speed(Math.abs(Tag.motionX)));
        add("speedy", () -> speed(Math.abs(Tag.motionY)));
        add("speedz", () -> speed(Math.abs(Tag.motionZ)));
        add("speedxz", () -> speed(Math.sqrt(Tag.motionX * Tag.motionX + Tag.motionZ * Tag.motionZ)));
        add("direction", () -> {
            float direction = Tag.player.getYRot() % 360;
            if (direction >= 180) {
                direction -= 360;
            } else if (direction < -180) {
                direction += 360;
            }
            return format("%.2f", direction);
        });
        add("roughdirection", () -> ROUGH[quarter(4)]);
        add("finedirection", () -> FINE[quarter(8)]);
        add("abrroughdirection", () -> ABR_ROUGH[quarter(4)]);
        add("abrfinedirection", () -> ABR_FINE[quarter(8)]);
        add("directionhud", () -> {
            int direction = quarter(16);
            String left = ABR_FINE[(direction / 2 + 7) % 8];
            String center = ABR_FINE[(direction / 2) % 8];
            String right = ABR_FINE[(direction / 2 + 1) % 8];
            if (direction % 2 == 0) return String.format("§r%s   §c%s§r   %s", left, center, right);
            return String.format("§r   %2s   %2s   ", center, right);
        });
    }

    private static void add(String name, Supplier<String> value, String... aliases) {
        Tag.add("playerposition", name, value, aliases);
    }

    private static String format(String format, double value) {
        return String.format(Locale.ENGLISH, format, value);
    }

    private static String speed(double perTick) {
        return format("%.3f", TICKS * perTick);
    }

    /** Which of {@code count} equal headings (a power of two) the player faces, south being 0. */
    private static int quarter(int count) {
        return Mth.floor(Tag.player.getYRot() * count / 360.0 + 0.5) & (count - 1);
    }
}

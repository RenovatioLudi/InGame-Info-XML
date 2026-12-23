package gtnhqol.ingameinfo.tag;

import gtnhqol.ingameinfo.Compat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.function.Supplier;

/** Game and real time (InGame Info XML, tag/TagTime.java). */
final class TimeTags {

    private TimeTags() {
    }

    static void register() {
        add("worldtimetotal", () -> {
            long seconds = Tag.level.getGameTime() / 20;
            long days = seconds / 86400;
            String time = String.format(Locale.ENGLISH, "%02d:%02d:%02d",
                    seconds / 3600 % 24, seconds / 60 % 60, seconds % 60);
            return days >= 1 ? days + "d " + time : time;
        });
        add("day", () -> String.valueOf(Compat.dayTime(Tag.level) / 24000));
        add("mctimeh", () -> two(hour()));
        add("mctimem", () -> two(minute()));
        add("mctime24", () -> two(hour()) + ":" + two(minute()), "mctime");
        add("mctime12", () -> {
            long hour = hour();
            String half = "AM";
            if (hour >= 12) {
                hour -= 12;
                half = "PM";
            }
            if (hour == 0) hour = 12;
            return two(hour) + ":" + two(minute()) + " " + half;
        });
        SimpleDateFormat real24 = new SimpleDateFormat("HH:mm");
        add("rltime24", () -> real24.format(new Date()), "rltime");
        SimpleDateFormat real12 = new SimpleDateFormat("hh:mm a");
        add("rltime12", () -> real12.format(new Date()));
    }

    private static void add(String name, Supplier<String> value, String... aliases) {
        Tag.add("time", name, value, aliases);
    }

    private static long hour() {
        return (Compat.dayTime(Tag.level) / 1000 + 6) % 24;
    }

    private static long minute() {
        return Compat.dayTime(Tag.level) % 1000 * 60 / 1000;
    }

    private static String two(long value) {
        return String.format(Locale.ENGLISH, "%02d", value);
    }
}

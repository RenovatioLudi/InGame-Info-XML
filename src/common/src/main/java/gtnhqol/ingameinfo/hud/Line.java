package gtnhqol.ingameinfo.hud;

import gtnhqol.ingameinfo.Alignment;
import gtnhqol.ingameinfo.value.Value;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;
import org.jetbrains.annotations.Nullable;

/** One line of the HUD, evaluated every tick (InGame Info XML, client/gui/InfoText.java). */
public final class Line {

    private static final String MARK = "{ICON|";

    private final Alignment alignment;
    private final List<Value> values;
    private final Map<String, Icon> attached = new LinkedHashMap<>();
    /** The pictures that have already left their place in this evaluation. */
    private final Set<String> placed = new HashSet<>();
    /** The pictures to draw. As in 1.7.10, one that has dropped out of the text stays until the whole line is empty. */
    final Collection<Icon> shown = attached.values();
    String text = "";
    int x;
    int y;
    boolean active;

    Line(Alignment alignment, List<Value> values) {
        this.alignment = alignment;
        this.values = values;
        for (Value value : values) value.setParent(this);
    }

    void update(int index, int screenWidth, int screenHeight, ToIntFunction<String> widths) {
        placed.clear();
        StringBuilder builder = new StringBuilder();
        for (Value value : values) {
            try {
                if (value.isValidSize()) builder.append(value.getReplacedValue());
            } catch (Exception e) {
                builder.append("<ERROR>");
            }
        }
        active = builder.length() > 0;
        if (!active) attached.clear();
        layoutIcons(builder, widths);
        text = builder.toString();
        x = alignment.getX(screenWidth, widths.applyAsInt(text));
        y = alignment.getY(screenHeight, (alignment.isBottom() ? index + 1 : index) * 10);
    }

    /** Swaps every picture's placeholder for spaces and notes where the picture goes. */
    private void layoutIcons(StringBuilder builder, ToIntFunction<String> widths) {
        int start;
        while ((start = builder.indexOf(MARK)) >= 0) {
            int bar = builder.indexOf("|", start + MARK.length());
            int end = bar < 0 ? -1 : builder.indexOf("}", bar);
            if (end < 0) break;
            Icon icon = attached.get(builder.substring(start + MARK.length(), bar));
            if (icon != null) {
                icon.x = widths.applyAsInt(builder.substring(0, start));
            }
            builder.replace(start, end + 1, builder.substring(bar + 1, end));
        }
    }

    @Nullable
    public Icon icon(String key) {
        return attached.get(key);
    }

    public void attach(String key, Icon icon) {
        attached.put(key, icon);
    }

    public void detach(String key) {
        attached.remove(key);
    }

    /**
     * The text that makes room for a picture: a placeholder the first time in an evaluation, plain spaces after that.
     */
    public String place(String key, Icon icon) {
        String spaces = Hud.spaces(icon.width());
        return placed.add(key) ? MARK + key + "|" + spaces + "}" : spaces;
    }
}

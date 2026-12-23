package gtnhqol.ingameinfo.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import gtnhqol.ingameinfo.tag.Tag;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** GTNH's GuiTags: every tag by category, with its description and a search field. */
public final class TagListScreen extends IgiScreen {

    private static final int TOP = 18;
    private static final int SLOT = 24;
    private static final int ENTRY = 20;
    private static final int OFFSET_X = 150;

    /** A row is a category heading ({@code description == null}) or one tag. */
    private record Row(String name, String description, List<String> lines) {
    }

    private final Map<String, Map<String, String>> tags = new TreeMap<>();
    private final List<Row> rows = new ArrayList<>();
    private final Scroll scroll = new Scroll(SLOT);

    public TagListScreen() {
        super(Component.translatable("gui.ingameinfoxml.taglist"));
    }

    @Override
    protected void init() {
        tags.clear();
        for (Tag tag : Tag.all()) {
            tags.computeIfAbsent(tag.listCategory(), k -> new TreeMap<>()).putIfAbsent(tag.listName(),
                    tag.listDescription());
        }
        scroll.reset();
        scroll.top = TOP;
        scroll.bottom = height - 30;
        scroll.barX = width / 2 + listWidth() / 2 - 6;
        filter("");

        EditBox search = new EditBox(font, width / 2 - 155, height - 24, 150, 18, Component.empty());
        search.setMaxLength(32);
        search.setResponder(text -> filter(text.toLowerCase(Locale.ROOT)));
        addRenderableWidget(search);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(width / 2 + 5, height - 25, 150, 20).build());
    }

    private void filter(String pattern) {
        rows.clear();
        for (Map.Entry<String, Map<String, String>> category : tags.entrySet()) {
            rows.add(new Row(category.getKey(), null, List.of()));
            boolean any = false;
            for (Map.Entry<String, String> tag : category.getValue().entrySet()) {
                if (tag.getKey().toLowerCase(Locale.ROOT).contains(pattern)
                        || tag.getValue().toLowerCase(Locale.ROOT).contains(pattern)) {
                    any = true;
                    rows.add(new Row(tag.getKey(), tag.getValue(), wrap(tag.getValue())));
                }
            }
            if (!any) rows.remove(rows.size() - 1);
        }
    }

    /** Breaks a description at spaces the way GuiTagList does. */
    private List<String> wrap(String description) {
        int limit = listWidth() - OFFSET_X - 6;
        List<String> lines = new ArrayList<>();
        if (font.width(description) >= limit) {
            while (font.width(description) > limit) {
                String trimmed = font.plainSubstrByWidth(description, limit);
                int space = trimmed.lastIndexOf(' ');
                if (space < 1) break;
                description = description.substring(space + 1);
                lines.add(trimmed.substring(0, space));
            }
        }
        lines.add(description);
        return lines;
    }

    private int listWidth() {
        return Math.min(Math.max(width, 400), 440);
    }

    @Override
    protected void drawContent() {
        fill(0, scroll.top, width, scroll.bottom, 0x66000000);
        scroll.rows(rows.size());

        int x = width / 2 - listWidth() / 2 + 2;
        scissor(0, scroll.top, width, scroll.bottom);
        for (int i = 0; i < rows.size(); i++) {
            int y = scroll.y(i);
            if (y > scroll.bottom || y + ENTRY < scroll.top) continue;
            Row row = rows.get(i);
            if (row.description() == null) {
                text(row.name(), x + (listWidth() - font.width(row.name())) / 2, y + (ENTRY - 9 + 1) / 2,
                        0xFFFFFF, false);
            } else {
                text(row.name(), x, y + ENTRY / 2 - 9 / 2, 0xFFFFFF, false);
                int count = row.lines().size();
                for (int line = 0; line < count; line++) {
                    text(row.lines().get(line), x + OFFSET_X, y + (ENTRY - 10 * count) / 2 + 10 * line, 0xFFFFFF,
                            false);
                }
            }
        }
        unscissor();
        scroll.drawEdges(this, width);
    }

    @Override
    protected void drawOverlay() {
        centered(title.getString(), width / 2, 5, 0xFFFFFF);
    }

    @Override
    protected boolean clicked(double x, double y, int button) {
        scroll.press(x, y, button);
        return false;
    }

    @Override
    protected void released() {
        scroll.release();
    }

    @Override
    protected boolean dragged(double dy) {
        return scroll.drag(dy);
    }

    @Override
    protected boolean scrolled(double x, double y, double amount) {
        return scroll.wheel(amount);
    }
}

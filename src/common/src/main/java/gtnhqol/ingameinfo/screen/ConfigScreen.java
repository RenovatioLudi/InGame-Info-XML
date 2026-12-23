package gtnhqol.ingameinfo.screen;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import gtnhqol.ingameinfo.Compat;
import gtnhqol.ingameinfo.Config;
import gtnhqol.ingameinfo.hud.Draw;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * Forge 1.7.10's config screen as GTNH shows it: the categories at the root, one screen per category, undo and reset
 * buttons on every row, and Hodgepodge's search box.
 */
public final class ConfigScreen extends IgiScreen {

    private static final List<String> CATEGORIES = List.of("alignment", "general");
    private static final String UNDO = "↶";
    private static final String RESET = "☄";
    private static final int SLOT = 20;
    private static final int ENTRY = 16;
    private static final int TOOLTIP_DELAY = 800;

    /** Kept while moving between the categories, and emptied when the screen is opened, as Hodgepodge does. */
    private static String search = "";

    /** The file in use, shortened as 1.7.10 shows it. */
    private static String title() {
        return "/.minecraft/config/" + Config.fileName();
    }

    private final Screen parent;
    /** Null at the root. */
    private final String category;
    private final Edits edits;
    private final Map<String, ConfigScreen> children = new HashMap<>();
    private final Scroll scroll = new Scroll(SLOT);
    private final List<Row> rows = new ArrayList<>();
    private final List<Row> shown = new ArrayList<>();
    private boolean applyGlobally;
    private Button undoAll;
    private Button resetAll;
    private Button checkbox;
    private EditBox searchBox;
    private int labelX;
    private int controlX;
    private int controlWidth;
    private Object hovered;
    private long hoveredSince;

    public ConfigScreen(Screen parent) {
        this(parent, null, new Edits());
        // opened anew, not from one of its own categories
        search = "";
    }

    private ConfigScreen(Screen parent, String category, Edits edits) {
        super(Component.literal(title()));
        this.parent = parent;
        this.category = category;
        this.edits = edits;
    }

    /** One line of the list: a category's button, or one option. */
    private static final class Row {
        String category;
        Config.Option option;
        String label;
        List<FormattedCharSequence> tooltip;
        AbstractWidget control;
        Button undo;
        Button reset;
        int y;
    }

    /** The values as they were when the screen opened and as they are edited, shared by the root and its categories. */
    private static final class Edits {
        private final Map<Config.Option, String> before = new HashMap<>();
        private final Map<Config.Option, String> current = new HashMap<>();

        Edits() {
            for (String category : CATEGORIES) {
                for (Config.Option option : Config.options(category)) {
                    String value = normal(option, option.get());
                    before.put(option, value);
                    current.put(option, value);
                }
            }
        }

        private static String normal(Config.Option option, String value) {
            switch (option.type) {
                case BOOLEAN:
                    return String.valueOf(Boolean.parseBoolean(value));
                case INTEGER:
                    return String.valueOf(Integer.parseInt(value.trim()));
                default:
                    return value;
            }
        }

        String get(Config.Option option) {
            return current.get(option);
        }

        void set(Config.Option option, String value) {
            current.put(option, value);
        }

        boolean changed(Config.Option option) {
            return !current.get(option).equals(before.get(option));
        }

        boolean isDefault(Config.Option option) {
            return current.get(option).equals(normal(option, option.defaultValue));
        }

        void undo(Config.Option option, boolean enabled) {
            if (enabled) current.put(option, before.get(option));
        }

        void reset(Config.Option option, boolean enabled) {
            if (enabled) current.put(option, normal(option, option.defaultValue));
        }

        /** Stores what changed; an invalid value becomes the default. Returns whether a restart is needed. */
        boolean save() {
            boolean restart = false;
            boolean any = false;
            for (Map.Entry<Config.Option, String> entry : current.entrySet()) {
                Config.Option option = entry.getKey();
                if (!changed(option)) continue;
                any = true;
                String value = option.valid(entry.getValue()) ? entry.getValue() : option.defaultValue;
                option.set(value);
                if (option.restart && !value.equals(before.get(option))) restart = true;
            }
            // Forge tells the mod to read its options only when the screen changed something.
            if (any) Config.readKeyName();
            Config.save();
            return restart;
        }
    }

    private static final class IntSlider extends AbstractSliderButton {
        private final int min;
        private final int max;
        private final java.util.function.IntConsumer changed;

        IntSlider(int x, int width, int min, int max, int start, java.util.function.IntConsumer changed) {
            super(x, 0, width, 18, Component.empty(), (double) (start - min) / (max - min));
            this.min = min;
            this.max = max;
            this.changed = changed;
            updateMessage();
        }

        private int intValue() {
            return (int) Math.round(min + value * (max - min));
        }

        void show(int shownValue) {
            if (intValue() == shownValue) return;
            value = (double) (shownValue - min) / (max - min);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(String.valueOf(intValue())));
        }

        @Override
        protected void applyValue() {
            changed.accept(intValue());
        }
    }

    private static String translate(String key, String fallback) {
        String text = I18n.get(key);
        return text.equals(key) ? fallback : text;
    }

    private static String label(Config.Option option) {
        return translate("ingameinfoxml.config." + option.name, option.name);
    }

    private static String categoryLabel(String category) {
        return translate("ingameinfoxml.config.category." + category, category);
    }

    private boolean enabled(Config.Option option) {
        return !(option.restart && minecraft.level != null);
    }

    @Override
    protected void init() {
        applyGlobally = false;
        rows.clear();
        scroll.top = category == null ? 23 : 33;
        scroll.bottom = height - 32;

        int scrollBarX;
        if (category == null) {
            scrollBarX = width / 2 + 200;
        } else {
            int labelWidth = 0;
            for (Config.Option option : Config.options(category)) {
                labelWidth = Math.max(labelWidth, font.width(label(option)));
            }
            int viewWidth = labelWidth + 8 + width / 2;
            labelX = width / 2 - viewWidth / 2;
            controlX = labelX + labelWidth + 8;
            int maxRight = width / 2 + viewWidth / 2 - 5;
            scrollBarX = maxRight + 5;
            controlWidth = maxRight - controlX - 45;
        }
        scroll.barX = scrollBarX;

        addBottomButtons();
        addSearchBox();

        if (category == null) {
            for (String name : CATEGORIES) rows.add(categoryRow(name, scrollBarX));
        } else {
            List<Config.Option> options = Config.options(category);
            options.sort(java.util.Comparator.comparing(o -> o.name));
            for (Config.Option option : options) rows.add(optionRow(option, scrollBarX));
        }
        filter();
    }

    private void addBottomButtons() {
        int undoGlyph = font.width(UNDO) * 2;
        int resetGlyph = font.width(RESET) * 2;
        int doneWidth = Math.max(font.width(I18n.get("gui.done")) + 20, 100);
        int undoWidth = font.width(" " + I18n.get("ingameinfoxml.configgui.tooltip.undoChanges")) + undoGlyph + 20;
        int resetWidth = font.width(" " + I18n.get("ingameinfoxml.configgui.tooltip.resetToDefault")) + resetGlyph + 20;
        int checkWidth = font.width(I18n.get("ingameinfoxml.configgui.applyGlobally")) + 13;
        int x = width / 2 - (doneWidth + 5 + undoWidth + 5 + resetWidth + 5 + checkWidth) / 2;

        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> done())
                .bounds(x, height - 29, doneWidth, 20).build());
        undoAll = addRenderableWidget(Button.builder(Component.empty(),
                b -> scope().forEach(o -> edits.undo(o, enabled(o))))
                .bounds(x + doneWidth + 5, height - 29, undoWidth, 20).build());
        resetAll = addRenderableWidget(Button.builder(Component.empty(),
                b -> scope().forEach(o -> edits.reset(o, enabled(o))))
                .bounds(x + doneWidth + 5 + undoWidth + 5, height - 29, resetWidth, 20).build());
        // Forge draws its checkbox on a disabled button's texture; clicked() handles the click.
        checkbox = Button.builder(Component.empty(), b -> { })
                .bounds(x + doneWidth + 5 + undoWidth + 5 + resetWidth + 5, height - 24, 11, 11).build();
        checkbox.active = false;
    }

    private void addSearchBox() {
        int x = width / 2 + font.width(title()) / 2 + 10;
        searchBox = new EditBox(font, x, 5, Math.max(0, width - x - 10), 12, Component.empty());
        searchBox.setMaxLength(32);
        searchBox.setValue(search);
        searchBox.setResponder(value -> {
            search = value.toLowerCase(Locale.ROOT);
            filter();
        });
        addRenderableWidget(searchBox);
    }

    private Row categoryRow(String name, int scrollBarX) {
        Row row = new Row();
        row.category = name;
        row.label = categoryLabel(name);
        String key = "ingameinfoxml.config.category." + name + ".tooltip";
        row.tooltip = tooltipLines(row.label, translate(key, "No tooltip defined."), null, false);
        row.control = addWidget(Button.builder(Component.empty(), b -> Compat.setScreen(minecraft,
                children.computeIfAbsent(name, c -> new ConfigScreen(this, c, edits))))
                .bounds(width / 2 - 150, 0, 300, 18).build());
        row.undo = addWidget(small(scrollBarX - 44,
                b -> Config.options(name).forEach(o -> edits.undo(o, enabled(o)))));
        row.reset = addWidget(small(scrollBarX - 22,
                b -> Config.options(name).forEach(o -> edits.reset(o, enabled(o)))));
        return row;
    }

    private Row optionRow(Config.Option option, int scrollBarX) {
        Row row = new Row();
        row.option = option;
        row.label = label(option);
        String comment = translate("ingameinfoxml.config." + option.name + ".tooltip", option.comment);
        String defaults = option.type == Config.Type.INTEGER
                ? I18n.get("ingameinfoxml.configgui.tooltip.defaultNumeric", option.min, option.max,
                        option.defaultValue)
                : I18n.get("ingameinfoxml.configgui.tooltip.default", option.defaultValue);
        row.tooltip = tooltipLines(row.label, comment, defaults, option.restart);

        switch (option.type) {
            case BOOLEAN:
                row.control = Button.builder(Component.empty(), b -> {
                    if (enabled(option)) {
                        edits.set(option, String.valueOf(!Boolean.parseBoolean(edits.get(option))));
                    }
                }).bounds(controlX, 0, controlWidth, 18).build();
                break;
            case INTEGER:
                row.control = new IntSlider(controlX, controlWidth, option.min, option.max,
                        Integer.parseInt(edits.get(option)), v -> edits.set(option, String.valueOf(v)));
                break;
            default:
                EditBox box = new EditBox(font, controlX + 2, 0, controlWidth - 4, 16, Component.literal(row.label));
                box.setMaxLength(10000);
                box.setValue(edits.get(option));
                box.setResponder(v -> edits.set(option, v));
                row.control = box;
        }
        addWidget(row.control);
        row.undo = addWidget(small(scrollBarX - 44, b -> edits.undo(option, enabled(option))));
        row.reset = addWidget(small(scrollBarX - 22, b -> edits.reset(option, enabled(option))));
        return row;
    }

    private static Button small(int x, Button.OnPress press) {
        return Button.builder(Component.empty(), press).bounds(x, 0, 18, 18).build();
    }

    private List<FormattedCharSequence> tooltipLines(String name, String comment, String defaults, boolean restart) {
        List<FormattedCharSequence> lines = new ArrayList<>(wrap("§a" + name + "\n§e" + comment));
        if (defaults != null) lines.addAll(wrap("§b" + defaults));
        if (restart) {
            lines.add(Component.literal("§c[" + I18n.get("ingameinfoxml.configgui.gameRestartTitle") + "]")
                    .getVisualOrderText());
        }
        return lines;
    }

    private List<FormattedCharSequence> wrap(String text) {
        return font.split(Component.literal(text), 300);
    }

    private void filter() {
        String pattern = search.toLowerCase(Locale.ROOT);
        shown.clear();
        for (Row row : rows) {
            boolean match;
            if (row.option != null) {
                match = matches(row.option.name, pattern) || matches(row.label, pattern);
            } else {
                match = matches(row.category, pattern) || matches(row.label, pattern)
                        || Config.options(row.category).stream()
                                .anyMatch(o -> matches(o.name, pattern) || matches(label(o), pattern));
            }
            if (match) shown.add(row);
        }
    }

    private static boolean matches(String text, String pattern) {
        return text.toLowerCase(Locale.ROOT).contains(pattern);
    }

    /** The options the bottom Undo and Reset buttons act on. At the root only "Apply globally" reaches any. */
    private List<Config.Option> scope() {
        if (category != null) return Config.options(category);
        List<Config.Option> all = new ArrayList<>();
        if (applyGlobally) {
            for (String name : CATEGORIES) all.addAll(Config.options(name));
        }
        return all;
    }

    private void done() {
        if (category != null) {
            onClose();
            return;
        }
        if (edits.save()) {
            Compat.setScreen(minecraft, new AlertScreen(() -> Compat.setScreen(minecraft, parent),
                    Component.translatable("ingameinfoxml.configgui.gameRestartTitle"),
                    Component.translatable("ingameinfoxml.configgui.gameRestartRequired"),
                    Component.translatable("ingameinfoxml.configgui.confirmRestartMessage"), true));
        } else {
            onClose();
        }
    }

    @Override
    public void onClose() {
        Compat.setScreen(minecraft, parent);
    }

    private void hideRows() {
        for (Row row : rows) {
            show(row.control, false);
            show(row.undo, false);
            show(row.reset, false);
        }
    }

    private void place(Row row, int y) {
        row.y = y;
        show(row.control, true);
        show(row.undo, true);
        show(row.reset, true);
        row.control.setY(row.control instanceof EditBox ? y + 1 : y);
        row.undo.setY(y);
        row.reset.setY(y);
        if (row.option == null) {
            List<Config.Option> options = Config.options(row.category);
            row.undo.active = options.stream().anyMatch(edits::changed);
            row.reset.active = !options.stream().allMatch(edits::isDefault);
            return;
        }
        Config.Option option = row.option;
        boolean enabled = enabled(option);
        String value = edits.get(option);
        if (row.control instanceof EditBox box) {
            box.setEditable(enabled);
            if (!box.getValue().equals(value)) box.setValue(value);
        } else {
            row.control.active = enabled;
            if (row.control instanceof IntSlider slider) slider.show(Integer.parseInt(value));
        }
        row.undo.active = enabled && edits.changed(option);
        row.reset.active = enabled && !edits.isDefault(option);
    }

    @Override
    protected void drawContent() {
        List<Config.Option> scope = scope();
        boolean any = scope.stream().anyMatch(this::enabled);
        undoAll.active = any && scope.stream().anyMatch(edits::changed);
        resetAll.active = any && !scope.stream().allMatch(edits::isDefault);

        fill(0, scroll.top, width, scroll.bottom, 0x66000000);
        scroll.rows(shown.size());
        boolean over = mouseY >= scroll.top && mouseY < scroll.bottom;
        int x = over ? mouseX : -1;
        int y = over ? mouseY : -1;
        hideRows();
        scissor(0, scroll.top, width, scroll.bottom);
        for (int i = 0; i < shown.size(); i++) {
            int rowY = scroll.y(i);
            if (rowY > scroll.bottom || rowY + ENTRY < scroll.top) continue;
            Row row = shown.get(i);
            place(row, rowY);
            drawRow(row, x, y);
        }
        unscissor();
        scroll.drawEdges(this, width);
    }

    private void drawRow(Row row, int x, int y) {
        renderWidget(row.control, x, y);
        if (row.option == null) {
            centered(row.label, width / 2, row.y + 5, color(row.control, x, y));
        } else {
            boolean changed = edits.changed(row.option);
            String value = edits.get(row.option);
            String style = !row.option.valid(value) ? "§c" : changed ? "§f" : "§7";
            text(style + (changed ? "§o" : "") + row.label, labelX, row.y + ENTRY / 2 - 9 / 2, 0xFFFFFF, false);
            if (row.option.type == Config.Type.BOOLEAN) {
                centered(value, controlX + controlWidth / 2, row.y + 5,
                        Boolean.parseBoolean(value) ? 0x00AA00 : 0xAA0000);
            }
        }
        renderWidget(row.undo, x, y);
        centered(UNDO, row.undo.getX() + 9, row.y + 5, color(row.undo, x, y));
        renderWidget(row.reset, x, y);
        centered(RESET, row.reset.getX() + 9, row.y + 5, color(row.reset, x, y));
    }

    /** The label colour of a Forge button. */
    private static int color(AbstractWidget widget, int x, int y) {
        if (!widget.active) return 0xA0A0A0;
        return widget.isMouseOver(x, y) ? 0xFFFFA0 : 0xE0E0E0;
    }

    @Override
    protected void drawOverlay() {
        centered(title(), width / 2, 8, 0xFFFFFF);
        if (category != null) centered(categoryLabel(category), width / 2, 18, 0xFFFFFF);
        glyphLabel(undoAll, UNDO, "ingameinfoxml.configgui.tooltip.undoChanges");
        glyphLabel(resetAll, RESET, "ingameinfoxml.configgui.tooltip.resetToDefault");

        renderWidget(checkbox, mouseX, mouseY);
        if (applyGlobally) centered("x", checkbox.getX() + 11 / 2 + 1, checkbox.getY() + 1, 0xE0E0E0);
        text(I18n.get("ingameinfoxml.configgui.applyGlobally"), checkbox.getX() + 13, checkbox.getY() + 2, 0xE0E0E0,
                true);

        if (searchBox.getValue().isEmpty() && !searchBox.isFocused()) {
            text(I18n.get("ingameinfoxml.configgui.search"), searchBox.getX() + 2, 8, 0xFFFFFF, false);
        }
        drawTooltips();
    }

    /** A button label with its glyph at twice the size, placed as GuiUnicodeGlyphButton places it. */
    private void glyphLabel(Button button, String glyph, String key) {
        String label = " " + I18n.get(key);
        int glyphWidth = font.width(glyph) * 2;
        int textWidth = font.width(label);
        int color = color(button, mouseX, mouseY);
        int glyphX = (int) ((button.getX() + button.getWidth() / 2 - textWidth / 2) / 2.0F - glyphWidth / 4.0F + 2);
        int glyphY = (int) ((button.getY() + (20 - 8) / 2.0F / 2.0F - 1) / 2.0F);
        Draw.push(graphics);
        Draw.scale(graphics, 2.0F);
        centered(glyph, glyphX, glyphY, color);
        Draw.pop(graphics);
        centered(label, (int) (button.getX() + button.getWidth() / 2 + glyphWidth / 2.0F), button.getY() + 6, color);
    }

    /** HoverChecker's test, both edges included. */
    private boolean over(int left, int top, int width, int height) {
        return mouseX >= left && mouseX <= left + width && mouseY >= top && mouseY <= top + height;
    }

    private boolean over(AbstractWidget widget) {
        return isShown(widget) && over(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
    }

    private void drawTooltips() {
        Object key = null;
        List<FormattedCharSequence> lines = null;
        if (mouseY > scroll.top && mouseY < scroll.bottom) {
            for (Row row : shown) {
                if (!isShown(row.control)) continue;
                if (row.option == null ? over(row.control) : over(2, row.y, controlX - 10, ENTRY)) {
                    key = row;
                    lines = row.tooltip;
                }
                if (over(row.undo)) {
                    key = row.undo;
                    lines = List.of(Component.translatable("ingameinfoxml.configgui.tooltip.undoChanges")
                            .getVisualOrderText());
                }
                if (over(row.reset)) {
                    key = row.reset;
                    lines = List.of(Component.translatable("ingameinfoxml.configgui.tooltip.resetToDefault")
                            .getVisualOrderText());
                }
            }
        }
        if (over(undoAll)) {
            key = undoAll;
            lines = wrap(I18n.get("ingameinfoxml.configgui.tooltip.undoAll"));
        }
        if (over(resetAll)) {
            key = resetAll;
            lines = wrap(I18n.get("ingameinfoxml.configgui.tooltip.resetAll"));
        }
        if (over(checkbox.getX(), checkbox.getY(), checkWidth(), 11)) {
            key = checkbox;
            lines = wrap(I18n.get("ingameinfoxml.configgui.tooltip.applyGlobally"));
        }
        if (key != hovered) {
            hovered = key;
            hoveredSince = System.currentTimeMillis();
        }
        if (key != null && System.currentTimeMillis() - hoveredSince >= TOOLTIP_DELAY) tooltip(lines);
    }

    private int checkWidth() {
        return font.width(I18n.get("ingameinfoxml.configgui.applyGlobally")) + 13;
    }

    @Override
    protected boolean clicked(double x, double y, int button) {
        if (button == InputConstants.MOUSE_BUTTON_LEFT && x >= checkbox.getX() && x < checkbox.getX() + checkWidth() && y >= checkbox.getY()
                && y < checkbox.getY() + 11) {
            applyGlobally = !applyGlobally;
            checkbox.playDownSound(minecraft.getSoundManager());
            return true;
        }
        if (button == InputConstants.MOUSE_BUTTON_RIGHT && searchBox.isMouseOver(x, y)) searchBox.setValue("");
        // A row cut off by the list's edge can't be clicked outside the list.
        if (y < scroll.top || y > scroll.bottom) {
            hideRows();
        } else if (getChildAt(x, y).isEmpty()) {
            scroll.press(x, y, button);
        }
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

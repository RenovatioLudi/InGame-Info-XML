package gtnhqol.ingameinfo.screen;

import com.mojang.blaze3d.platform.InputConstants;

/** The scrolling of a 1.7.10 GuiSlot list: a short list is centred, a long one gets a 6 pixel scroll bar. */
final class Scroll {

    private static final int BAR = 6;

    private enum Drag { NONE, BAR, LIST }

    private final int slot;
    private Drag drag = Drag.NONE;
    private float amount;
    private int rows;
    int top;
    int bottom;
    int barX;

    Scroll(int slot) {
        this.slot = slot;
    }

    /** The y of row {@code i}'s top edge. */
    int y(int i) {
        return top + 4 - (int) amount + i * slot;
    }

    /** Call once a frame before drawing, with the number of rows shown. */
    void rows(int count) {
        rows = count;
        clamp();
    }

    void reset() {
        amount = 0;
        drag = Drag.NONE;
    }

    /** Negative when the list is shorter than its space, which centres it. */
    private int max() {
        int max = rows * slot - (bottom - top - 4);
        return max < 0 ? max / 2 : max;
    }

    private void clamp() {
        int max = max();
        if (amount < 0) amount = 0;
        if (amount > max) amount = max;
    }

    private int barHeight() {
        int track = bottom - top;
        int contents = Math.max(1, rows * slot);
        return Math.max(32, Math.min(track * track / contents, track - 8));
    }

    /** The shading at both edges and the scroll bar. */
    void drawEdges(IgiScreen screen, int width) {
        screen.gradient(0, top, width, top + 4, 0xFF000000, 0x00000000);
        screen.gradient(0, bottom - 4, width, bottom, 0x00000000, 0xFF000000);
        int max = max();
        if (max > 0) {
            int height = barHeight();
            int y = Math.max(top, (int) amount * (bottom - top - height) / max + top);
            screen.fill(barX, top, barX + BAR, bottom, 0xFF000000);
            screen.fill(barX, y, barX + BAR, y + height, 0xFF808080);
            screen.fill(barX, y, barX + BAR - 1, y + height - 1, 0xFFC0C0C0);
        }
    }

    /** A press that no widget took starts dragging the bar or the list. */
    void press(double x, double y, int button) {
        if (button == InputConstants.MOUSE_BUTTON_LEFT && y >= top && y <= bottom) {
            drag = x >= barX && x <= barX + BAR ? Drag.BAR : Drag.LIST;
        }
    }

    void release() {
        drag = Drag.NONE;
    }

    boolean drag(double dy) {
        if (drag == Drag.NONE) return false;
        if (drag == Drag.BAR) {
            int room = Math.max(1, bottom - top - barHeight());
            amount += (float) (dy * Math.max(1, max()) / room);
        } else {
            amount -= (float) dy;
        }
        clamp();
        return true;
    }

    boolean wheel(double notches) {
        if (notches == 0) return false;
        amount += notches > 0 ? -slot / 2 : slot / 2;
        clamp();
        return true;
    }
}

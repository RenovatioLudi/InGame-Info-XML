package gtnhqol.ingameinfo.screen;

import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
//#if <=1.21.1
import net.minecraft.client.gui.GuiGraphics;
//#else
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
//#endif

/**
 * A screen drawn in two passes: {@link #drawContent} under the widgets and {@link #drawOverlay} over them, with plain
 * mouse hooks. The differences between Minecraft versions stay in here.
 */
abstract class IgiScreen extends Screen {

    //#if <=1.21.1
    protected GuiGraphics graphics;
    //#else
    protected GuiGraphicsExtractor graphics;
    //#endif
    protected int mouseX;
    protected int mouseY;
    private float partial;

    IgiScreen(Component title) {
        super(title);
    }

    protected abstract void drawContent();

    protected abstract void drawOverlay();

    protected boolean clicked(double x, double y, int button) {
        return false;
    }

    protected void released() {
    }

    protected boolean dragged(double dy) {
        return false;
    }

    protected boolean scrolled(double x, double y, double amount) {
        return false;
    }

    //#if <=1.20.1
    @Override
    public void render(GuiGraphics g, int x, int y, float partialTick) {
        capture(g, x, y, partialTick);
        renderBackground(g);
        drawContent();
        super.render(g, x, y, partialTick);
        drawOverlay();
    }

    private void capture(GuiGraphics g, int x, int y, float partialTick) {
        graphics = g;
        mouseX = x;
        mouseY = y;
        partial = partialTick;
    }

    @Override
    public void tick() {
        for (GuiEventListener child : children()) {
            if (child instanceof EditBox box) box.tick();
        }
    }
    //#elif <=1.21.1
    @Override
    public void renderBackground(GuiGraphics g, int x, int y, float partialTick) {
        capture(g, x, y, partialTick);
        super.renderBackground(g, x, y, partialTick);
        drawContent();
    }

    @Override
    public void render(GuiGraphics g, int x, int y, float partialTick) {
        super.render(g, x, y, partialTick);
        capture(g, x, y, partialTick);
        drawOverlay();
    }

    private void capture(GuiGraphics g, int x, int y, float partialTick) {
        graphics = g;
        mouseX = x;
        mouseY = y;
        partial = partialTick;
    }
    //#elif <=26.3
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int x, int y, float partialTick) {
        capture(g, x, y, partialTick);
        super.extractBackground(g, x, y, partialTick);
        drawContent();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int x, int y, float partialTick) {
        super.extractRenderState(g, x, y, partialTick);
        capture(g, x, y, partialTick);
        drawOverlay();
    }

    private void capture(GuiGraphicsExtractor g, int x, int y, float partialTick) {
        graphics = g;
        mouseX = x;
        mouseY = y;
        partial = partialTick;
    }
    //#else
    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        capture(g);
        super.extractBackground(g);
        drawContent();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        capture(g);
        drawOverlay();
    }

    private void capture(GuiGraphicsExtractor g) {
        graphics = g;
        mouseX = g.mouseX();
        mouseY = g.mouseY();
        partial = g.partialTicks();
    }
    //#endif

    //#if <=1.21.1
    @Override
    public boolean mouseClicked(double x, double y, int button) {
        unfocusOutside(x, y);
        return clicked(x, y, button) || super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        released();
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return dragged(dy) || super.mouseDragged(x, y, button, dx, dy);
    }
    //#else
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        unfocusOutside(event.x(), event.y());
        return clicked(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        released();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return dragged(dy) || super.mouseDragged(event, dx, dy);
    }
    //#endif

    //#if <=1.20.1
    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        return scrolled(x, y, amount) || super.mouseScrolled(x, y, amount);
    }
    //#else
    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return scrolled(x, y, scrollY) || super.mouseScrolled(x, y, scrollX, scrollY);
    }
    //#endif

    /** A text field loses the keyboard when the click is somewhere else, as in 1.7.10. */
    private void unfocusOutside(double x, double y) {
        if (getFocused() instanceof EditBox box && !box.isMouseOver(x, y)) {
            setFocused(null);
        }
    }

    /** {@code visible} is protected from 26.4 on. */
    protected static void show(AbstractWidget widget, boolean visible) {
        //#if <=26.3
        widget.visible = visible;
        //#else
        widget.setVisible(visible);
        //#endif
    }

    protected static boolean isShown(AbstractWidget widget) {
        //#if <=26.3
        return widget.visible;
        //#else
        return widget.isVisible();
        //#endif
    }

    protected void fill(int x0, int y0, int x1, int y1, int color) {
        graphics.fill(x0, y0, x1, y1, color);
    }

    protected void gradient(int x0, int y0, int x1, int y1, int top, int bottom) {
        graphics.fillGradient(x0, y0, x1, y1, top, bottom);
    }

    protected void scissor(int x0, int y0, int x1, int y1) {
        graphics.enableScissor(x0, y0, x1, y1);
    }

    protected void unscissor() {
        graphics.disableScissor();
    }

    protected void text(String text, int x, int y, int color, boolean shadow) {
        //#if <=1.21.1
        graphics.drawString(font, text, x, y, color | 0xFF000000, shadow);
        //#else
        graphics.text(font, text, x, y, color | 0xFF000000, shadow);
        //#endif
    }

    protected void centered(String text, int x, int y, int color) {
        text(text, x - font.width(text) / 2, y, color, true);
    }

    protected void renderWidget(AbstractWidget widget, int atX, int atY) {
        //#if <=1.21.1
        widget.render(graphics, atX, atY, partial);
        //#elif <=26.3
        widget.extractRenderState(graphics, atX, atY, partial);
        //#else
        widget.extractRenderState(graphics);
        //#endif
    }

    protected void tooltip(List<FormattedCharSequence> lines) {
        //#if <=1.21.1
        graphics.renderTooltip(font, lines, mouseX, mouseY);
        //#else
        graphics.setTooltipForNextFrame(font, lines, mouseX, mouseY);
        //#endif
    }
}

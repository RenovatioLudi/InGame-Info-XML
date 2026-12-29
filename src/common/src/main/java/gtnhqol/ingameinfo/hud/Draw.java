package gtnhqol.ingameinfo.hud;

import net.minecraft.client.Minecraft;
//#if <=1.21.1
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;
//#else
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
//#endif
import org.jetbrains.annotations.Nullable;

/** The few drawing calls the HUD needs, which differ between Minecraft versions. */
public final class Draw {

    private Draw() {
    }

    //#if <=1.21.1
    /**
     * The HUD leaves depth behind (items lifted toward the viewer, letters a little over their shadows), and what is
     * drawn after it is tested against that: forget it, so the scoreboard and the chat cover the HUD as 1.7.10's do.
     */
    static void forgetDepth(GuiGraphics graphics) {
        graphics.flush();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }
    //#endif

    //#if <=1.21.1
    @Nullable
    public static ResourceLocation location(String path) {
        return ResourceLocation.tryParse(path);
    }
    //#else
    @Nullable
    public static Identifier location(String path) {
        return Identifier.tryParse(path);
    }
    //#endif

    //#if <=1.21.1
    public static void push(GuiGraphics graphics) {
        graphics.pose().pushPose();
    }

    public static void pop(GuiGraphics graphics) {
        graphics.pose().popPose();
    }

    static void translate(GuiGraphics graphics, float x, float y) {
        graphics.pose().translate(x, y, 0);
    }

    public static void scale(GuiGraphics graphics, float scale) {
        graphics.pose().scale(scale, scale, 1);
    }

    /** Draws the texture's region {@code u0, v0} to {@code u1, v1} (fractions of it) into {@code x0..x1, y0..y1}. */
    static void texture(GuiGraphics graphics, ResourceLocation texture, int x0, int y0, int x1, int y1, float u0,
                        float v0, float u1, float v1) {
        int size = 4096;
        // Flush what the game has queued, so the picture lands on top of it.
        graphics.flush();
        RenderSystem.enableBlend();
        graphics.blit(texture, x0, y0, x1 - x0, y1 - y0, u0 * size, v0 * size, Math.round((u1 - u0) * size),
                Math.round((v1 - v0) * size), size, size);
    }

    static void vanillaText(GuiGraphics graphics, String text, int x, int y, float scale) {
        push(graphics);
        scale(graphics, scale);
        graphics.drawString(Minecraft.getInstance().font, text, x, y, 0xFFFFFF);
        pop(graphics);
    }

    static void icon(GuiGraphics graphics, Icon icon, int x, int y, float scale) {
    //#else
    public static void push(GuiGraphicsExtractor graphics) {
        graphics.pose().pushMatrix();
    }

    public static void pop(GuiGraphicsExtractor graphics) {
        graphics.pose().popMatrix();
    }

    static void translate(GuiGraphicsExtractor graphics, float x, float y) {
        graphics.pose().translate(x, y);
    }

    public static void scale(GuiGraphicsExtractor graphics, float scale) {
        graphics.pose().scale(scale, scale);
    }

    /** Draws the texture's region {@code u0, v0} to {@code u1, v1} (fractions of it) into {@code x0..x1, y0..y1}. */
    static void texture(GuiGraphicsExtractor graphics, Identifier texture, int x0, int y0, int x1, int y1, float u0,
                        float v0, float u1, float v1) {
        graphics.blit(texture, x0, y0, x1, y1, u0, u1, v0, v1);
    }

    static void vanillaText(GuiGraphicsExtractor graphics, String text, int x, int y, float scale) {
        push(graphics);
        scale(graphics, scale);
        graphics.text(Minecraft.getInstance().font, text, x, y, -1);
        pop(graphics);
    }

    static void icon(GuiGraphicsExtractor graphics, Icon icon, int x, int y, float scale) {
    //#endif
        push(graphics);
        scale(graphics, scale);
        translate(graphics, x, y);
        if (icon instanceof Icon.Item item) {
            if (item.large) {
                translate(graphics, 0, -4);
            } else {
                scale(graphics, 0.5F);
            }
            //#if <=1.21.1
            graphics.renderItem(item.stack, 0, 0);
            //#else
            graphics.item(item.stack, 0, 0);
            //#endif
        } else if (icon instanceof Icon.Texture picture && picture.texture != null) {
            texture(graphics, picture.texture, picture.offsetX, picture.offsetY,
                    picture.offsetX + picture.displayWidth, picture.offsetY + picture.displayHeight, picture.u0,
                    picture.v0, picture.u1, picture.v1);
        }
        pop(graphics);
    }
}

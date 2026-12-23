package gtnhqol.ingameinfo.hud;

import gtnhqol.ingameinfo.Compat;
//#if <=1.21.1
import net.minecraft.resources.ResourceLocation;
//#else
import net.minecraft.resources.Identifier;
//#endif
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** A picture in a line of text (InGame Info XML, client/gui/InfoItem.java and InfoIcon.java). */
public abstract class Icon {

    /** What was asked for, so a picture is only set up again when it changes. */
    public String id = "";
    /** Offset from the start of the line, in HUD units. */
    int x;

    /** The width the text leaves free for the picture. */
    public abstract int width();

    public static final class Item extends Icon {
        ItemStack stack;
        final boolean large;

        public Item(ItemStack stack, boolean large) {
            this.stack = stack;
            this.large = large;
        }

        public void stack(ItemStack newStack) {
            this.stack = newStack;
        }

        @Override
        public int width() {
            return large ? 16 : 8;
        }
    }

    /** A region of a texture, shown in a rectangle; 8x8 showing the whole texture unless set otherwise. */
    public static final class Texture extends Icon {
        int offsetX;
        int offsetY;
        int displayWidth = 8;
        int displayHeight = 8;
        float u0;
        float v0;
        float u1 = 1;
        float v1 = 1;
        @Nullable
        //#if <=1.21.1
        ResourceLocation texture;
        //#else
        Identifier texture;
        //#endif

        public void display(int x, int y, int width, int height) {
            offsetX = x;
            offsetY = y;
            displayWidth = width;
            displayHeight = height;
        }

        public void region(int u, int v, int width, int height, int textureWidth, int textureHeight) {
            u0 = (float) u / textureWidth;
            v0 = (float) v / textureHeight;
            u1 = (float) (u + width) / textureWidth;
            v1 = (float) (v + height) / textureHeight;
        }

        /** Takes "namespace:path"; 1.7.10's textures/items/ and textures/blocks/ are found at their new names. */
        public void setTexture(String path) {
            texture = Draw.location(Compat.packName(path).replace("textures/items/", "textures/item/")
                    .replace("textures/blocks/", "textures/block/"));
        }

        @Override
        public int width() {
            return displayWidth;
        }
    }
}

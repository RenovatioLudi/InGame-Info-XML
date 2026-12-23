package gtnhqol.ingameinfo.tag;

import gtnhqol.ingameinfo.Compat;
import gtnhqol.ingameinfo.hud.Icon;
import gtnhqol.ingameinfo.hud.Line;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The held item and the armour (InGame Info XML, tag/TagPlayerEquipment.java). */
final class EquipmentTags {

    private static final String[] TYPES = {"equipped", "helmet", "chestplate", "leggings", "boots"};
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private EquipmentTags() {
    }

    static void register() {
        for (int i = 0; i < TYPES.length; i++) {
            String type = TYPES[i];
            EquipmentSlot slot = SLOTS[i];
            add(type + "name", slot, stack -> {
                if (stack.isEmpty()) return "";
                String arrows = stack.is(Items.BOW)
                        ? " (" + Compat.count(Tag.player, Items.ARROW, -1) + ")" : "";
                return stack.getHoverName().getString() + arrows;
            });
            add(type + "uniquename", slot,
                    stack -> stack.isEmpty() ? "" : String.valueOf(BuiltInRegistries.ITEM.getKey(stack.getItem())));
            add(type + "damage", slot,
                    stack -> String.valueOf(stack.isDamageableItem() ? stack.getDamageValue() : 0));
            add(type + "maxdamage", slot,
                    stack -> String.valueOf(stack.isDamageableItem() ? stack.getMaxDamage() + 1 : 0));
            add(type + "damageleft", slot, stack -> String.valueOf(
                    stack.isDamageableItem() ? stack.getMaxDamage() + 1 - stack.getDamageValue() : 0));
            add(type + "itemmeta", slot, stack -> stack.isEmpty() ? ""
                    : String.valueOf(stack.isDamageableItem() ? stack.getDamageValue() : 0));
            add(type + "itemid", slot,
                    stack -> stack.isEmpty() ? "0" : String.valueOf(BuiltInRegistries.ITEM.getId(stack.getItem())));
            add(type + "quantity", slot, stack -> String.valueOf(stack.isEmpty() ? 0
                    : Compat.count(Tag.player, stack.getItem(),
                            stack.isDamageableItem() ? stack.getDamageValue() : -1)));
            icon(type + "icon", slot, false);
            icon(type + "largeicon", slot, true);
        }
    }

    private static ItemStack stack(EquipmentSlot slot) {
        return Tag.player.getItemBySlot(slot);
    }

    private static void add(String name, EquipmentSlot slot, Function<ItemStack, String> value) {
        Tag.add("playerequipment", name, () -> value.apply(stack(slot)));
    }

    private static void icon(String name, EquipmentSlot slot, boolean large) {
        Tag.picture("playerequipment", name, line -> place(line, name, stack(slot), large));
    }

    private static String place(Line line, String name, ItemStack stack, boolean large) {
        if (stack.isEmpty()) {
            line.detach(name);
            return "";
        }
        Icon icon = line.icon(name);
        if (icon instanceof Icon.Item item) {
            item.stack(stack);
        } else {
            icon = new Icon.Item(stack, large);
            line.attach(name, icon);
        }
        return line.place(name, icon);
    }
}

package gtnhqol.ingameinfo.tag;

import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.jetbrains.annotations.Nullable;

/** The horse under the player (InGame Info XML, tag/TagRiding.java). */
final class RidingTags {

    /** What 1.7.10's single horse entity covered. */
    private static final Set<String> HORSES = Set.of("minecraft:horse", "minecraft:donkey", "minecraft:mule",
            "minecraft:skeleton_horse", "minecraft:zombie_horse");
    private static final int TICKS = 20;
    /** Blocks per second for one point of the movement speed attribute, divided by 20. */
    private static final double CONSTANT = 2.15858575199013618;

    private RidingTags() {
    }

    static void register() {
        add("ridinghorse", () -> String.valueOf(horse() != null));
        add("horsehealth", () -> {
            LivingEntity horse = horse();
            return horse == null ? "-1" : String.valueOf(horse.getHealth());
        });
        add("horsemaxhealth", () -> {
            LivingEntity horse = horse();
            return horse == null ? "-1" : String.valueOf(horse.getMaxHealth());
        });
        add("horsespeed", () -> {
            LivingEntity horse = horse();
            return horse == null ? "-1" : String.format(Locale.ENGLISH, "%.3f",
                    TICKS * CONSTANT * horse.getAttributeValue(Attributes.MOVEMENT_SPEED));
        });
        add("horsejumpstrength", () -> {
            LivingEntity horse = horse();
            return horse == null ? "-1" : String.format(Locale.ENGLISH, "%.3f",
                    jumpHeight(horse.getAttributeValue(Attributes.JUMP_STRENGTH)));
        }, "horsejumpstr");
    }

    private static void add(String name, Supplier<String> value, String... aliases) {
        Tag.add("riding", name, value, aliases);
    }

    @Nullable
    private static LivingEntity horse() {
        Entity vehicle = Tag.player.getVehicle();
        return vehicle instanceof LivingEntity living
                && HORSES.contains(String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType())))
                ? living : null;
    }

    private static double jumpHeight(double strength) {
        double height = 0;
        double velocity = strength;
        while (velocity > 0) {
            height += velocity;
            velocity -= 0.08;
            velocity *= 0.98;
        }
        return height;
    }
}

package gtnhqol.ingameinfo.tag;

import gtnhqol.ingameinfo.hud.Icon;
import gtnhqol.ingameinfo.hud.Line;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;

/** The active effects, ordered by id (InGame Info XML, tag/TagPlayerPotion.java). */
final class PotionTags {

    private static final int COUNT = 32;
    private static List<MobEffectInstance> effects;

    private PotionTags() {
    }

    static void register() {
        Tag.indexed("playerpotion", "potioneffect", COUNT, i -> () -> {
            MobEffectInstance effect = effect(i);
            if (effect == null) return "";
            String name = type(effect).getDisplayName().getString();
            return name + switch (effect.getAmplifier()) {
                case 1 -> " II";
                case 2 -> " III";
                case 3 -> " IV";
                default -> "";
            };
        });
        Tag.indexed("playerpotion", "potionduration", COUNT, i -> () -> {
            MobEffectInstance effect = effect(i);
            return effect == null ? "0:00" : duration(effect);
        });
        Tag.indexed("playerpotion", "potiondurationticks", COUNT, i -> () -> {
            MobEffectInstance effect = effect(i);
            if (effect == null) return "0";
            // 1.7.10 had no endless effects, only very long ones, so templates test for a number above zero
            return String.valueOf(effect.isInfiniteDuration() ? Integer.MAX_VALUE : effect.getDuration());
        });
        Tag.indexed("playerpotion", "potionnegative", COUNT, i -> () -> {
            MobEffectInstance effect = effect(i);
            return String.valueOf(effect != null && type(effect).getCategory() == MobEffectCategory.HARMFUL);
        });
        Tag.indexedPicture("playerpotion", "potionicon", COUNT, i -> line -> icon(line, "potionicon" + i, i, false));
        Tag.indexedPicture("playerpotion", "potionlargeicon", COUNT,
                i -> line -> icon(line, "potionlargeicon" + i, i, true));
    }

    private static MobEffect type(MobEffectInstance effect) {
        //#if <=1.20.1
        return effect.getEffect();
        //#else
        return effect.getEffect().value();
        //#endif
    }

    private static MobEffectInstance effect(int index) {
        if (effects == null) {
            effects = new ArrayList<>(Tag.player.getActiveEffects());
            effects.sort(Comparator.comparingInt(e -> BuiltInRegistries.MOB_EFFECT.getId(type(e))));
        }
        return index < effects.size() ? effects.get(index) : null;
    }

    /** "m:ss", "h:mm:ss" from an hour on (GTNH's Hodgepodge), "**:**" for an endless one. */
    private static String duration(MobEffectInstance effect) {
        if (effect.isInfiniteDuration()) return "**:**";
        int seconds = effect.getDuration() / 20;
        if (seconds >= 3600) {
            return String.format(Locale.ENGLISH, "%d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
        }
        return String.format(Locale.ENGLISH, "%d:%02d", seconds / 60, seconds % 60);
    }

    /** 1.7.10 has no picture for these, so GTNH draws nothing for them (tag/TagPlayerPotion.java:163). */
    private static final Set<String> NO_ICON =
            Set.of("minecraft:instant_health", "minecraft:instant_damage", "minecraft:saturation");

    /** The effect's own 18x18 picture, drawn at 9x9 or 18x18. */
    private static String icon(Line line, String name, int index, boolean large) {
        MobEffectInstance effect = effect(index);
        if (effect == null) return "";
        String id = String.valueOf(BuiltInRegistries.MOB_EFFECT.getKey(type(effect)));
        if (NO_ICON.contains(id)) return "";
        Icon icon = line.icon(name);
        if (!(icon instanceof Icon.Texture)) {
            icon = new Icon.Texture();
            line.attach(name, icon);
        }
        Icon.Texture texture = (Icon.Texture) icon;
        if (!texture.id.equals(id)) {
            texture.id = id;
            if (large) {
                texture.display(1, -5, 18, 18);
            } else {
                texture.display(1, -1, 9, 9);
            }
            int colon = id.indexOf(':');
            texture.setTexture(id.substring(0, colon) + ":textures/mob_effect/" + id.substring(colon + 1) + ".png");
        }
        return line.place(name, texture);
    }

    static void release() {
        effects = null;
    }
}

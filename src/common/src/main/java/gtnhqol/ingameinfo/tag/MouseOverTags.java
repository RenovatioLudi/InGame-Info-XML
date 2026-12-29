package gtnhqol.ingameinfo.tag;

import gtnhqol.ingameinfo.Compat;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/** What the crosshair points at (InGame Info XML, tag/TagMouseOver.java). */
final class MouseOverTags {

    private MouseOverTags() {
    }

    static void register() {
        add("mouseovername", () -> {
            Entity entity = entity();
            if (entity != null) return Compat.legacy(entity.getDisplayName());
            BlockPos pos = block();
            if (pos == null) return "";
            BlockState state = Tag.level.getBlockState(pos);
            ItemStack pick = Compat.pickBlock(Tag.level, pos, state);
            return pick.isEmpty() ? state.getBlock().getName().getString() : pick.getHoverName().getString();
        });
        add("mouseoveruniquename", () -> {
            Entity entity = entity();
            if (entity != null) {
                String name = String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
                // 1.7.10 had no registry name for a player or for a part of the dragon, so GTNH shows nothing.
                boolean part = name.equals("minecraft:ender_dragon") && !(entity instanceof LivingEntity);
                return entity instanceof Player || part ? "" : name;
            }
            BlockPos pos = block();
            return pos == null ? "" : String.valueOf(BuiltInRegistries.BLOCK.getKey(state(pos).getBlock()));
        });
        add("mouseoverid", () -> {
            Entity entity = entity();
            if (entity != null) return String.valueOf(entity.getId());
            BlockPos pos = block();
            return pos == null ? "0" : String.valueOf(BuiltInRegistries.BLOCK.getId(state(pos).getBlock()));
        });
        // Blocks have no metadata since 1.13.
        add("mouseovermetadata", () -> "0");
        add("mouseoverpowerweak", () -> {
            BlockPos pos = block();
            if (pos == null) return "-1";
            int power = -1;
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                power = Math.max(power, state(next).getSignal(Tag.level, next, side));
                if (power >= 15) break;
            }
            return String.valueOf(power);
        });
        add("mouseoverpowerstrong", () -> {
            BlockPos pos = block();
            if (pos == null) return "-1";
            int power = -1;
            for (Direction side : Direction.values()) {
                power = Math.max(power, state(pos).getDirectSignal(Tag.level, pos, side));
                if (power >= 15) break;
            }
            return String.valueOf(power);
        });
        add("mouseoverpowerinput", () -> {
            BlockPos pos = block();
            return pos == null ? "-1" : String.valueOf(Tag.level.getDirectSignalTo(pos));
        });
    }

    private static void add(String name, Supplier<String> value) {
        Tag.add("mouseover", name, value);
    }

    private static BlockState state(BlockPos pos) {
        return Tag.level.getBlockState(pos);
    }

    @Nullable
    private static Entity entity() {
        return Tag.mc.hitResult instanceof EntityHitResult hit ? hit.getEntity() : null;
    }

    @Nullable
    private static BlockPos block() {
        return Tag.mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                ? hit.getBlockPos() : null;
    }
}

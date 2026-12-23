package gtnhqol.ingameinfo.tag;

import gtnhqol.ingameinfo.Compat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.world.entity.player.Player;

/** The other players, nearest first, leaving out sneaking ones (InGame Info XML, tag/TagNearbyPlayer.java). */
final class NearbyPlayerTags {

    private static final int COUNT = 16;
    private static List<Player> nearby;

    private NearbyPlayerTags() {
    }

    static void register() {
        Tag.indexed("nearbyplayer", "nearbyplayername", COUNT, i -> () -> {
            List<Player> players = players();
            return i < players.size() ? Compat.legacy(players.get(i).getDisplayName()) : "";
        });
        Tag.indexed("nearbyplayer", "nearbyplayerdistance", COUNT, i -> () -> {
            List<Player> players = players();
            return i < players.size() ? String.format(Locale.ENGLISH, "%.2f", Math.sqrt(distanceSqr(players.get(i))))
                    : "-1";
        });
    }

    private static List<Player> players() {
        if (nearby == null) {
            nearby = new ArrayList<>();
            for (Player other : Tag.level.players()) {
                if (other != Tag.player && !other.isShiftKeyDown()) nearby.add(other);
            }
            nearby.sort(Comparator.comparingDouble(NearbyPlayerTags::distanceSqr));
        }
        return nearby;
    }

    /** From your eyes to their feet: 1.7.10 kept your own position at eye height and everyone else's at the feet. */
    private static double distanceSqr(Player other) {
        return other.position().distanceToSqr(Tag.player.position().add(0, 1.62, 0));
    }

    static void release() {
        nearby = null;
    }
}

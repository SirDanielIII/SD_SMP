package ca.sirdanieliii.SD_SMP;

import ca.sirdanieliii.SD_SMP.coords.CoordActions;
import ca.sirdanieliii.SD_SMP.coords.CoordTracker;
import ca.sirdanieliii.SD_SMP.coords.TeleportHistory;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Shared online player state. Commands and events access it on the server thread. */
public final class PlayerCache {
    private static final Map<UUID, PlayerCache> players = new HashMap<>();
    private final TeleportHistory history = new TeleportHistory();
    private final CoordTracker tracker = new CoordTracker();
    private final CoordActions coordActions = new CoordActions();

    private PlayerCache() {}

    public static PlayerCache get(Player player) {
        return players.computeIfAbsent(player.getUniqueId(), id -> new PlayerCache());
    }

    public static void remove(Player player) {
        PlayerCache cache = players.remove(player.getUniqueId());
        if (cache != null) cache.tracker.stop();
    }

    public static void clear() {
        for (PlayerCache cache : players.values()) cache.tracker.stop();
        players.clear();
    }

    public TeleportHistory getTeleportHistory() {
        return history;
    }

    public CoordTracker getTracker() {
        return tracker;
    }

    public CoordActions getCoordActions() {
        return coordActions;
    }
}

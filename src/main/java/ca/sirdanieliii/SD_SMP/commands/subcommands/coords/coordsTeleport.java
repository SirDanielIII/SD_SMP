package ca.sirdanieliii.SD_SMP.commands.subcommands.coords;

import net.md_5.bungee.api.chat.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.errorMessage;

public final class coordsTeleport {
    // Only accept locations actually shown to this player. Never retain a Player or World here.
    private static final Map<UUID, Map<UUID, Destination>> clicks = new HashMap<>();
    private static final int MAX_CLICKS = 256;

    private record Destination(UUID world, int x, int y, int z) {}

    public static ClickEvent createClick(Player viewer, UUID world, int x, int y, int z) {
        Map<UUID, Destination> recent = clicks.computeIfAbsent(viewer.getUniqueId(), id -> new LinkedHashMap<>());
        if (recent.size() >= MAX_CLICKS) recent.remove(recent.keySet().iterator().next());
        UUID token = UUID.randomUUID();
        recent.put(token, new Destination(world, x, y, z));
        return new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/coords teleport " + token);
    }

    public static void clearClicks(Player player) {
        clicks.remove(player.getUniqueId());
    }

    public static void perform(Player player, String[] args) {
        if (!player.hasPermission("sd_smp.coords.teleport")) {
            player.sendMessage(errorMessage("permission"));
            return;
        }
        Destination target = null;
        if (args.length == 2) {
            try {
                target = clicks.getOrDefault(player.getUniqueId(), Map.of()).get(UUID.fromString(args[1]));
            } catch (IllegalArgumentException ignored) {
                // Invalid or expired chat link.
            }
        }
        if (target == null) {
            player.sendMessage(errorMessage("coords_expired"));
            return;
        }
        World world = Bukkit.getWorld(target.world());
        if (world == null) {
            player.sendMessage(errorMessage("invalid_world"));
            return;
        }
        Location from = player.getLocation();
        Location destination = new Location(world, target.x() + 0.5, target.y(), target.z() + 0.5, from.getYaw(), from.getPitch());
        if (target.y() < world.getMinHeight() || target.y() >= world.getMaxHeight()
                || !world.getWorldBorder().isInside(destination) || !player.teleport(destination)) {
            player.sendMessage(errorMessage("coords_teleport_failed"));
        }
    }
}

package ca.sirdanieliii.SD_SMP.coords;

import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigPlayer;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.errorMessage;

/** Personal list links. Never interpret a saved name as a command or retain a loaded world. */
public final class CoordActions {
    private static final int MAX_LINKS = 256;
    private final Map<String, CoordLocation> links = new LinkedHashMap<>();
    private PendingDelete pending;

    private record PendingDelete(String id, CoordLocation target, long created) {}

    public String createLink(Coord coord) {
        if (links.size() >= MAX_LINKS) links.remove(links.keySet().iterator().next());
        String id = UUID.randomUUID().toString();
        links.put(id, coord.getDestination());
        return id;
    }

    public void invalidate(Coord coord) {
        UUID world = coord.getWorld().getUID();
        String name = coord.getName();
        links.values().removeIf(target -> target.worldId().equals(world) && target.name().equals(name));
        if (pending != null && pending.target().worldId().equals(world) && pending.target().name().equals(name)) {
            pending = null;
        }
    }

    public String requestDelete(Coord coord) {
        pending = new PendingDelete(UUID.randomUUID().toString(), coord.getDestination(), System.nanoTime());
        return pending.id();
    }

    @Nullable
    public CoordLocation consumeDelete(String id) {
        if (pending == null || !pending.id().equals(id)) return null;
        PendingDelete request = pending;
        pending = null;
        return System.nanoTime() - request.created() < TimeUnit.MINUTES.toNanos(1) ? request.target() : null;
    }

    @Nullable
    public Coord resolve(Player player, ConfigPlayer config, String id) {
        return resolve(player, config, links.get(id));
    }

    @Nullable
    public static Coord resolve(Player player, ConfigPlayer config, @Nullable CoordLocation target) {
        if (target != null) {
            World world = Bukkit.getWorld(target.worldId());
            if (world != null) {
                List<Coord> matches = CoordsUtility.retrieveCoords(config, player, world, null, target.name());
                if (!matches.isEmpty() && target.samePosition(matches.get(0).getDestination())) return matches.get(0);
            }
        }
        player.sendMessage(errorMessage("coords_action_expired"));
        return null;
    }

    public static TextComponent button(String label, ChatColor colour, String hint, ClickEvent.Action action, String command) {
        TextComponent button = new TextComponent("[" + label + "]");
        button.setColor(colour);
        button.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(hint)));
        button.setClickEvent(new ClickEvent(action, command));
        return button;
    }
}

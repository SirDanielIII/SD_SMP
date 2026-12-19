package ca.sirdanieliii.SD_SMP.commands.subcommands.coords;

import ca.sirdanieliii.SD_SMP.PlayerCache;
import ca.sirdanieliii.SD_SMP.commands.SubCommand;
import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import ca.sirdanieliii.SD_SMP.coords.CoordLocation;
import ca.sirdanieliii.SD_SMP.coords.CoordsUtility;
import ca.sirdanieliii.SD_SMP.coords.TeleportHistory;
import ca.sirdanieliii.SD_SMP.coords.TeleportHistory.Visit;
import ca.sirdanieliii.SD_SMP.utilities.ChatPaginator;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.errorMessage;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClrComponent;

public final class coordsTeleport extends SubCommand {
    @Override
    public String getName() {
        return "teleport";
    }

    @Override
    public String getCmdGroup() {
        return "coords";
    }

    @Override
    public String getDescription() {
        return "Shows your clickable teleport history or moves back or forward through it";
    }

    @Override
    public String getSyntax() {
        return ConfigManager.generalMsgs.get("coords_teleport");
    }

    public static ClickEvent createClick(Player viewer, CoordLocation target) {
        UUID id = PlayerCache.get(viewer).getTeleportHistory().createClick(target);
        return new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/coords teleport " + id);
    }

    @Override
    public boolean perform(Player player, String[] args) {
        if (!player.hasPermission("sd_smp.coords.teleport")) {
            player.sendMessage(errorMessage("permission"));
            return false;
        }
        if (args.length > 2) {
            player.sendMessage(errorMessage("coords_teleport"));
            return false;
        }
        TeleportHistory history = PlayerCache.get(player).getTeleportHistory();
        if (args.length == 1 || args[1].matches("[+-]?[0-9]+")) {
            try {
                return displayHistory(player, history, args.length == 1 ? 1 : Integer.parseInt(args[1]));
            } catch (NumberFormatException e) {
                player.sendMessage(errorMessage("invalid_page_number"));
                return false;
            }
        }

        Visit visit;
        CoordLocation target;
        if (args[1].equalsIgnoreCase("back") || args[1].equalsIgnoreCase("forward")) {
            boolean back = args[1].equalsIgnoreCase("back");
            visit = history.relative(back ? -1 : 1);
            if (visit == null) {
                player.sendMessage(errorMessage(back ? "coords_history_back" : "coords_history_forward"));
                return false;
            }
            target = visit.location();
        } else {
            // Resolve only personal links. A stale link must never point at a newer visit.
            try {
                UUID token = UUID.fromString(args[1]);
                visit = history.find(token);
                target = visit == null ? history.getClick(token) : visit.location();
            } catch (IllegalArgumentException e) {
                player.sendMessage(errorMessage("coords_expired"));
                return false;
            }
            if (target == null) {
                player.sendMessage(errorMessage("coords_expired"));
                return false;
            }
        }

        World world = Bukkit.getWorld(target.worldId());
        if (world == null) {
            player.sendMessage(errorMessage("invalid_world"));
            return false;
        }
        Location from = player.getLocation();
        Location destination = new Location(world, target.x(), target.y(), target.z(),
                visit == null ? from.getYaw() : target.yaw(), visit == null ? from.getPitch() : target.pitch());
        if (target.y() < world.getMinHeight() || target.y() >= world.getMaxHeight()
                || !world.getWorldBorder().isInside(destination) || !player.teleport(destination)) {
            player.sendMessage(errorMessage("coords_teleport_failed"));
            return false;
        }
        if (visit == null) {
            history.record(CoordLocation.at("Departure", from), CoordLocation.at(target.name(), player.getLocation()));
        } else {
            history.select(visit);
        }
        return true;
    }

    private boolean displayHistory(Player player, TeleportHistory history, int page) {
        List<Visit> visits = new ArrayList<>(history.getVisits());
        if (visits.isEmpty()) {
            player.sendMessage(errorMessage("coords_history_empty"));
            return false;
        }
        Collections.reverse(visits);
        ChatPaginator paginator = new ChatPaginator(translateMsgClrComponent("&6&LTELEPORT HISTORY"), visits,
                page, ChatColor.WHITE, visit -> {
            TextComponent line = translateMsgClrComponent(visit == history.relative(0) ? "&E▶ " : "&7• ");
            line.addExtra(visit.location().getComponent());
            line.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text("Click to teleport")));
            line.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/coords teleport " + visit.id()));
            return line;
        });
        paginator.configureFooter("<<< ", " >>>", "/coords teleport " + (page - 1), "/coords teleport " + (page + 1),
                ChatColor.GOLD, ChatColor.GRAY, ChatColor.WHITE);
        paginator.sendPaginatedMessage(player);
        return true;
    }

    @Override
    public List<String> getSubcommandArgs(Player player, String[] args) {
        if (args.length != 2) return List.of();
        TeleportHistory history = PlayerCache.get(player).getTeleportHistory();
        List<String> suggestions = new ArrayList<>();
        if (history.relative(-1) != null) suggestions.add("back");
        if (history.relative(1) != null) suggestions.add("forward");
        return CoordsUtility.filterSuggestions(suggestions, args);
    }
}

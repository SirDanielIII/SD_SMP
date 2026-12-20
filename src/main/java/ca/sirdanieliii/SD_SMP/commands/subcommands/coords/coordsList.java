package ca.sirdanieliii.SD_SMP.commands.subcommands.coords;

import ca.sirdanieliii.SD_SMP.PlayerCache;
import ca.sirdanieliii.SD_SMP.commands.SubCommand;
import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigPlayer;
import ca.sirdanieliii.SD_SMP.coords.Coord;
import ca.sirdanieliii.SD_SMP.coords.CoordsUtility;
import ca.sirdanieliii.SD_SMP.coords.Dimension;
import ca.sirdanieliii.SD_SMP.utilities.ChatPaginator;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.List;

import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.errorMessage;
import static ca.sirdanieliii.SD_SMP.coords.CoordActions.button;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClrComponent;

public class coordsList extends SubCommand {
    @Override
    public String getName() {
        return "list";
    }

    @Override
    public String getCmdGroup() {
        return "coords";
    }

    @Override
    public String getDescription() {
        return "Lists saved coordinates alphabetically, current world first for matching names";
    }

    @Override
    public String getSyntax() {
        return ConfigManager.generalMsgs.get("coords_list");
    }

    @Override
    public boolean perform(Player player, String[] args) {
        if (!player.hasPermission("sd_smp.coords.list")) {
            player.sendMessage(errorMessage("permission"));
            return false;
        }

        if (args.length < 2 || args.length > 5) {
            player.sendMessage(errorMessage("coords_list"));
            return false;
        }

        // Strip the optional page and --SHOWALL before resolving the world.
        int length = args.length;
        int page = 1;
        if (length > 2 && (args[length - 1].matches("[+-]?[0-9]+") || length == 5)) {
            try {
                page = Integer.parseInt(args[--length]);
            } catch (NumberFormatException e) {
                page = 0;
            }
            if (page < 1) {
                player.sendMessage(errorMessage("invalid_page_number"));
                return false;
            }
        }
        String pageCommand = "/coords " + String.join(" ", Arrays.copyOf(args, length)) + " ";
        boolean showAll = length > 2 && args[length - 1].equalsIgnoreCase("--SHOWALL");
        if (showAll) length--;

        Dimension dimension = null;
        World world = null;
        if (length >= 3) {
            dimension = Dimension.getDimensionEnum(args[2]);
            if (dimension == null) {
                player.sendMessage(errorMessage("invalid_dimension"));
                return false;
            }
            if (!showAll) {
                world = CoordsUtility.resolveWorld(player, dimension, length == 4 ? args[3] : null);
                if (world == null) return false;
            }
        }

        String name = args[1].equalsIgnoreCase("all") ? null : args[1];
        List<Coord> coords = CoordsUtility.retrieveCoords(new ConfigPlayer(player), player, world, dimension, name);
        if (coords.isEmpty()) {
            if (name != null) player.sendMessage(errorMessage("no_saved_coords_3").replace("{name}", name));
            else if (world != null) player.sendMessage(errorMessage("no_saved_coords_2").replace("{world}", world.getName()));
            else player.sendMessage(errorMessage("no_saved_coords_1"));
            return false;
        }
        if (name != null && coords.size() == 1 && page == 1) {
            player.spigot().sendMessage(listEntry(player, coords.get(0)));
            return true;
        }

        ChatPaginator paginator = new ChatPaginator(translateMsgClrComponent("&6&LCOORDS LIST"), coords,
                page, ChatColor.WHITE, coord -> listEntry(player, coord));
        paginator.configureFooter("<<< ", " >>>", pageCommand + (page - 1), pageCommand + (page + 1),
                ChatColor.GOLD, ChatColor.GRAY, ChatColor.WHITE);
        paginator.sendPaginatedMessage(player);
        return true;
    }

    private TextComponent listEntry(Player player, Coord coord) {
        TextComponent line = coord.getListComponent(player);
        boolean track = player.hasPermission("sd_smp.coords.track") && player.getWorld().equals(coord.getWorld());
        boolean share = player.hasPermission("sd_smp.coords.send");
        boolean delete = player.hasPermission("sd_smp.coords.clear");
        if (!track && !share && !delete) return line;

        String shareCommand = "/coords send " + coord.getName() + " " + coord.getDimension() + " "
                + CoordsUtility.worldArgument(coord.getWorld()) + " -- ";
        // Legacy names can contain spaces or command keywords. Also leave room for recipients.
        boolean shareByLink = share && (CoordsUtility.isReservedName(coord.getName())
                || coord.getName().codePoints().anyMatch(Character::isWhitespace) || shareCommand.length() > 220);
        String id = track || delete || shareByLink ? PlayerCache.get(player).getCoordActions().createLink(coord) : null;
        if (track) {
            line.addExtra(" ");
            line.addExtra(button("Track", ChatColor.GREEN, "Follow a particle trail to this coordinate",
                    ClickEvent.Action.RUN_COMMAND, "/coords track --link " + id));
        }
        if (share) {
            line.addExtra(" ");
            line.addExtra(button("Share", ChatColor.YELLOW, "Add player names in chat, then press Enter",
                    ClickEvent.Action.SUGGEST_COMMAND, shareByLink ? "/coords send --link " + id + " " : shareCommand));
        }
        if (delete) {
            line.addExtra(" ");
            line.addExtra(button("Delete", ChatColor.RED, "Review this coordinate before deleting it",
                    ClickEvent.Action.RUN_COMMAND, "/coords clear --link " + id));
        }
        return line;
    }

    @Override
    public List<String> getSubcommandArgs(Player player, String[] args) {
        List<String> suggestions = CoordsUtility.savedSuggestions(new ConfigPlayer(player), player, args);
        return CoordsUtility.filterSuggestions(suggestions, args);
    }
}

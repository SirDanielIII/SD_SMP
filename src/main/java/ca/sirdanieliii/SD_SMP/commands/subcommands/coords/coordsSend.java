package ca.sirdanieliii.SD_SMP.commands.subcommands.coords;

import ca.sirdanieliii.SD_SMP.PlayerCache;
import ca.sirdanieliii.SD_SMP.commands.SubCommand;
import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigPlayer;
import ca.sirdanieliii.SD_SMP.coords.Coord;
import ca.sirdanieliii.SD_SMP.coords.CoordsUtility;
import ca.sirdanieliii.SD_SMP.coords.Dimension;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.*;

import static ca.sirdanieliii.SD_SMP.commands.CommandManager.cmdHeader;
import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.errorMessage;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClr;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClrComponent;

public class coordsSend extends SubCommand {
    @Override
    public String getName() {
        return "send";
    }

    @Override
    public String getCmdGroup() {
        return "coords";
    }

    @Override
    public String getDescription() {
        return "Sends a saved coordinate or your current location to other player(s)";
    }

    @Override
    public String getSyntax() {
        return ConfigManager.generalMsgs.get("coords_send");
    }

    @Override
    public boolean perform(Player player, String[] args) {
        if (!player.hasPermission("sd_smp.coords.send")) {
            player.sendMessage(errorMessage("permission"));
            return false;
        }

        if (args.length < 3) {
            player.sendMessage(errorMessage(args.length == 1 ? "coords_send" : "missing_players"));
            return false;
        }

        if (args[1].equalsIgnoreCase("--link")) {
            if (args.length == 3) {
                player.sendMessage(errorMessage("missing_players"));
                return false;
            }
            Coord coord = PlayerCache.get(player).getCoordActions().resolve(player, new ConfigPlayer(player), args[2]);
            return coord != null && sendCoords(player, coord, args, 3);
        }

        boolean here = args[1].equalsIgnoreCase("here");
        int start = 2;
        World world = null;
        Dimension dimension = Dimension.getDimensionEnum(args[2]);
        if (!here && dimension != null) {
            start++;
            String worldName = null;
            if (start < args.length && !args[start].equals("--")) {
                // Do not fall back to sharing the main world's location when a world was mistyped.
                boolean unknownBeforePlayers = start + 1 < args.length && Bukkit.getPlayerExact(args[start]) == null;
                boolean beforeSeparator = start + 1 < args.length && args[start + 1].equals("--");
                if (beforeSeparator || unknownBeforePlayers || CoordsUtility.findWorld(args[start]) != null) worldName = args[start++];
            }
            world = CoordsUtility.resolveWorld(player, dimension, worldName);
            if (world == null) return false;
        }
        // A separator allows recipients named like dimensions or worlds.
        if (start < args.length && args[start].equals("--")) start++;
        if (start == args.length) {
            player.sendMessage(errorMessage("missing_players"));
            return false;
        }
        if (here) return sendCoords(player, new Coord(player, "here"), args, start);

        List<Coord> matches = CoordsUtility.retrieveCoords(new ConfigPlayer(player), player, world, null, args[1]);
        if (matches.isEmpty()) {
            player.sendMessage(errorMessage("invalid_coords_1"));
            return false;
        }
        if (matches.size() > 1) {
            CoordsUtility.chooseWorld(player, matches, "send", " -- " + String.join(" ", Arrays.copyOfRange(args, start, args.length)));
            return false;
        }
        return sendCoords(player, matches.get(0), args, start);
    }

    private boolean sendCoords(Player player, Coord coord, String[] args, int start) {
        Set<String> seen = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        List<String> sent = new ArrayList<>();
        List<String> offline = new ArrayList<>();
        boolean self = false;
        for (int i = start; i < args.length; i++) {
            if (!seen.add(args[i])) continue;
            Player target = Bukkit.getPlayerExact(args[i]);
            if (target == null || !player.canSee(target)) {
                offline.add(args[i]);
            } else if (target.equals(player)) {
                self = true;
            } else {
                TextComponent message = translateMsgClrComponent("&7" + player.getName() + " whispers to you: ");
                message.addExtra(coord.getListComponent(target));
                target.spigot().sendMessage(message);
                sent.add(target.getName());
            }
        }
        if (!sent.isEmpty()) player.sendMessage(translateMsgClr(cmdHeader("coords") + "&ASent to &B") + summarize(sent));
        if (!offline.isEmpty()) {
            player.sendMessage(errorMessage(offline.size() == 1 ? "player_not_online_1" : "player_not_online_2")
                    .replace("{player}", summarize(offline)));
        }
        if (self) player.sendMessage(errorMessage("sent_to_yourself"));
        return !sent.isEmpty();
    }

    private String summarize(List<String> names) {
        if (names.size() <= 5) return String.join(", ", names);
        return String.join(", ", names.subList(0, 5)) + " and " + (names.size() - 5) + " more";
    }

    @Override
    public List<String> getSubcommandArgs(Player player, String[] args) {
        List<String> suggestions = new ArrayList<>();
        boolean link = args[1].equalsIgnoreCase("--link");
        if (!link && args.length <= 4 && (args.length == 2 || !args[1].equalsIgnoreCase("here"))) {
            suggestions.addAll(CoordsUtility.savedSuggestions(new ConfigPlayer(player), player, args));
        }
        int separator = Arrays.asList(args).indexOf("--");
        int start = link ? 3 : Math.max(2, separator + 1);
        if (args.length > start) {
            List<String> previous = Arrays.asList(args).subList(start, args.length - 1);
            for (Player target : Bukkit.getOnlinePlayers()) {
                if (player.equals(target) || !player.canSee(target)) continue;
                if (previous.stream().noneMatch(target.getName()::equalsIgnoreCase)) suggestions.add(target.getName());
            }
        }
        return CoordsUtility.filterSuggestions(suggestions, args);
    }
}

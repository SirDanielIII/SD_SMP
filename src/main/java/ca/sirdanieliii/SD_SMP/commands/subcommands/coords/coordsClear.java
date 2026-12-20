package ca.sirdanieliii.SD_SMP.commands.subcommands.coords;

import ca.sirdanieliii.SD_SMP.PlayerCache;
import ca.sirdanieliii.SD_SMP.commands.SubCommand;
import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigPlayer;
import ca.sirdanieliii.SD_SMP.coords.Coord;
import ca.sirdanieliii.SD_SMP.coords.CoordActions;
import ca.sirdanieliii.SD_SMP.coords.CoordLocation;
import ca.sirdanieliii.SD_SMP.coords.CoordsUtility;
import ca.sirdanieliii.SD_SMP.coords.Dimension;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;

import static ca.sirdanieliii.SD_SMP.commands.CommandManager.cmdHeader;
import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.errorMessage;
import static ca.sirdanieliii.SD_SMP.coords.CoordActions.button;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClr;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClrComponent;

public class coordsClear extends SubCommand {
    @Override
    public String getName() {
        return "clear";
    }

    @Override
    public String getCmdGroup() {
        return "coords";
    }

    @Override
    public String getDescription() {
        return "Clears saved coordinate(s)";
    }

    @Override
    public String getSyntax() {
        return ConfigManager.generalMsgs.get("coords_clear");
    }

    @Override
    public boolean perform(Player player, String[] args) {
        if (!player.hasPermission("sd_smp.coords.clear")) {
            player.sendMessage(errorMessage("permission"));
            return false;
        }

        if (args.length >= 2 && (args[1].equals("--link") || args[1].equals("--confirm") || args[1].equals("--cancel"))) {
            return handleButton(player, args);
        }

        boolean force = args[args.length - 1].equalsIgnoreCase("--force");
        int length = force ? args.length - 1 : args.length;
        if (length < 2 || length > 4) {
            player.sendMessage(errorMessage("coords_clear"));
            return false;
        }
        boolean all = args[1].equalsIgnoreCase("all");
        World world = null;
        if (length >= 3) {
            world = CoordsUtility.resolveWorld(player, Dimension.getDimensionEnum(args[2]), length == 4 ? args[3] : null);
            if (world == null) return false;
        }

        ConfigPlayer config = new ConfigPlayer(player);
        List<Coord> matches = CoordsUtility.retrieveCoords(config, player, world, null, all ? null : args[1]);
        if (matches.isEmpty()) {
            player.sendMessage(errorMessage(all ? "no_saved_coords_1" : "invalid_coords_1"));
            return false;
        }
        if (!all && matches.size() > 1) {
            CoordsUtility.chooseWorld(player, matches, "clear", "");
            return false;
        }
        if (all && !force) {
            confirmClear(player, world, matches.size());
            return false;
        }

        return clear(player, config, matches, all);
    }

    private boolean handleButton(Player player, String[] args) {
        if (args.length != 3) {
            player.sendMessage(errorMessage("coords_clear"));
            return false;
        }
        CoordActions actions = PlayerCache.get(player).getCoordActions();
        if (args[1].equals("--link")) {
            Coord coord = actions.resolve(player, new ConfigPlayer(player), args[2]);
            if (coord == null) return false;
            confirmDelete(player, coord);
            return true;
        }
        CoordLocation target = actions.consumeDelete(args[2]);
        if (target == null) {
            player.sendMessage(errorMessage("coords_action_expired"));
            return false;
        }
        if (args[1].equals("--cancel")) {
            player.sendMessage(translateMsgClr(cmdHeader("coords") + "&FDeletion cancelled."));
            return true;
        }
        ConfigPlayer config = new ConfigPlayer(player);
        Coord coord = CoordActions.resolve(player, config, target);
        return coord != null && clear(player, config, List.of(coord), false);
    }

    private void confirmDelete(Player player, Coord coord) {
        String id = PlayerCache.get(player).getCoordActions().requestDelete(coord);
        TextComponent prompt = translateMsgClrComponent(cmdHeader("coords") + "&FDelete ");
        prompt.addExtra(coord.getDestination().getComponent());
        prompt.addExtra("? ");
        prompt.addExtra(button("Confirm", ChatColor.RED, "Permanently delete this coordinate. Expires in 60 seconds.",
                ClickEvent.Action.RUN_COMMAND, "/coords clear --confirm " + id));
        prompt.addExtra(" ");
        prompt.addExtra(button("Cancel", ChatColor.GREEN, "Keep this coordinate",
                ClickEvent.Action.RUN_COMMAND, "/coords clear --cancel " + id));
        player.spigot().sendMessage(prompt);
    }

    private boolean clear(Player player, ConfigPlayer config, List<Coord> matches, boolean all) {
        // Only remove coordinates in scope. Leave unloaded worlds and player statistics intact.
        for (Coord coord : matches) config.getConfig().set(coord.getPath(), null);
        if (!config.save()) {
            player.sendMessage(errorMessage("broken_player_config"));
            return false;
        }
        CoordActions actions = PlayerCache.get(player).getCoordActions();
        for (Coord coord : matches) actions.invalidate(coord);
        if (all) {
            player.sendMessage(translateMsgClr(cmdHeader("coords") + "&FCleared " + matches.size() + " saved coordinate(s)."));
        } else {
            Coord coord = matches.get(0);
            TextComponent message = translateMsgClrComponent(cmdHeader("coords") + "&FCleared ");
            message.addExtra(coord.getNameComponent());
            message.addExtra(translateMsgClrComponent("&F from "));
            message.addExtra(CoordsUtility.getWorldComponent(coord.getWorld()));
            player.spigot().sendMessage(message);
        }
        return true;
    }

    private void confirmClear(Player player, World world, int count) {
        String scope = world == null ? "all loaded worlds" : world.getName();
        String arguments = world == null ? "" : " " + Dimension.getDimensionEnum(world.getEnvironment()) + " " + world.getUID();
        TextComponent confirm = translateMsgClrComponent("&E>>> Click to &Cclear all &E" + count + " coordinate(s) from ");
        confirm.addExtra(new TextComponent(scope));
        confirm.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(translateMsgClr("&CThis action is irreversible!"))));
        confirm.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/coords clear all" + arguments + " --force"));
        player.spigot().sendMessage(confirm);
    }

    @Override
    public List<String> getSubcommandArgs(Player player, String[] args) {
        List<String> suggestions = CoordsUtility.savedSuggestions(new ConfigPlayer(player), player, args);
        if (args.length >= 3 && args.length <= 5 && args[1].equalsIgnoreCase("all")
                && !args[args.length - 2].equalsIgnoreCase("--force")) suggestions.add("--force");
        return CoordsUtility.filterSuggestions(suggestions, args);
    }
}

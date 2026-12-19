package ca.sirdanieliii.SD_SMP.commands.subcommands.coords;

import ca.sirdanieliii.SD_SMP.commands.SubCommand;
import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigPlayer;
import ca.sirdanieliii.SD_SMP.coords.Coord;
import ca.sirdanieliii.SD_SMP.coords.CoordsUtility;
import ca.sirdanieliii.SD_SMP.coords.Dimension;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;

import static ca.sirdanieliii.SD_SMP.commands.CommandManager.cmdHeader;
import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.errorMessage;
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

        // Only remove coordinates in scope. Leave unloaded worlds and player statistics intact.
        for (Coord coord : matches) config.getConfig().set(coord.getPath(), null);
        if (!config.save()) {
            player.sendMessage(errorMessage("broken_player_config"));
            return false;
        }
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

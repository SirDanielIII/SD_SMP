package ca.sirdanieliii.SD_SMP.commands.subcommands.coords;

import ca.sirdanieliii.SD_SMP.commands.SubCommand;
import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigPlayer;
import ca.sirdanieliii.SD_SMP.coords.Coord;
import ca.sirdanieliii.SD_SMP.coords.CoordsUtility;
import ca.sirdanieliii.SD_SMP.coords.Dimension;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.errorMessage;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.isValidYMLKey;

public class coordsSet extends SubCommand {
    @Override
    public String getName() {
        return "set";
    }

    @Override
    public String getCmdGroup() {
        return "coords";
    }

    @Override
    public String getDescription() {
        return "Saves a coordinate under the given name";
    }

    @Override
    public String getSyntax() {
        return ConfigManager.generalMsgs.get("coords_set");
    }

    @Override
    public boolean perform(Player player, String[] args) {
        if (!player.hasPermission("sd_smp.coords.set")) {
            player.sendMessage(errorMessage("permission"));
            return false;
        }

        boolean force = args[args.length - 1].equalsIgnoreCase("--force");
        int length = force ? args.length - 1 : args.length;
        if (length < 3) {
            player.sendMessage(errorMessage(length == 2 ? "no_args_to_set_coord" : "coords_set"));
            return false;
        }
        String name = args[1];
        if (!isValidYMLKey(name) || name.codePoints().anyMatch(Character::isWhitespace)) {
            player.sendMessage(errorMessage("special_characters"));
            return false;
        }
        if (CoordsUtility.isReservedName(name)) {
            player.sendMessage(errorMessage("coords_reserved_name"));
            return false;
        }
        boolean here = args[2].equalsIgnoreCase("here");
        if (length > (here ? 3 : 7)) {
            player.sendMessage(errorMessage("too_many_arguments").replace("{cmd_syntax}", getSyntax()));
            return false;
        }
        if (here) return new Coord(player, name).save(new ConfigPlayer(player), force);
        if (length < 5) {
            player.sendMessage(errorMessage("invalid_xyz"));
            return false;
        }

        World world = player.getWorld();
        if (length >= 6) {
            world = CoordsUtility.resolveWorld(player, Dimension.getDimensionEnum(args[5]), length == 7 ? args[6] : null);
            if (world == null) return false;
        }
        try {
            Coord coord = new Coord(player, world, name, args[2], args[3], args[4]);
            return coord.save(new ConfigPlayer(player), force);
        } catch (NumberFormatException | ArithmeticException e) {
            player.sendMessage(errorMessage("invalid_xyz"));
            return false;
        }
    }

    @Override
    public List<String> getSubcommandArgs(Player player, String[] args) {
        List<String> suggestions = new ArrayList<>();
        if (args.length >= 4 && args[2].equalsIgnoreCase("here")) {
            if (args.length == 4) suggestions.add("--force");
        } else if (!args[args.length - 2].equalsIgnoreCase("--force")) {
            switch (args.length) {
                case 2 -> suggestions.add("name");
                case 3 -> suggestions.addAll(List.of("here", "~"));
                case 4, 5 -> suggestions.add("~");
                case 6 -> {
                    for (World world : Bukkit.getWorlds()) {
                        suggestions.add(Dimension.getDimensionEnum(world.getEnvironment()).toString());
                    }
                    suggestions.add("--force");
                }
                case 7 -> {
                    Dimension dimension = Dimension.getDimensionEnum(args[5]);
                    for (World world : Bukkit.getWorlds()) {
                        if (Dimension.getDimensionEnum(world.getEnvironment()) == dimension) {
                            suggestions.add(CoordsUtility.worldArgument(world));
                        }
                    }
                    if (dimension != null && CoordsUtility.getMainWorldID(dimension) != null) suggestions.add("--force");
                }
                case 8 -> suggestions.add("--force");
            }
        }
        return CoordsUtility.filterSuggestions(suggestions, args);
    }
}

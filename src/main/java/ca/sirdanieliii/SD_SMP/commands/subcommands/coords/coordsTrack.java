package ca.sirdanieliii.SD_SMP.commands.subcommands.coords;

import ca.sirdanieliii.SD_SMP.PlayerCache;
import ca.sirdanieliii.SD_SMP.commands.SubCommand;
import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigPlayer;
import ca.sirdanieliii.SD_SMP.coords.Coord;
import ca.sirdanieliii.SD_SMP.coords.CoordTracker;
import ca.sirdanieliii.SD_SMP.coords.CoordsUtility;
import ca.sirdanieliii.SD_SMP.coords.Dimension;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.List;

import static ca.sirdanieliii.SD_SMP.commands.CommandManager.cmdHeader;
import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.errorMessage;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClr;

public class coordsTrack extends SubCommand {
    @Override
    public String getName() {
        return "track";
    }

    @Override
    public String getCmdGroup() {
        return "coords";
    }

    @Override
    public String getDescription() {
        return "Follow a private particle trail to a coordinate in this world or stop tracking";
    }

    @Override
    public String getSyntax() {
        return ConfigManager.generalMsgs.get("coords_track");
    }

    @Override
    public boolean perform(Player player, String[] args) {
        if (!player.hasPermission("sd_smp.coords.track")) {
            player.sendMessage(errorMessage("permission"));
            return false;
        }
        if (args.length < 2 || args.length > 4) {
            player.sendMessage(errorMessage("coords_track"));
            return false;
        }
        CoordTracker tracker = PlayerCache.get(player).getTracker();
        if (args[1].equalsIgnoreCase("--link")) {
            if (args.length != 3) {
                player.sendMessage(errorMessage("coords_track"));
                return false;
            }
            Coord target = PlayerCache.get(player).getCoordActions().resolve(player, new ConfigPlayer(player), args[2]);
            if (target == null) return false;
            if (!target.getWorld().equals(player.getWorld())) {
                player.sendMessage(errorMessage("coords_track_current_world"));
                return false;
            }
            tracker.start(player, target.getDestination());
            return true;
        }
        // An explicit dimension still allows a saved coordinate called "stop".
        if (args.length == 2 && args[1].equalsIgnoreCase("stop")) {
            if (tracker.getTarget() == null) {
                player.sendMessage(errorMessage("coords_not_tracking"));
                return false;
            }
            tracker.stop(player);
            player.sendMessage(translateMsgClr(cmdHeader("coords") + "&FStopped tracking."));
            return true;
        }
        World world = player.getWorld();
        if (args.length >= 3) {
            World selected = CoordsUtility.resolveWorld(player, Dimension.getDimensionEnum(args[2]), args.length == 4 ? args[3] : null);
            if (selected == null) return false;
            if (!world.getUID().equals(selected.getUID())) {
                player.sendMessage(errorMessage("coords_track_current_world"));
                return false;
            }
        }
        List<Coord> matches = CoordsUtility.retrieveCoords(new ConfigPlayer(player), player, world, null, args[1]);
        if (matches.isEmpty()) {
            player.sendMessage(errorMessage("invalid_coords_2").replace("{world}", world.getName()).replace("{coord_name}", args[1]));
            return false;
        }
        tracker.start(player, matches.get(0).getDestination());
        return true;
    }

    @Override
    public List<String> getSubcommandArgs(Player player, String[] args) {
        return CoordsUtility.filterSuggestions(CoordsUtility.savedSuggestions(new ConfigPlayer(player), player, args), args);
    }
}

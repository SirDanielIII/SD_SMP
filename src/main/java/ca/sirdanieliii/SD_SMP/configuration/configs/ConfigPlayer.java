package ca.sirdanieliii.SD_SMP.configuration.configs;

import ca.sirdanieliii.SD_SMP.SD_SMP;
import ca.sirdanieliii.SD_SMP.configuration.ConfigYML;
import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

import static ca.sirdanieliii.SD_SMP.coords.CoordsUtility.addNewWorldToPlayerConfig;
import static ca.sirdanieliii.SD_SMP.coords.CoordsUtility.getDefaultWorldIDs;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.isValidYMLKey;

public class ConfigPlayer extends ConfigYML {
    private final Player player;

    public ConfigPlayer(Player player) {
        super("playerdata", player.getUniqueId().toString(), "", "default_player_config");
        this.player = player;
    }

    /** Bukkit's lifetime count is authoritative, including after a world reset. */
    public static void correctDeathValues(ConfigPlayer config, Player player) {
        int total = player.getStatistic(Statistic.DEATHS);
        int pvp = Math.min(total, Math.max(0, config.getConfig().getInt("death_by_player")));
        config.getConfig().set("death_by_player", pvp);
        config.getConfig().set("death_by_nonplayer", total - pvp);
        config.getConfig().set("death_total", total);
    }

    @Override
    protected void migrate(int fromVersion) {
        switch (fromVersion) {
            case 1 -> {
                move("UUID", "uuid");
                move("murders", "kills");
                move("death_by_other", "death_by_nonplayer");
                move("total_deaths", "death_total");
                getConfig().set("kills", getConfig().getInt("kills"));
            }
            default -> super.migrate(fromVersion);
        }
    }

    @Override
    protected void normalize(YamlConfiguration defaults) {
        getConfig().set("uuid", player.getUniqueId().toString());
        getConfig().set("name", player.getDisplayName());
        correctDeathValues(this, player);

        // Retry pending dimensions on join and /smp reload, even for current-version files.
        UUID[] ids = getDefaultWorldIDs();
        String[] dimensions = {"overworld", "nether", "the_end"};
        for (int i = 0; i < ids.length; i++) {
            if (ids[i] == null) continue;
            World world = Bukkit.getWorld(ids[i]);
            if (world == null) continue;
            addNewWorldToPlayerConfig(this, world);
            migrateCoordinates(dimensions[i], ids[i]);
        }
    }

    private void migrateCoordinates(String dimension, UUID id) {
        String path = "coordinates." + dimension;
        ConfigurationSection legacy = getConfig().getConfigurationSection(path);
        if (legacy == null) return;

        String destination = "coordinates." + id + ".coords.";
        for (String key : legacy.getKeys(false)) {
            if (!isValidYMLKey(key)) continue;
            ConfigurationSection coord = legacy.getConfigurationSection(key);
            if (coord == null || !coord.isInt("X") || !coord.isInt("Y") || !coord.isInt("Z")) continue;

            String name = key;
            // Only rename an actual collision with an existing UUID-based entry.
            for (int suffix = 2; getConfig().contains(destination + name) || (!name.equals(key) && legacy.contains(name)); suffix++) {
                name = key + "_" + suffix;
            }
            if (!name.equals(key)) {
                SD_SMP.getThisPlugin().getLogger().info(String.format("Renamed coordinate %s to %s in %s (%s)",
                        key, name, dimension, getFile().getName()));
            }
            for (String axis : List.of("x", "y", "z")) {
                getConfig().set(destination + name + "." + axis, coord.getInt(axis.toUpperCase()));
            }
            legacy.set(key, null);
        }
        if (legacy.getKeys(false).isEmpty()) getConfig().set(path, null);
    }
}

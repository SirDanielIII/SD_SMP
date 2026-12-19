package ca.sirdanieliii.SD_SMP.configuration.configs;

import ca.sirdanieliii.SD_SMP.configuration.ConfigYML;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.List;

public class ConfigErrors extends ConfigYML {
    public ConfigErrors() {
        super("", "error_messages");
    }

    @Override
    protected void normalize(YamlConfiguration defaults) {
        if ("Coord name can only have letters, numbers, and _, -, '".equals(getConfig().getString("special_characters"))) {
            getConfig().set("special_characters", defaults.getString("special_characters"));
        }
        // The protected command syntax follows the installed plugin version.
        for (String key : List.of("coords_set", "coords_list", "coords_clear", "coords_send", "coords_teleport", "coords_track")) {
            getConfig().set(key, defaults.getString(key));
        }
    }
}

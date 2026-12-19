package ca.sirdanieliii.SD_SMP.configuration.configs;

import ca.sirdanieliii.SD_SMP.configuration.ConfigYML;
import org.bukkit.configuration.file.YamlConfiguration;

public class ConfigMain extends ConfigYML {
    public ConfigMain() {
        super("", "config");
    }

    @Override
    protected void migrate(int fromVersion) {
        switch (fromVersion) {
            case 1 -> migrateV1ToV2();
            default -> super.migrate(fromVersion);
        }
    }

    private void migrateV1ToV2() {
        move("MoTD.1", "motd.line_1");
        move("MoTD.2", "motd.line_2");
        move("enable-custom-join-messages", "custom-join-messages-enable");
        move("enable-custom-quit-messages", "custom-quit-messages-enable");
        move("enable-custom-sleep-messages", "custom-sleep-messages-enable");
        for (String key : new String[]{"motd.line_1", "motd.line_2", "welcome.title", "welcome.subtitle"}) {
            if (getConfig().isString(key)) getConfig().set(key, getConfig().getString(key).replace('§', '&'));
        }
        if (getConfig().isConfigurationSection("MoTD") && getConfig().getConfigurationSection("MoTD").getKeys(false).isEmpty()) {
            getConfig().set("MoTD", null);
        }
        getConfig().set("plugin-version", null);

        // Save the split file first so a failed write can be retried from the original config.
        if (!new ConfigMessages(getConfig()).update()) {
            throw new IllegalStateException("Could not migrate custom messages");
        }
    }

    @Override
    protected void normalize(YamlConfiguration defaults) {
        // Earlier v2 builds accidentally wrote an extra .msg level.
        for (String key : new String[]{"motd.line_1", "motd.line_2"}) {
            if (getConfig().isString(key + ".msg")) getConfig().set(key, getConfig().getString(key + ".msg"));
        }
    }
}

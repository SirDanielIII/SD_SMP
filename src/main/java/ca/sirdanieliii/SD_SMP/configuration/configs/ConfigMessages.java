package ca.sirdanieliii.SD_SMP.configuration.configs;

import ca.sirdanieliii.SD_SMP.configuration.ConfigYML;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.util.List;
import java.util.Map;

public class ConfigMessages extends ConfigYML {
    private static final Map<String, String> LEGACY_KEYS = Map.of(
            "join-messages", "join_messages", "quit-messages", "quit_messages",
            "sleep-messages", "sleep_messages", "death", "describe_death", "kill", "describe_kill");
    private final FileConfiguration legacy;
    private YamlConfiguration defaults;

    public ConfigMessages() {
        this(null);
    }

    public ConfigMessages(FileConfiguration legacy) {
        super("", "messages");
        this.legacy = legacy;
    }

    @Override
    protected void normalize(YamlConfiguration defaults) {
        this.defaults = defaults;
        if (legacy == null) return;
        LEGACY_KEYS.forEach((oldKey, key) -> {
            if (!legacy.isList(oldKey)) return;
            List<String> messages = legacy.getStringList(oldKey);
            // A partially upgraded server may already have customized the separate file.
            if (!getFile().exists() || !getConfig().contains(key)) {
                getConfig().set(key, messages.stream().map(s -> s.replace('§', '&')).toList());
            }
            legacy.set(oldKey, null);
        });
    }

    /** Empty lists from incomplete older upgrades cannot be used for random messages. */
    public List<String> getMessages(String key) {
        List<String> messages = getConfig().getStringList(key);
        return messages.isEmpty() ? defaults.getStringList(key) : messages;
    }
}

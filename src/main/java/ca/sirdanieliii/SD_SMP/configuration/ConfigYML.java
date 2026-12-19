package ca.sirdanieliii.SD_SMP.configuration;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;

import static ca.sirdanieliii.SD_SMP.SD_SMP.getThisPlugin;

public class ConfigYML implements Config {
    private final String resource;
    private final File file;
    private YamlConfiguration config;
    private boolean loaded;

    public ConfigYML(String path, String filename) {
        this(path, filename, "", filename);
    }

    public ConfigYML(String path, String filename, String referencePath, String referenceFile) {
        file = new File(new File(getThisPlugin().getDataFolder(), path), filename + ".yml");
        resource = referencePath + referenceFile + ".yml";
        reload();
    }

    private String readTemplate() throws IOException {
        try (InputStream input = getThisPlugin().getResource(resource)) {
            if (input == null) throw new IOException("Missing bundled " + resource);
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Override
    public void reload() {
        loaded = false;
        config = new YamlConfiguration();
        try {
            // loadConfiguration(File) returns an empty config on a parse error, which is unsafe to save.
            if (file.exists()) config.load(file);
            else config.loadFromString(readTemplate());
            loaded = true;
        } catch (IOException | InvalidConfigurationException e) {
            logFailure(e);
        }
    }

    public File getFile() {
        return file;
    }

    public FileConfiguration getConfig() {
        return config;
    }

    @Override
    public int getVersion() {
        String version = config.getString("config-version");
        // v1.1 used EARLY ACCESS for config.yml and no version at all in player files.
        if (version == null || version.equalsIgnoreCase("EARLY ACCESS") || version.equals("0")) return 1;
        try {
            return Integer.parseInt(version);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Move a value without overwriting a setting already present at its new path. */
    protected final void move(String oldKey, String newKey) {
        if (!config.contains(oldKey)) return;
        if (!config.contains(newKey)) config.set(newKey, config.get(oldKey));
        config.set(oldKey, null);
    }

    /** Override in the relevant config class. Each step upgrades exactly one version in memory. */
    protected void migrate(int fromVersion) {
        throw new IllegalStateException("Missing migration from version " + fromVersion);
    }

    /** Repairs that may be needed again on later reloads, before filling missing keys. */
    protected void normalize(YamlConfiguration defaults) {
    }

    @Override
    public final boolean update() {
        if (!loaded) return false;
        try {
            String template = readTemplate();
            YamlConfiguration defaults = new YamlConfiguration();
            defaults.loadFromString(template);
            int target = defaults.getInt("config-version");
            int version = getVersion();
            if (version < 1 || version > target) {
                throw new IllegalStateException("Unsupported config-version " + config.get("config-version"));
            }

            String before = config.saveToString();
            for (int step = version; step < target; step++) {
                migrate(step);
                config.set("config-version", step + 1);
            }
            config.set("config-version", target);
            normalize(defaults);
            fillMissing(config, defaults);

            String after = config.saveToString();
            if (file.exists() && before.equals(after)) return true;
            // Preserve bundled comments on first install. Never rewrite an unchanged existing file.
            if (!file.exists() && after.equals(defaults.saveToString())) after = template;
            write(after, version < target);
            return true;
        } catch (IOException | InvalidConfigurationException | IllegalStateException e) {
            loaded = false;
            logFailure(e);
            return false;
        }
    }

    private static void fillMissing(ConfigurationSection current, ConfigurationSection defaults) {
        for (String key : defaults.getKeys(false)) {
            ConfigurationSection children = defaults.getConfigurationSection(key);
            if (children == null) {
                if (!current.contains(key)) current.set(key, defaults.get(key));
                continue;
            }
            if (!current.contains(key)) current.createSection(key);
            ConfigurationSection section = current.getConfigurationSection(key);
            if (section == null) throw new IllegalStateException("Expected a section at " + children.getCurrentPath());
            fillMissing(section, children);
        }
    }

    /** Keep the original until the complete replacement is ready in the same directory. */
    private void write(String yaml, boolean backup) throws IOException {
        Path destination = file.toPath();
        Path directory = Files.createDirectories(destination.getParent());
        Path temp = Files.createTempFile(directory, file.getName(), ".tmp");
        try {
            Files.writeString(temp, yaml, StandardCharsets.UTF_8);
            if (backup && file.exists()) {
                Path copy = directory.resolve(file.getName().replaceFirst("\\.yml$", "-old.yml"));
                for (int i = 2; Files.exists(copy); i++) {
                    copy = directory.resolve(file.getName().replaceFirst("\\.yml$", "-old-" + i + ".yml"));
                }
                Files.copy(destination, copy);
            }
            Files.move(temp, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    @Override
    public boolean save() {
        if (!loaded) return false;
        try {
            YamlConfiguration defaults = new YamlConfiguration();
            defaults.loadFromString(readTemplate());
            if (getVersion() != defaults.getInt("config-version")) {
                throw new IllegalStateException("Cannot save before a successful upgrade");
            }
            write(config.saveToString(), false);
            return true;
        } catch (IOException | InvalidConfigurationException | IllegalStateException e) {
            logFailure(e);
            return false;
        }
    }

    private void logFailure(Exception error) {
        getThisPlugin().getLogger().severe("Could not load or save " + file + " (" + error.getMessage() + ")");
    }

    public void deleteKey(String path) {
        config.set(path, null);
        save();
    }

    public boolean delete() {
        return file.delete();
    }

    public void sortKeys(String path) {
        try {
            reload();
            // Parse original keys & data
            Set<String> keys = Objects.requireNonNull(getConfig().getConfigurationSection(path)).getKeys(false);
            HashMap<String, Object> originalData = new HashMap<>();
            for (String key : keys) {
                originalData.put(key, getConfig().get(path + "." + key));
            }
            // Sort keys
            try {
                List<Integer> numberKeys = new ArrayList<>();
                for (String i : keys) {
                    numberKeys.add(Integer.parseInt(i));
                }
                Collections.sort(numberKeys);
                // Delete original values
                getConfig().set(path, new ArrayList<>());
                // Write original values, but in sorted order
                for (Integer key : numberKeys) {
                    getConfig().set(path + "." + key, originalData.get(key.toString()));
                }
                save();
            } catch (NumberFormatException exception) {
                List<String> sortedKeys = new ArrayList<>(keys);
                Collections.sort(sortedKeys);
                // Delete original values
                getConfig().set(path, new ArrayList<>());
                // Write original values, but in sorted order
                for (String key : sortedKeys) {
                    getConfig().set(path + "." + key, originalData.get(key));
                }
                save();
            }
        } catch (NullPointerException exception) {
            exception.printStackTrace();
        }
    }

    public void sortKeys(String path, String newKey) {
        try {
            reload();
            // Parse original keys & data
            Set<String> keys = Objects.requireNonNull(getConfig().getConfigurationSection(path)).getKeys(false);
            HashMap<String, Object> originalData = new HashMap<>();
            for (String key : keys) {
                originalData.put(key, getConfig().get(path + "." + key));
            }
            // Add new key
            keys.add(newKey);
            originalData.put(newKey, new ArrayList<>());
            // Sort keys
            List<String> sortedKeys = new ArrayList<>(keys);
            Collections.sort(sortedKeys);
            // Delete original values
            getConfig().set(path, new ArrayList<>());
            // Write original values, but in sorted order
            for (String key : sortedKeys) {
                getConfig().set(path + "." + key, originalData.get(key));
            }
            save();
        } catch (NullPointerException exception) {
            exception.printStackTrace();
        }
    }
}

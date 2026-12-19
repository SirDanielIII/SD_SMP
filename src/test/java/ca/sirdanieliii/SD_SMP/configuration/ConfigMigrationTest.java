package ca.sirdanieliii.SD_SMP.configuration;

import ca.sirdanieliii.SD_SMP.SD_SMP;
import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConfigMigrationTest {
    private static final Path LEGACY = Path.of("For Testing", "From v1.1");
    @TempDir Path folder;
    private MockedStatic<SD_SMP> plugin;
    private MockedStatic<Bukkit> bukkit;
    private final SD_SMP instance = mock(SD_SMP.class);

    @BeforeEach
    void setup() {
        plugin = mockStatic(SD_SMP.class);
        bukkit = mockStatic(Bukkit.class);
        plugin.when(SD_SMP::getThisPlugin).thenReturn(instance);
        Logger logger = mock(Logger.class);
        when(instance.getLogger()).thenReturn(logger);
        bukkit.when(Bukkit::getLogger).thenReturn(logger);
        when(instance.getDataFolder()).thenReturn(folder.toFile());
        when(instance.getResource(anyString())).thenAnswer(call -> getClass().getResourceAsStream("/" + call.getArgument(0)));
    }

    @AfterEach
    void close() {
        bukkit.close();
        plugin.close();
    }

    private YamlConfiguration read(Path path) throws Exception {
        YamlConfiguration config = new YamlConfiguration();
        config.load(path.toFile());
        return config;
    }

    @Test
    void migratesActualServerSettingsAndAllFiveMessageLists() throws Exception {
        Path main = Files.copy(LEGACY.resolve("config.yml"), folder.resolve("config.yml"));
        YamlConfiguration old = read(main);
        ConfigManager.reloadConfigs();
        YamlConfiguration updated = read(main);
        assertEquals(2, updated.getInt("config-version"));
        assertEquals(old.getString("MoTD.1"), updated.getString("motd.line_1"));
        assertArrayEquals(new String[]{"A Minecraft SMP", ""}, ConfigManager.motd);
        assertEquals(List.of("&BLost Tribe SMP", "&6Welcome to &4Season 3"), ConfigManager.welcome);
        assertEquals(5, ConfigManager.healthUnderNameUpdate);
        YamlConfiguration messages = read(folder.resolve("messages.yml"));
        Map<String, String> keys = Map.of("join-messages", "join_messages", "quit-messages", "quit_messages",
                "sleep-messages", "sleep_messages", "kill", "describe_kill", "death", "describe_death");
        keys.forEach((source, target) -> assertEquals(old.getStringList(source).stream()
                .map(s -> s.replace('§', '&')).toList(), messages.getStringList(target)));
        assertEquals(messages.getStringList("quit_messages"), ConfigManager.quitMessages);
        String once = Files.readString(main);
        ConfigManager.reloadConfigs();
        assertEquals(once, Files.readString(main));
        assertEquals(2, ConfigManager.welcome.size());
    }

    @Test
    void partialLegacyConfigKeepsExistingMessagesAndFillsMissingDefaults() throws Exception {
        Path config = folder.resolve("config.yml");
        Files.writeString(config, """
                config-version: 1
                MoTD:
                  '1': §bMy server
                enable-custom-join-messages: false
                join-messages: [old]
                quit-messages: [bye]
                """);
        Files.writeString(folder.resolve("messages.yml"), "config-version: 1\njoin_messages: [custom]\n");
        ConfigManager.reloadConfigs();
        assertEquals("&bMy server", ConfigManager.motd[0]);
        assertEquals("", ConfigManager.motd[1]);
        assertFalse(ConfigManager.customJoinMessages);
        assertTrue(ConfigManager.customSleepMessages);
        assertEquals(List.of("custom"), ConfigManager.joinMessages);
        assertEquals(List.of("bye"), ConfigManager.quitMessages);
        assertFalse(ConfigManager.describeKill.isEmpty());
        assertEquals("&FHello There", ConfigManager.welcome.get(0));
    }

    @Test
    void trackingRadiusIsAServerSettingAndReloadsWithoutAMigration() throws Exception {
        Path main = folder.resolve("config.yml");
        Files.writeString(main, "config-version: 2\n");
        assertTrue(ConfigManager.reloadConfigs());
        assertEquals(3.0, read(main).getDouble("coords_tracking_radius"));
        assertTrue(ConfigManager.generalMsgs.containsKey("coords_track"));
        assertTrue(ConfigManager.generalMsgs.containsKey("coords_teleport"));
        for (String value : List.of("1.75", "0", "-1", ".NaN", ".inf", "oops")) {
            Files.writeString(main, "config-version: 2\ncoords_tracking_radius: " + value + "\n");
            assertTrue(ConfigManager.reloadConfigs());
            assertEquals(value.equals("1.75") ? 1.75 : 3.0, ConfigManager.coordsTrackingRadius);
        }
    }

    @Test
    void restoresNestedDefaultsAndRepairsPreviousMigrationOnReload() throws Exception {
        Path main = folder.resolve("config.yml");
        Files.writeString(main, """
                config-version: 2
                motd:
                  line_1:
                    msg: Custom
                  enabled: false
                welcome:
                  title: First
                  fade_in: 0
                custom-value: keep
                """);
        ConfigManager.reloadConfigs();
        assertEquals("Custom", ConfigManager.motd[0]);
        assertFalse(ConfigManager.motdEnable);
        assertEquals(0, ConfigManager.welcomeFadeIn);
        assertEquals(70, ConfigManager.welcomeStay);
        assertEquals("keep", read(main).getString("custom-value"));
        Files.writeString(main, Files.readString(main).replace("First", "Second"));
        ConfigManager.reloadConfigs();
        assertEquals(List.of("Second", "&6Welcome to the SMP :)"), ConfigManager.welcome);
    }

    private World world(String name, World.Environment environment) {
        UUID id = UUID.randomUUID();
        World world = mock(World.class);
        when(world.getName()).thenReturn(name);
        when(world.getEnvironment()).thenReturn(environment);
        when(world.getUID()).thenReturn(id);
        bukkit.when(() -> Bukkit.getWorld(name)).thenReturn(world);
        bukkit.when(() -> Bukkit.getWorld(id)).thenReturn(world);
        return world;
    }

    @Test
    void checksEveryLegacyPlayerAndCoordinate() throws Exception {
        World main = world("Test", World.Environment.NORMAL);
        World nether = world("Test_nether", World.Environment.NETHER);
        World end = world("Test_the_end", World.Environment.THE_END);
        bukkit.when(Bukkit::getWorlds).thenReturn(List.of(main, nether, end));
        Map<String, World> dimensions = Map.of("overworld", main, "nether", nether, "the_end", end);
        Path directory = Files.createDirectory(folder.resolve("playerdata"));
        int coords = 0;
        try (var files = Files.list(LEGACY.resolve("playerdata"))) {
            List<Path> players = files.filter(p -> p.toString().endsWith(".yml")).toList();
            assertEquals(223, players.size());
            for (Path file : players) {
                Path copy = Files.copy(file, directory.resolve(file.getFileName()));
                YamlConfiguration old = read(file);
                Player player = mock(Player.class);
                UUID id = UUID.fromString(file.getFileName().toString().replace(".yml", ""));
                when(player.getUniqueId()).thenReturn(id);
                when(player.getDisplayName()).thenReturn(old.getString("name", "Unknown"));
                int pvp = old.getInt("death_by_player");
                int other = old.getInt("death_by_other");
                when(player.getStatistic(Statistic.DEATHS)).thenReturn(pvp + other);
                ConfigManager.setupPlayerConfig(player);
                YamlConfiguration updated = read(copy);
                assertEquals(2, updated.getInt("config-version"));
                assertEquals(id.toString(), updated.getString("uuid"));
                assertEquals(player.getDisplayName(), updated.getString("name"));
                assertEquals(old.getInt("murders"), updated.getInt("kills"));
                assertEquals(pvp, updated.getInt("death_by_player"));
                assertEquals(other, updated.getInt("death_by_nonplayer"));
                assertEquals(pvp + other, updated.getInt("death_total"));
                for (var entry : dimensions.entrySet()) {
                    ConfigurationSection legacy = old.getConfigurationSection("coordinates." + entry.getKey());
                    if (legacy == null) continue;
                    for (String key : legacy.getKeys(false)) {
                        String path = "coordinates." + entry.getValue().getUID() + ".coords." + key;
                        for (String axis : List.of("x", "y", "z")) {
                            assertEquals(legacy.get(key + "." + axis.toUpperCase()), updated.get(path + "." + axis));
                        }
                        coords++;
                    }
                }
                String once = Files.readString(copy);
                ConfigManager.setupPlayerConfig(player);
                assertEquals(once, Files.readString(copy));
            }
        }
        assertEquals(133, coords);
        verify(instance.getLogger(), never()).info(contains("Renamed coordinate"));
    }

    @Test
    void freshInstallAndRepeatedReloadPreserveCustomSettingsAndComments() throws Exception {
        assertTrue(ConfigManager.reloadConfigs());
        Path main = folder.resolve("config.yml");
        Path errors = folder.resolve("error_messages.yml");
        String fresh = Files.readString(main);
        assertTrue(fresh.contains("# General Configuration"));
        assertTrue(ConfigManager.reloadConfigs());
        assertEquals(fresh, Files.readString(main));
        assertFalse(Files.exists(folder.resolve("config-old.yml")));

        Files.writeString(errors, """
                config-version: 1
                permission: my own permission message
                special_characters: "Coord name can only have letters, numbers, and _, -, '"
                coords_list: outdated
                custom_key: custom value
                """);
        assertTrue(ConfigManager.reloadConfigs());
        assertEquals("my own permission message", ConfigManager.generalMsgs.get("permission"));
        assertTrue(ConfigManager.generalMsgs.get("coords_list").contains("--SHOWALL"));
        assertTrue(ConfigManager.generalMsgs.get("special_characters").contains("periods"));
        assertEquals("custom value", ConfigManager.generalMsgs.get("custom_key"));
        Files.writeString(errors, "config-version: 1\nspecial_characters: custom warning\n");
        assertTrue(ConfigManager.reloadConfigs());
        assertEquals("custom warning", ConfigManager.generalMsgs.get("special_characters"));
        assertFalse(ConfigManager.generalMsgs.containsKey("custom_key"));
    }

    @Test
    void keepsOriginalBackupAndDoesNotReplaceOlderBackups() throws Exception {
        Path original = Files.copy(LEGACY.resolve("config.yml"), folder.resolve("config.yml"));
        Path previous = folder.resolve("config-old.yml");
        Files.writeString(previous, "previous backup");
        byte[] before = Files.readAllBytes(original);
        assertTrue(ConfigManager.reloadConfigs());
        assertEquals("previous backup", Files.readString(previous));
        assertArrayEquals(before, Files.readAllBytes(folder.resolve("config-old-2.yml")));
        assertTrue(ConfigManager.reloadConfigs());
        assertFalse(Files.exists(folder.resolve("config-old-3.yml")));
    }

    @Test
    void failedReloadLeavesFilesAndRunningSettingsAlone() throws Exception {
        Path main = folder.resolve("config.yml");
        Files.writeString(main, "config-version: 2\nname: running\n");
        assertTrue(ConfigManager.reloadConfigs());
        for (String bad : List.of("config-version: 99", "config-version: future", "broken: [1,",
                "config-version: 2\nwelcome: not-a-section")) {
            Files.writeString(main, bad);
            assertFalse(ConfigManager.reloadConfigs());
            assertEquals(bad, Files.readString(main));
            assertFalse(Files.exists(folder.resolve("config-old.yml")));
            assertEquals("running", ConfigManager.pluginName);
        }
    }

    @Test
    void failedMessageSplitCanBeRetriedWithoutLosingTheOriginal() throws Exception {
        Path main = Files.copy(LEGACY.resolve("config.yml"), folder.resolve("config.yml"));
        Path other = folder.resolve("messages.yml");
        Files.writeString(other, "config-version: 99");
        assertFalse(ConfigManager.reloadConfigs());
        assertEquals(-1, Files.mismatch(LEGACY.resolve("config.yml"), main));
        assertEquals("config-version: 99", Files.readString(other));
        Files.writeString(other, "config-version: 1");
        assertTrue(ConfigManager.reloadConfigs());
        assertEquals(read(LEGACY.resolve("config.yml")).getStringList("join-messages"), ConfigManager.joinMessages);
    }

    @Test
    void missingStepFailsClosedAndSequentialMigrationsRunOnlyOnce() throws Exception {
        String defaults = "config-version: 3\nsection:\n  value: default\n  enabled: true\n";
        when(instance.getResource("example.yml")).thenAnswer(call ->
                new ByteArrayInputStream(defaults.getBytes(StandardCharsets.UTF_8)));
        Path file = folder.resolve("example.yml");
        String initial = "config-version: 1\noriginal: myValue\n";
        Files.writeString(file, initial);
        ConfigYML incomplete = new ConfigYML("", "example") {
            @Override
            protected void migrate(int fromVersion) {
                if (fromVersion == 1) move("original", "middle");
                else super.migrate(fromVersion);
            }
        };
        assertFalse(incomplete.update());
        incomplete.save();
        assertEquals(initial, Files.readString(file));
        assertFalse(Files.exists(folder.resolve("example-old.yml")));

        ConfigYML complete = new ConfigYML("", "example") {
            @Override
            protected void migrate(int fromVersion) {
                assertEquals(fromVersion, getVersion());
                switch (fromVersion) {
                    case 1 -> move("original", "middle");
                    case 2 -> move("middle", "section.value");
                    default -> super.migrate(fromVersion);
                }
            }
        };
        assertTrue(complete.update());
        assertEquals(3, complete.getVersion());
        assertEquals("myValue", read(file).getString("section.value"));
        assertTrue(read(file).getBoolean("section.enabled"));
        assertTrue(complete.update());
        assertFalse(Files.exists(folder.resolve("example-old-2.yml")));
    }

    @Test
    void invalidPlayerFilesCannotBeOverwrittenByLaterSaves() throws IOException {
        Player player = mock(Player.class);
        UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id);
        Path path = Files.createDirectory(folder.resolve("playerdata")).resolve(id + ".yml");
        for (String content : List.of("malformed: [", "config-version: 99", "config-version: 1\nmurders: 7")) {
            Files.writeString(path, content);
            ConfigPlayer config = new ConfigPlayer(player);
            config.getConfig().set("kills", 100);
            assertFalse(config.save());
            assertEquals(content, Files.readString(path));
        }
    }

    @Test
    void emptyMessageListsHaveRuntimeFallbacksWithoutReplacingTheFile() throws Exception {
        Path messages = folder.resolve("messages.yml");
        Files.writeString(messages, "config-version: 1\njoin_messages: []\ndescribe_death: []\n");
        assertTrue(ConfigManager.reloadConfigs());
        assertFalse(ConfigManager.joinMessages.isEmpty());
        assertFalse(ConfigManager.describeDeath.isEmpty());
        assertTrue(read(messages).getStringList("join_messages").isEmpty());
    }

    @Test
    void playerCountsFollowBukkitAndNameCollisionsReserveExistingSuffixes() throws Exception {
        World main = world("Test", World.Environment.NORMAL);
        bukkit.when(Bukkit::getWorlds).thenReturn(List.of(main));
        Player player = mock(Player.class);
        UUID id = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(id);
        when(player.getDisplayName()).thenReturn("Alex");
        when(player.getStatistic(Statistic.DEATHS)).thenReturn(2);
        Path file = Files.createDirectory(folder.resolve("playerdata")).resolve(id + ".yml");
        String old = """
                murders: 4.0
                death_by_player: 6.0
                death_by_other: 7.0
                coordinates:
                  %s:
                    coords:
                      Base: {x: 5, y: 64, z: 0}
                  overworld:
                    Base?: {X: 1, Y: 64, Z: 0}
                    Base: {X: 2, Y: 64, Z: 0}
                    Base_2: {X: 3, Y: 64, Z: 0}
                    Incomplete: {X: 4}
                    'My Base': {X: 6, Y: 64, Z: 0}
                    here: {X: 7, Y: 64, Z: 0}
                    all: {X: 8, Y: 64, Z: 0}
                    '--force': {X: 9, Y: 64, Z: 0}
                """.formatted(main.getUID());
        Files.writeString(file, old);
        ConfigManager.setupPlayerConfig(player);
        YamlConfiguration updated = read(file);
        assertEquals(2, updated.getInt("death_total"));
        assertEquals(2, updated.getInt("death_by_player"));
        assertEquals(0, updated.getInt("death_by_nonplayer"));
        String prefix = "coordinates." + main.getUID() + ".coords.";
        assertEquals(1, updated.getInt(prefix + "Base?.x"));
        assertEquals(2, updated.getInt(prefix + "Base_3.x"));
        assertEquals(5, updated.getInt(prefix + "Base.x"));
        assertEquals(6, updated.getInt(prefix + "My Base.x"));
        assertEquals(7, updated.getInt(prefix + "here.x"));
        assertEquals(8, updated.getInt(prefix + "all.x"));
        assertEquals(9, updated.getInt(prefix + "--force.x"));
        verify(instance.getLogger()).info(contains("Base to Base_3"));
        assertEquals(3, updated.getInt(prefix + "Base_2.x"));
        assertEquals(4, updated.getInt("coordinates.overworld.Incomplete.X"));
        when(player.getStatistic(Statistic.DEATHS)).thenReturn(9);
        ConfigManager.setupPlayerConfig(player);
        assertEquals(7, read(file).getInt("death_by_nonplayer"));
        assertEquals(old, Files.readString(file.resolveSibling(id + "-old.yml")));
    }
}

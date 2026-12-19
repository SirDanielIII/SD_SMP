package ca.sirdanieliii.SD_SMP.coords;

import ca.sirdanieliii.SD_SMP.SD_SMP;
import ca.sirdanieliii.SD_SMP.commands.CommandManager;
import ca.sirdanieliii.SD_SMP.commands.subcommands.coords.coordsTeleport;
import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigPlayer;
import net.md_5.bungee.api.chat.BaseComponent;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CoordsTest {
    @TempDir Path folder;
    private final CommandManager manager = new CommandManager();
    private final Command command = mock(Command.class);
    private final List<BaseComponent> chat = new ArrayList<>();
    private final List<BaseComponent> received = new ArrayList<>();
    private final List<World> worlds = new ArrayList<>();
    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<SD_SMP> plugin;
    private Player player, alex;
    private World main, arena;
    private Path data;

    @BeforeEach
    void setup() throws IOException {
        bukkit = mockStatic(Bukkit.class);
        plugin = mockStatic(SD_SMP.class);
        SD_SMP instance = mock(SD_SMP.class);
        plugin.when(SD_SMP::getThisPlugin).thenReturn(instance);
        when(instance.getDataFolder()).thenReturn(folder.toFile());
        when(instance.getLogger()).thenReturn(Logger.getLogger("CoordsTest"));
        when(instance.getResource("default_player_config.yml")).thenAnswer(call -> getClass().getResourceAsStream("/default_player_config.yml"));
        doAnswer(call -> {
            try (var input = getClass().getResourceAsStream("/default_player_config.yml")) {
                Files.copy(input, folder.resolve("default_player_config.yml"));
            }
            return null;
        }).when(instance).saveResource("default_player_config.yml", false);
        when(command.getName()).thenReturn("coords");
        main = world("Test", World.Environment.NORMAL);
        arena = world("SnowyMountainArena", World.Environment.NORMAL);
        world("Test_nether", World.Environment.NETHER);
        bukkit.when(Bukkit::getWorlds).thenReturn(worlds);
        player = player("Steve", chat);
        alex = player("Alex", received);
        bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(player, alex));
        data = Files.createDirectory(folder.resolve("playerdata")).resolve(player.getUniqueId() + ".yml");
        Files.copy(getClass().getResourceAsStream("/default_player_config.yml"), data);

        ConfigManager.linesPerPaginatedChat = 2;
        try (var reader = new InputStreamReader(getClass().getResourceAsStream("/error_messages.yml"), StandardCharsets.UTF_8)) {
            YamlConfiguration messages = YamlConfiguration.loadConfiguration(reader);
            for (String key : messages.getKeys(false)) ConfigManager.generalMsgs.put(key, messages.getString(key));
        }
        ConfigManager.errorHeader = ConfigManager.errorClr = "";
    }

    @AfterEach
    void close() {
        if (player != null) coordsTeleport.clearClicks(player);
        if (alex != null) coordsTeleport.clearClicks(alex);
        plugin.close();
        bukkit.close();
    }

    private World world(String name, World.Environment environment) {
        World world = mock(World.class);
        UUID id = UUID.randomUUID();
        when(world.getUID()).thenReturn(id);
        when(world.getName()).thenReturn(name);
        when(world.getEnvironment()).thenReturn(environment);
        when(world.getMaxHeight()).thenReturn(256);
        WorldBorder border = mock(WorldBorder.class);
        when(border.isInside(any())).thenReturn(true);
        when(world.getWorldBorder()).thenReturn(border);
        worlds.add(world);
        bukkit.when(() -> Bukkit.getWorld(id)).thenAnswer(call -> worlds.contains(world) ? world : null);
        bukkit.when(() -> Bukkit.getWorld(name)).thenAnswer(call -> worlds.contains(world) ? world : null);
        return world;
    }

    private Player player(String name, List<BaseComponent> messages) {
        Player p = mock(Player.class);
        when(p.getUniqueId()).thenReturn(UUID.randomUUID());
        when(p.getName()).thenReturn(name);
        when(p.getDisplayName()).thenReturn(name);
        when(p.getWorld()).thenReturn(arena);
        when(p.getLocation()).thenReturn(new Location(arena, -0.2, 70, 4.8));
        when(p.hasPermission(anyString())).thenReturn(true);
        when(p.canSee(any(Player.class))).thenReturn(true);
        when(p.teleport(any(Location.class))).thenReturn(true);
        Player.Spigot spigot = mock(Player.Spigot.class);
        when(p.spigot()).thenReturn(spigot);
        doAnswer(call -> messages.add(call.getArgument(0))).when(spigot).sendMessage(any(BaseComponent.class));
        bukkit.when(() -> Bukkit.getPlayerExact(name)).thenReturn(p);
        return p;
    }

    private void run(String args) {
        chat.clear();
        manager.onCommand(player, command, "coords", args.split(" "));
    }

    private String click(List<BaseComponent> messages, String action) {
        for (BaseComponent message : messages) {
            if (message.getClickEvent() != null) {
                String value = message.getClickEvent().getValue();
                if (value.startsWith("/coords " + action)) return value.substring("/coords ".length());
            }
            if (message.getExtra() != null) {
                String nested = click(message.getExtra(), action);
                if (nested != null) return nested;
            }
        }
        return null;
    }

    private String text() {
        return BaseComponent.toPlainText(chat.toArray(new BaseComponent[0]));
    }

    private String path(World world, String name) {
        return "coordinates." + world.getUID() + ".coords." + name;
    }

    private YamlConfiguration saved() {
        return YamlConfiguration.loadConfiguration(data.toFile());
    }

    @Test
    void levelNameOverridesWorldOrderAndWorldNamesCanContainSpaces() throws IOException {
        Path properties = folder.resolve("server.properties");
        Files.writeString(properties, "level-name=Test");
        CoordsUtility.loadMainWorldName(properties);
        try {
            Collections.swap(worlds, 0, 1);
            Files.delete(data);
            run("set Spawn 1 2 3 overworld");
            assertTrue(saved().contains(path(main, "Spawn")));
            World extra = world("Extra World", World.Environment.NORMAL);
            String id = extra.getUID().toString();
            assertTrue(complete("set Spawn 1 2 3 overworld ").contains(id));
            run("set Spawn 10 20 30 overworld " + id);
            run("list Spawn overworld " + id);
            assertTrue(text().contains("Extra World"));
            assertFalse(text().contains("Test"));
        } finally {
            Files.writeString(properties, "");
            CoordsUtility.loadMainWorldName(properties);
        }
    }

    @Test
    void legacyCoordinatesWaitForTheirWorldAndSurviveReloads() throws IOException {
        Files.writeString(data, """
                config-version: 1
                murders: 7
                coordinates:
                  nether:
                    Fortress: {X: 0, Y: 66, Z: -27}
                  the_end:
                    Portal: {X: -12, Y: 54, Z: 5}
                """);
        ConfigManager.setupPlayerConfig(player);
        assertEquals(2, saved().getInt("config-version"));
        assertEquals(7, saved().getInt("kills"));
        assertEquals(-27, saved().getInt(path(worlds.get(2), "Fortress.z")));
        assertEquals(-12, saved().getInt("coordinates.the_end.Portal.X"));
        run("set Base here");
        ConfigManager.setupPlayerConfig(player);
        assertTrue(saved().contains("coordinates.the_end.Portal.X"));
        World end = world("Test_the_end", World.Environment.THE_END);
        ConfigManager.setupPlayerConfig(player);
        assertFalse(saved().contains("coordinates.the_end"));
        assertEquals(-12, saved().getInt(path(end, "Portal.x")));
        assertEquals(-1, saved().getInt(path(arena, "Base.x")));
        assertEquals(-27, saved().getInt(path(worlds.get(2), "Fortress.z")));
    }

    @Test
    void explicitWorldSharingAndCancelledTeleports() {
        run("set Base 3 70 5 overworld");
        run("set Base here");
        run("send Base overworld Test Alex");
        assertEquals(1, received.size());
        assertTrue(received.get(0).toPlainText().contains("Test"));
        when(alex.teleport(any(Location.class))).thenReturn(false);
        manager.onCommand(alex, command, "coords", click(received, "teleport").split(" "));
        verify(alex).teleport(new Location(main, 3.5, 70, 5.5));
        verify(alex).sendMessage(contains("Unable to teleport"));
        run("send Base nether SnowyMountainArena Alex");
        assertEquals(1, received.size());
    }

    @Test
    void savingPreservesSiblingsAndOverwriteFreezesLocation() {
        run("set Home here");
        run("set Cave ~1 ~-3 ~");
        assertEquals(-1, saved().getInt(path(arena, "Home.x")));
        assertEquals(0, saved().getInt(path(arena, "Cave.x"), 99));
        assertEquals(67, saved().getInt(path(arena, "Cave.y")));
        run("set Home 2 3 4");
        assertEquals(-1, saved().getInt(path(arena, "Home.x")));
        String confirm = click(chat, "set");
        assertNotNull(confirm);
        when(player.getWorld()).thenReturn(main);
        run(confirm);
        assertEquals(2, saved().getInt(path(arena, "Home.x")));
        assertTrue(saved().contains(path(arena, "Cave.x")));
        assertFalse(saved().contains(path(main, "Home")));
        bukkit.verify(() -> Bukkit.broadcastMessage(anyString()), never());
    }

    @Test
    void punctuationSurvivesYamlChatLookupsAndOverwriteConfirmation() {
        run("set Daniel 1 64 0");
        run("set Daniel? 2 65 0");
        assertEquals(1, saved().getInt(path(arena, "Daniel.x")));
        assertEquals(2, saved().getInt(path(arena, "Daniel?.x")));
        assertEquals(List.of("Daniel", "Daniel?"), complete("list Dan"));
        run("list all");
        assertTrue(text().contains("Daniel?"));
        assertTrue(text().contains("Daniel "));
        run("set Daniel? 3 66 0");
        assertTrue(text().contains("Daniel?"));
        run(click(chat, "set"));
        assertEquals(3, saved().getInt(path(arena, "Daniel?.x")));
        run("send Daniel? Alex");
        assertTrue(received.get(0).toPlainText().contains("Daniel?"));
        run("clear Daniel?");
        assertFalse(saved().contains(path(arena, "Daniel?")));
        assertEquals(1, saved().getInt(path(arena, "Daniel.x")));

        for (String name : List.of("Swamp!", "#cave", "a:b", "yes", "null", "001", "[base]", "*", "<<",
                "A&B", "&#", "mine&", "東京", "🏰", "'tunnel'", "?", "a=b", "100%")) {
            run("set " + name + " here");
            assertTrue(text().contains(name), name);
            assertEquals(-1, saved().getInt(path(arena, name + ".x")), name);
            run("list " + name);
            assertTrue(text().contains(name), name);
            run("clear " + name);
            assertTrue(text().contains(name), name);
            assertFalse(saved().contains(path(arena, name)), name);
        }
    }

    @Test
    void invalidArgumentsDoNotChangeTheFile() throws IOException {
        String before = Files.readString(data);
        for (String args : List.of("set .. here", "set a.b here --force", "set == here", "set  here", "set a\tb here",
                "set all here", "set Here here", "set --flag here", "set home 2 ? 4", "set x ~-2147483648 1 2",
                "set base 1 2 3 nether Test", "set base 1 2 3 the_end", "set x 1 2 3 bogus Test", "set base 1 2 3 overworld missing")) {
            run(args);
            assertEquals(before, Files.readString(data), args);
        }
    }

    @Test
    void listsCurrentWorldFirstAndKeepsFiltersAcrossPages() {
        run("set Home 1 64 0 overworld");
        run("set Home 2 64 0 overworld snowymountainarena");
        run("set Home 3 64 0 nether");
        run("list Home");
        assertTrue(text().contains("SnowyMountainArena"));
        assertTrue(text().indexOf("SnowyMountainArena") < text().indexOf("Test"));
        assertTrue(text().contains("Page 1 of 2"));
        run(click(chat, "list"));
        assertTrue(text().contains("Test_nether"));
        assertTrue(text().contains("Page 2 of 2"));
        run("list all overworld");
        assertTrue(text().contains("Test"));
        assertFalse(text().contains("Arena"));
        ConfigManager.linesPerPaginatedChat = 1;
        run("list Home overworld --SHOWALL");
        assertEquals("list Home overworld --SHOWALL 2", click(chat, "list"));
        run(click(chat, "list"));
        assertTrue(text().contains("Test"));
        assertFalse(text().contains("nether"));
        for (String page : List.of("0", "-1", "3", "2147483647", "9999999999999")) {
            run("list Home overworld --SHOWALL " + page);
            assertTrue(chat.isEmpty());
        }
        verify(player, times(5)).sendMessage(contains("Invalid page"));
    }

    @Test
    void chooseWorldBeforeSharingOrDeletingDuplicates() {
        run("set Home 1 65 3 overworld");
        run("set Home here");
        run("send Home Alex Alex");
        assertTrue(received.isEmpty());
        assertEquals(2, chat.size());
        run(click(chat, "send"));
        assertEquals(1, received.size());
        assertTrue(received.get(0).toPlainText().contains("SnowyMountainArena"));
        run("clear Home");
        assertTrue(saved().contains(path(arena, "Home")));
        run(click(chat, "clear"));
        assertFalse(saved().contains(path(arena, "Home")));
        assertTrue(saved().contains(path(main, "Home")));
        run("send Home Alex");
        assertEquals(2, received.size());
        assertTrue(received.get(1).toPlainText().contains("Test"));
        run("clear Home");
        assertFalse(saved().contains(path(main, "Home")));
    }

    @Test
    void bulkClearIsConfirmedScopedAndSkipsUnloadedWorlds() {
        run("set One here");
        run("set Two 0 64 0 overworld");
        run("set Three 0 64 0 nether");
        run("clear all overworld");
        assertTrue(saved().contains(path(main, "Two")));
        run(click(chat, "clear"));
        assertFalse(saved().contains(path(main, "Two")));
        assertTrue(saved().contains(path(arena, "One")));
        worlds.remove(arena);
        YamlConfiguration file = saved();
        file.set("coordinates.broken.coords.bad.x", 1);
        file.set("kills", 17);
        assertDoesNotThrow(() -> file.save(data.toFile()));
        run("list all");
        assertTrue(text().contains("Three"));
        assertFalse(text().contains("One"));
        run("clear all");
        run(click(chat, "clear"));
        assertTrue(saved().contains(path(arena, "One")));
        assertEquals(17, saved().getInt("kills"));
        worlds.add(arena);
        run("list all");
        assertTrue(text().contains("One"));
        assertFalse(text().contains("Three"));
    }

    @Test
    void sharedClicksAreBoundToRecipientAndRecheckPermissionAndWorld() {
        run("send here Alex Steve Offline A B C D E F");
        verify(player).sendMessage(contains("and 2 more"));
        verify(player).sendMessage(contains("yourself"));
        String link = click(received, "teleport");
        assertNotNull(link);
        run(link);
        verify(player, never()).teleport(any(Location.class));
        when(alex.hasPermission("sd_smp.coords.teleport")).thenReturn(false);
        manager.onCommand(alex, command, "coords", link.split(" "));
        verify(alex, never()).teleport(any(Location.class));
        when(alex.hasPermission("sd_smp.coords.teleport")).thenReturn(true);
        manager.onCommand(alex, command, "coords", link.split(" "));
        verify(alex).teleport(new Location(arena, -0.5, 70, 4.5));
        worlds.remove(arena);
        manager.onCommand(alex, command, "coords", link.split(" "));
        worlds.add(arena);
        coordsTeleport.clearClicks(alex);
        manager.onCommand(alex, command, "coords", link.split(" "));
        verify(alex, times(1)).teleport(any(Location.class));
    }

    @Test
    void tabCompletionAndPermissions() {
        run("set Base here");
        assertEquals(List.of("SnowyMountainArena"), complete("list Base overworld sn"));
        assertEquals(List.of("Base"), complete("clear b"));
        assertEquals(List.of("Alex"), complete("send Base a"));
        assertEquals(List.of("--force"), complete("set Base here "));
        when(player.hasPermission("sd_smp.coords.clear")).thenReturn(false);
        assertTrue(complete("clear ").isEmpty());
        run("clear all --force");
        assertTrue(saved().contains(path(arena, "Base")));
        when(player.hasPermission("sd_smp.coords.teleport")).thenReturn(false);
        run("list Base");
        assertNull(click(chat, "teleport"));
    }

    private List<String> complete(String args) {
        return manager.onTabComplete(player, command, "coords", args.split(" ", -1));
    }
}

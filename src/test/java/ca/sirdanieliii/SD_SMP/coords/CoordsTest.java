package ca.sirdanieliii.SD_SMP.coords;

import ca.sirdanieliii.SD_SMP.PlayerCache;
import ca.sirdanieliii.SD_SMP.SD_SMP;
import ca.sirdanieliii.SD_SMP.commands.CommandManager;
import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import ca.sirdanieliii.SD_SMP.events.Events;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import org.bukkit.*;
import org.bukkit.command.Command;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CoordsTest {
    @TempDir Path folder;
    private final CommandManager manager = new CommandManager();
    private final Command command = mock(Command.class);
    private final List<BaseComponent> chat = new ArrayList<>();
    private final List<BaseComponent> received = new ArrayList<>();
    private final List<BaseComponent> bars = new ArrayList<>();
    private final List<Runnable> ticks = new ArrayList<>();
    private final List<BukkitTask> tasks = new ArrayList<>();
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
        UUID id = player.getUniqueId();
        bukkit.when(() -> Bukkit.getPlayer(id)).thenReturn(player);
        Player.Spigot spigot = player.spigot();
        doAnswer(call -> bars.add(call.getArgument(1))).when(spigot)
                .sendMessage(eq(ChatMessageType.ACTION_BAR), any(BaseComponent.class));
        BukkitScheduler scheduler = mock(BukkitScheduler.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        when(scheduler.runTaskTimer(eq(instance), any(Runnable.class), eq(2L), eq(2L))).thenAnswer(call -> {
            ticks.add(call.getArgument(1));
            BukkitTask task = mock(BukkitTask.class);
            tasks.add(task);
            return task;
        });
        bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(player, alex));
        data = Files.createDirectory(folder.resolve("playerdata")).resolve(player.getUniqueId() + ".yml");
        Files.copy(getClass().getResourceAsStream("/default_player_config.yml"), data);

        ConfigManager.linesPerPaginatedChat = 2;
        ConfigManager.coordsTrackingRadius = 3.0;
        try (var reader = new InputStreamReader(getClass().getResourceAsStream("/error_messages.yml"), StandardCharsets.UTF_8)) {
            YamlConfiguration messages = YamlConfiguration.loadConfiguration(reader);
            for (String key : messages.getKeys(false)) ConfigManager.generalMsgs.put(key, messages.getString(key));
        }
        ConfigManager.errorHeader = ConfigManager.errorClr = "";
    }

    @AfterEach
    void close() {
        PlayerCache.clear();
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

    private String button(String label) {
        for (BaseComponent message : chat) {
            if (message.getExtra() == null) continue;
            for (BaseComponent part : message.getExtra()) {
                if (!part.toPlainText().equals("[" + label + "]")) continue;
                assertNotNull(part.getHoverEvent());
                ClickEvent click = part.getClickEvent();
                assertEquals(label.equals("Share") ? ClickEvent.Action.SUGGEST_COMMAND : ClickEvent.Action.RUN_COMMAND,
                        click.getAction());
                assertTrue(click.getValue().startsWith("/coords "));
                return click.getValue().substring("/coords ".length());
            }
        }
        return fail("Missing button " + label + " in " + text());
    }

    private String path(World world, String name) {
        return "coordinates." + world.getUID() + ".coords." + name;
    }

    private YamlConfiguration saved() {
        return YamlConfiguration.loadConfiguration(data.toFile());
    }

    @Test
    void listButtonsTargetTheSelectedRowOnEveryPageAndKeepTeleportSeparate() {
        ConfigManager.linesPerPaginatedChat = 1;
        run("set Home 40 60 7 overworld");
        run("set Home 90 70 2");
        assertFalse(text().contains("[Delete]"));
        run("list Home overworld --SHOWALL");
        String next = click(chat, "list");
        String track = button("Track");
        assertNotNull(click(chat, "teleport"));
        assertEquals("send Home overworld SnowyMountainArena -- ", button("Share"));
        assertTrue(button("Delete").startsWith("clear --link "));
        run(track);
        assertEquals(90.5, PlayerCache.get(player).getTracker().getTarget().x());
        run(next);
        assertFalse(text().contains("[Track]"));
        String share = button("Share");
        assertEquals("send Home overworld Test -- ", share);
        assertTrue(received.isEmpty());
        assertEquals(List.of("Alex"), complete(share));
        run(share + "Alex Alex");
        assertEquals(1, received.size());
        assertTrue(received.get(0).toPlainText().contains("40 60 7"));
        assertFalse(received.get(0).toPlainText().contains("[Share]"));
        assertFalse(received.get(0).toPlainText().contains("[Delete]"));
        assertNotNull(click(received, "teleport"));
        when(player.getWorld()).thenReturn(main);
        run(track);
        verify(player).sendMessage(contains("current world"));
    }

    @Test
    void deleteNeedsASeparatePersonalConfirmationAndCanBeCancelled() throws IOException {
        run("set Mine 40 60 7 overworld");
        run("set Mine 90 70 2");
        String before = Files.readString(data);
        run("list Mine overworld");
        String delete = button("Delete");
        run(delete + " --force");
        run(delete);
        assertTrue(text().contains("Mine") && text().contains("40 60 7") && text().contains("Test"));
        String confirm = button("Confirm");
        String cancel = button("Cancel");
        assertNotEquals(delete, confirm);
        assertEquals(before, Files.readString(data));
        run(cancel);
        run(confirm);
        assertEquals(before, Files.readString(data));
        run(delete);
        confirm = button("Confirm");
        manager.onCommand(alex, command, "coords", confirm.split(" "));
        verify(alex).sendMessage(contains("expired"));
        assertEquals(before, Files.readString(data));
        run(confirm);
        assertTrue(text().contains("Cleared"));
        assertFalse(saved().contains(path(main, "Mine")));
        assertTrue(saved().contains(path(arena, "Mine")));
        run("set Mine 40 60 7 overworld");
        run(confirm);
        run(delete);
        assertTrue(chat.isEmpty());
        assertTrue(saved().contains(path(main, "Mine")));
    }

    @Test
    void oldPromptsCannotDeleteReplacementsOrUnloadedWorlds() throws IOException {
        run("set Base 12 70 10");
        run("list Base");
        String delete = button("Delete");
        run(delete);
        String old = button("Confirm");
        run(delete);
        String current = button("Confirm");
        run(old);
        assertTrue(saved().contains(path(arena, "Base")));
        run("set Base 28 70 10 --force");
        run(current);
        assertEquals(28, saved().getInt(path(arena, "Base.x")));
        run("list Base");
        delete = button("Delete");
        run(delete);
        current = button("Confirm");
        YamlConfiguration file = saved();
        file.set(path(arena, "Base.x"), 38);
        file.save(data.toFile());
        run(current);
        assertEquals(38, saved().getInt(path(arena, "Base.x")));
        run("list Base");
        run(button("Delete"));
        current = button("Confirm");
        worlds.remove(arena);
        run(current);
        worlds.add(arena);
        run(current);
        assertTrue(saved().contains(path(arena, "Base")));
    }

    @Test
    void listUsesCurrentPermissionsAndOldButtonsExpireOnLogout() {
        run("set Base 43 55 10");
        run("list Base");
        String track = button("Track");
        String share = button("Share");
        String delete = button("Delete");
        run(delete);
        String confirm = button("Confirm");
        for (String action : List.of("send", "clear", "track", "teleport")) {
            when(player.hasPermission("sd_smp.coords." + action)).thenReturn(false);
        }
        run("list Base");
        assertTrue(text().contains("Base"));
        assertFalse(text().contains("[Delete]") || text().contains("[Track]") || text().contains("[Share]"));
        assertNull(click(chat, "teleport"));
        run(track);
        run(share + "Alex");
        run(delete);
        run(confirm);
        verify(player, times(4)).sendMessage(contains("permission"));
        assertTrue(received.isEmpty());
        assertTrue(tasks.isEmpty());
        when(player.hasPermission("sd_smp.coords.clear")).thenReturn(true);
        when(player.hasPermission("sd_smp.coords.track")).thenReturn(true);
        PlayerCache.remove(player);
        run(confirm);
        run(track);
        run(delete);
        assertTrue(chat.isEmpty());
        assertTrue(tasks.isEmpty());
        assertTrue(saved().contains(path(arena, "Base")));
    }

    @Test
    void legacyNamesAreHandledLiterallyByListActions() throws IOException {
        run("set Other 25 64 7");
        for (String name : List.of("all", "here", "My Base", "--force")) {
            YamlConfiguration file = saved();
            file.set(path(arena, name + ".x"), 44);
            file.set(path(arena, name + ".y"), 73);
            file.set(path(arena, name + ".z"), 31);
            file.save(data.toFile());
            run("list all");
            chat.removeIf(line -> !line.toPlainText().contains(name + " ["));
            String track = button("Track");
            String share = button("Share");
            String delete = button("Delete");
            run(track);
            assertEquals(name, PlayerCache.get(player).getTracker().getTarget().name());
            assertEquals(List.of("Alex"), complete(share));
            received.clear();
            run(share + "Alex");
            assertTrue(received.get(0).toPlainText().contains(name + " [44 73 31]"));
            run(delete);
            run(button("Confirm"));
            assertFalse(saved().contains(path(arena, name)));
            assertTrue(saved().contains(path(arena, "Other")));
        }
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
    void sortingSpansWorldsAndPagesWithoutRewritingPlayerData() throws IOException {
        run("set Zulu 1 64 2");
        run("set Bravo 1 64 2 overworld");
        run("set alpha 1 64 2 nether");
        run("set charlie 1 64 2");
        String before = Files.readString(data);
        run("list all");
        assertTrue(text().contains("alpha") && text().indexOf("alpha") < text().indexOf("Bravo"));
        assertFalse(text().contains("Zulu"));
        run(click(chat, "list"));
        assertTrue(text().contains("charlie") && text().indexOf("charlie") < text().indexOf("Zulu"));
        assertEquals(List.of("all", "alpha", "Bravo", "charlie", "Zulu"), complete("list "));
        assertEquals(before, Files.readString(data));
        assertTrue(before.indexOf("Zulu") < before.indexOf("charlie"));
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
        PlayerCache.remove(alex);
        manager.onCommand(alex, command, "coords", link.split(" "));
        verify(alex, times(1)).teleport(any(Location.class));
    }

    @Test
    void historyNavigatesExactDeparturesAndDiscardsOnlyTheSuccessfulNewBranch() {
        AtomicReference<Location> position = new AtomicReference<>(new Location(arena, -0.2, 70.2, 4.8, 23, -9));
        Location origin = position.get();
        when(player.getLocation()).thenAnswer(call -> position.get().clone());
        when(player.teleport(any(Location.class))).thenAnswer(call -> {
            position.set(call.getArgument(0));
            return true;
        });
        run("teleport");
        verify(player).sendMessage(contains("no teleport history"));
        assertTrue(complete("teleport ").isEmpty());
        run("set Base 5 64 7 overworld");
        run(click(chat, "teleport"));
        Location base = new Location(main, 5.5, 64, 7.5, 23, -9);
        assertEquals(base, position.get());
        run("set Mine 8 55 6 nether");
        run(click(chat, "teleport"));
        Location mine = position.get();
        assertEquals(List.of("back"), complete("teleport "));
        run("teleport");
        assertTrue(text().contains("Page 1 of 2"));
        assertTrue(text().indexOf("Mine") < text().indexOf("Base"));
        String mineVisit = click(chat, "teleport");
        run("teleport 2");
        assertTrue(text().contains("Departure"));
        run(click(chat, "teleport"));
        assertEquals(origin, position.get());
        assertEquals(List.of("forward"), complete("teleport "));
        run("teleport forward");
        assertEquals(base, position.get());
        assertEquals(List.of("back", "forward"), complete("teleport "));
        run(mineVisit);
        assertEquals(mine, position.get());
        run("teleport back");
        assertEquals(base, position.get());
        run("set New 9 64 9 overworld");
        String branch = click(chat, "teleport");
        doReturn(false).when(player).teleport(any(Location.class));
        run(branch);
        run("teleport back");
        assertEquals(List.of("back", "forward"), complete("teleport "));
        assertEquals("Base", PlayerCache.get(player).getTeleportHistory().relative(0).location().name());
        doReturn(true).when(player).teleport(any(Location.class));
        run(branch);
        assertEquals(List.of("back"), complete("teleport "));
        run(mineVisit);
        verify(player).sendMessage(contains("invalid or expired"));
        run("teleport forward");
        verify(player).sendMessage(contains("no later location"));
    }

    @Test
    void walkingAddsADepartureAndOldLinksExpireWithoutChangingTheHistoryCursor() {
        TeleportHistory history = PlayerCache.get(player).getTeleportHistory();
        CoordLocation start = CoordLocation.at("Departure", player.getLocation());
        CoordLocation camp = CoordLocation.at("Camp", new Location(main, 5.5, 70, 8.5));
        CoordLocation walked = CoordLocation.at("Departure", new Location(main, 6.25, 70, 8.5, 91, 12));
        CoordLocation cave = CoordLocation.at("Cave", new Location(main, 6.5, 25, 9.5));
        history.record(start, camp);
        UUID oldest = history.relative(-1).id();
        history.record(walked, cave);
        assertEquals(walked, history.relative(-1).location());
        assertEquals(camp, history.relative(-2).location());
        UUID click = history.createClick(camp);
        for (int i = 0; i < 256; i++) history.createClick(cave);
        assertNull(history.getClick(click));
        assertEquals(start, history.find(oldest).location());
        for (int i = 0; i < 50; i++) {
            history.record(cave, camp);
            history.record(camp, cave);
        }
        assertEquals(100, history.getVisits().size());
        assertNull(history.find(oldest));
        assertEquals(cave, history.relative(0).location());
        assertEquals(camp, history.relative(-99).location());
        assertNull(history.relative(-100));
        assertNull(history.relative(1));
    }

    @Test
    void backRechecksPermissionWorldAndBorderAndLogoutExpiresHistory() {
        run("set Town 10 70 10 overworld");
        run(click(chat, "teleport"));
        run("teleport");
        String visit = click(chat, "teleport");
        manager.onCommand(alex, command, "coords", visit.split(" "));
        verify(alex, never()).teleport(any(Location.class));
        when(player.hasPermission("sd_smp.coords.teleport")).thenReturn(false);
        assertTrue(complete("teleport ").isEmpty());
        run("teleport back");
        when(player.hasPermission("sd_smp.coords.teleport")).thenReturn(true);
        worlds.remove(arena);
        run("teleport back");
        worlds.add(arena);
        when(arena.getWorldBorder().isInside(any())).thenReturn(false);
        run("teleport back");
        assertEquals(List.of("back"), complete("teleport "));
        PlayerCache.remove(player);
        run(visit);
        assertTrue(complete("teleport ").isEmpty());
        verify(player, times(1)).teleport(any(Location.class));
    }

    @Test
    void tracksOnlyForViewerRepeatsAndStopsWithinThreeDimensionalRadius() throws IOException {
        Location start = new Location(arena, 0.5, 70, 0.5);
        when(player.getLocation()).thenReturn(start);
        run("set A&B 12 70 0");
        String before = Files.readString(data);
        run("track A&B");
        CoordTracker tracker = PlayerCache.get(player).getTracker();
        assertEquals("A&B", tracker.getTarget().name());
        assertEquals("Tracking A&B [12 70 0] in SnowyMountainArena (Overworld)", bars.get(0).toPlainText());
        assertTrue(bars.get(0).toLegacyText().contains("§aSnowyMountainArena (Overworld)"));
        Runnable tick = ticks.get(0);
        for (int i = 0; i < 20; i++) tick.run();
        verify(player, times(22)).spawnParticle(eq(Particle.REDSTONE), doubleThat(x -> x > 0.5 && x <= 6.5),
                eq(70.9), eq(0.5), eq(1), eq(0.0), eq(0.0), eq(0.0), eq(0.0), any(Particle.DustOptions.class));
        verify(alex, never()).spawnParticle(any(), anyDouble(), anyDouble(), anyDouble(), anyInt(),
                anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(Particle.DustOptions.class));
        assertEquals(3, bars.size());
        when(player.getLocation()).thenReturn(new Location(arena, 12.5, 74, 0.5));
        tick.run();
        assertNotNull(tracker.getTarget());
        ConfigManager.coordsTrackingRadius = 4;
        tick.run();
        assertNull(tracker.getTarget());
        verify(tasks.get(0)).cancel();
        assertEquals("", bars.get(bars.size() - 1).toPlainText());
        assertTrue(text().contains("Reached"));
        assertEquals(before, Files.readString(data));
    }

    @Test
    void trackOnlyUsesCurrentWorldAndClearsOnWorldChange() {
        run("set Hut 50 70 4 nether");
        run("set Hut 60 70 4");
        run("set Hut 70 70 4 overworld");
        run("set Fortress 65 70 4 nether");
        run("set Bridge 80 70 4");
        run("set stop 80 70 4 nether");
        CoordTracker tracker = PlayerCache.get(player).getTracker();
        assertEquals(List.of("stop", "Bridge", "Hut"), complete("track "));
        assertEquals(List.of("overworld"), complete("track Hut "));
        assertEquals(List.of("SnowyMountainArena"), complete("track Hut overworld "));
        run("track Fortress");
        assertNull(tracker.getTarget());
        run("track Hut");
        assertEquals(arena.getUID(), tracker.getTarget().worldId());
        assertEquals(60.5, tracker.getTarget().x());
        run("track Missing");
        run("track Hut overworld missing");
        run("track Hut overworld Test");
        run("track Hut nether");
        assertEquals(1, tasks.size());
        assertEquals(arena.getUID(), tracker.getTarget().worldId());
        run("track Bridge");
        verify(tasks.get(0)).cancel();
        assertEquals("Bridge", tracker.getTarget().name());
        when(player.getWorld()).thenReturn(main);
        Events.onPlayerChangedWorld(new PlayerChangedWorldEvent(player, arena));
        assertNull(tracker.getTarget());
        verify(tasks.get(1)).cancel();
        assertEquals("", bars.get(2).toPlainText());
        when(player.getWorld()).thenReturn(worlds.get(2));
        when(player.getLocation()).thenReturn(new Location(worlds.get(2), 5.5, 70, 4.5));
        run("track stop nether");
        assertTrue(bars.get(3).toLegacyText().contains("§cTest_nether (Nether)"));
        assertEquals("stop", tracker.getTarget().name());
        run("track stop");
        verify(tasks.get(2)).cancel();
        assertNull(tracker.getTarget());
        run("track stop");
        verify(player).sendMessage(contains("aren't tracking"));
    }

    @Test
    void trackingChecksPermissionAndCleansUpOnLogoutAndShutdown() {
        run("set Far 50 75 0");
        run("set Near here");
        run("track Near");
        assertTrue(tasks.isEmpty());
        run("track Far");
        CoordTracker tracker = PlayerCache.get(player).getTracker();
        when(player.hasPermission("sd_smp.coords.track")).thenReturn(false);
        ticks.get(0).run();
        assertNull(tracker.getTarget());
        verify(tasks.get(0)).cancel();
        run("track Far");
        assertTrue(complete("track ").isEmpty());
        assertFalse(complete("tr").contains("track"));
        assertNull(tracker.getTarget());
        when(player.hasPermission("sd_smp.coords.track")).thenReturn(true);
        run("track Far");
        PlayerCache.remove(player);
        verify(tasks.get(1)).cancel();
        assertNull(PlayerCache.get(player).getTracker().getTarget());
        run("track Far");
        PlayerCache.clear();
        verify(tasks.get(2)).cancel();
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

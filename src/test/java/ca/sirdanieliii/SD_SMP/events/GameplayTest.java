package ca.sirdanieliii.SD_SMP.events;

import ca.sirdanieliii.SD_SMP.SD_SMP;
import ca.sirdanieliii.SD_SMP.commands.Wand;
import ca.sirdanieliii.SD_SMP.commands.subcommands.death.deathKDR;
import ca.sirdanieliii.SD_SMP.commands.subcommands.death.deathKills;
import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigPlayer;
import ca.sirdanieliii.SD_SMP.items.ItemManager;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Score;
import org.bukkit.scoreboard.Scoreboard;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GameplayTest {
    @TempDir Path folder;
    private final SD_SMP instance = mock(SD_SMP.class);
    private final BukkitScheduler scheduler = mock(BukkitScheduler.class);
    private MockedStatic<Bukkit> bukkit;
    private MockedStatic<SD_SMP> plugin;
    private Player alex, sam;
    private ItemStack originalWand;

    @BeforeEach
    void setup() {
        bukkit = mockStatic(Bukkit.class);
        plugin = mockStatic(SD_SMP.class);
        plugin.when(SD_SMP::getThisPlugin).thenReturn(instance);
        when(instance.getDataFolder()).thenReturn(folder.toFile());
        Logger logger = mock(Logger.class);
        when(instance.getLogger()).thenReturn(logger);
        bukkit.when(Bukkit::getLogger).thenReturn(logger);
        when(instance.getResource(anyString())).thenAnswer(call -> getClass().getResourceAsStream("/" + call.getArgument(0)));
        bukkit.when(Bukkit::getScheduler).thenReturn(scheduler);
        alex = player("Alex");
        sam = player("Sam");
        assertTrue(ConfigManager.reloadConfigs());
        ConfigManager.lightningOnPlayerKill = false;
        originalWand = ItemManager.wand;
    }

    @Test
    void incompleteSignColoursStayLiteralWithoutBreakingOtherLines() {
        String[] lines = {"&", "&aGreen &", "&#12 &bBlue", "&#ABCxyz &#00aBFFHex"};
        SignChangeEvent event = new SignChangeEvent(mock(Block.class), alex, lines.clone());
        new Events().onSignChange(event);
        assertArrayEquals(new String[]{"&", "§aGreen &", "&#12 §bBlue",
                "&#ABCxyz " + net.md_5.bungee.api.ChatColor.of("#00aBFF") + "Hex"}, event.getLines());

        ConfigManager.signColourCodeSupport = false;
        SignChangeEvent disabled = new SignChangeEvent(mock(Block.class), alex, lines.clone());
        new Events().onSignChange(disabled);
        assertArrayEquals(lines, disabled.getLines());
    }

    private Player player(String name) {
        Player player = mock(Player.class);
        when(player.getName()).thenReturn(name);
        when(player.getDisplayName()).thenReturn(name);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        return player;
    }

    @AfterEach
    void close() {
        ItemManager.wand = originalWand;
        bukkit.close();
        plugin.close();
    }

    private void die(Player killer) {
        PlayerDeathEvent event = mock(PlayerDeathEvent.class);
        when(event.getEntity()).thenReturn(sam);
        when(sam.getKiller()).thenReturn(killer);
        Events.onPlayerDeathEvent(event);
    }

    @Test
    void creditsTheKillerAndReconcilesAfterBukkitAdvancesDeaths() {
        die(alex);
        assertEquals(1, new ConfigPlayer(alex).getConfig().getInt("kills"));
        ConfigPlayer victim = new ConfigPlayer(sam);
        assertEquals(0, victim.getConfig().getInt("kills"));
        assertEquals(1, victim.getConfig().getInt("death_by_player"));
        victim.getConfig().set("unrelated", 37);
        assertTrue(victim.save());

        ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTask(eq(instance), task.capture());
        when(sam.getStatistic(Statistic.DEATHS)).thenReturn(1);
        task.getValue().run();
        assertEquals(1, new ConfigPlayer(sam).getConfig().getInt("death_total"));

        die(null);
        verify(scheduler, times(2)).runTask(eq(instance), task.capture());
        when(sam.getStatistic(Statistic.DEATHS)).thenReturn(2);
        task.getValue().run();
        var result = new ConfigPlayer(sam).getConfig();
        assertEquals(2, result.getInt("death_total"));
        assertEquals(1, result.getInt("death_by_nonplayer"));
        assertEquals(1, result.getInt("death_by_player"));
        assertEquals(37, result.getInt("unrelated"));
    }

    @Test
    void zeroKillsAndExactlyHalfARatioBothSendReplies() {
        when(alex.hasPermission("sd_smp.death.murders")).thenReturn(true);
        when(alex.hasPermission("sd_smp.death.kdr")).thenReturn(true);
        new deathKills().perform(alex, new String[]{"kills"});
        verify(alex).sendMessage(contains("not killed anybody"));
        ConfigPlayer config = new ConfigPlayer(alex);
        config.getConfig().set("kills", 1);
        config.getConfig().set("death_by_player", 2);
        assertTrue(config.save());
        new deathKDR().perform(alex, new String[]{"kdr"});
        verify(alex).sendMessage(contains(String.format("%.2f", 0.5)));
    }

    @Test
    void reloadCountsBadFilesWithoutSkippingOtherPlayers() throws Exception {
        bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(alex, sam));
        Path dir = Files.createDirectories(folder.resolve("playerdata"));
        Path file = dir.resolve(alex.getUniqueId() + ".yml");
        String future = "config-version: 999\n";
        Files.writeString(file, future);
        assertTrue(ConfigManager.reloadConfigs());
        assertEquals(1, ConfigManager.getFailedPlayerConfigs());
        assertEquals(future, Files.readString(file));
        assertTrue(Files.exists(dir.resolve(sam.getUniqueId() + ".yml")));
        Files.writeString(file, "config-version: 2\n");
        assertTrue(ConfigManager.reloadConfigs());
        assertEquals(0, ConfigManager.getFailedPlayerConfigs());
    }

    @Test
    void healthRefreshPreservesOtherObjectivesAndUsesTheCurrentLabel() {
        Scoreboard main = mock(Scoreboard.class);
        Scoreboard separate = mock(Scoreboard.class);
        when(alex.getScoreboard()).thenReturn(main);
        when(sam.getScoreboard()).thenReturn(separate);
        bukkit.when(Bukkit::getOnlinePlayers).thenReturn(List.of(alex, sam));
        when(scheduler.scheduleSyncRepeatingTask(eq(instance), any(Runnable.class), eq(0L), anyLong())).thenReturn(7);
        try {
            Scoreboards.reloadHealthScoreboard();
            ArgumentCaptor<Runnable> tick = ArgumentCaptor.forClass(Runnable.class);
            verify(scheduler).scheduleSyncRepeatingTask(eq(instance), tick.capture(), eq(0L), anyLong());
            Objective health = mock(Objective.class);
            Objective other = mock(Objective.class);
            Score entry = mock(Score.class);
            when(entry.isScoreSet()).thenReturn(true);
            when(health.getScore(anyString())).thenReturn(entry);
            when(other.getScore(anyString())).thenReturn(entry);
            when(main.getObjective("sd_smp_health")).thenReturn(health);
            when(separate.getObjective("sd_smp_health")).thenReturn(other);
            tick.getValue().run();
            when(separate.getObjective("sd_smp_health")).thenReturn(other, (Objective) null);
            when(separate.registerNewObjective("sd_smp_health", "dummy", "LIVES")).thenReturn(other);
            ConfigManager.healthUnderNameText = "LIVES";
            Scoreboards.clearPlayerHealthObjective(alex);
            verify(health).unregister();
            verify(other).unregister();
            verify(other).setDisplaySlot(DisplaySlot.BELOW_NAME);
            verify(main, never()).resetScores(anyString());
            verify(separate, never()).resetScores(anyString());
        } finally {
            Scoreboards.disableHealthScoreboard();
        }
    }

    @Test
    void consoleAndFullInventoryGetAnErrorWithoutASummon() {
        Command command = mock(Command.class);
        when(command.getName()).thenReturn("wand");
        CommandSender console = mock(CommandSender.class);
        Wand wand = new Wand();
        assertTrue(wand.onCommand(console, command, "wand", new String[0]));
        verify(console).sendMessage(ConfigManager.errorMessage("player_only"));

        ItemManager.wand = mock(ItemStack.class);
        ItemStack copy = mock(ItemStack.class);
        when(ItemManager.wand.clone()).thenReturn(copy);
        PlayerInventory inventory = mock(PlayerInventory.class);
        when(alex.getInventory()).thenReturn(inventory);
        when(alex.hasPermission("sd_smp.god.wand")).thenReturn(true);
        HashMap<Integer, ItemStack> leftovers = new HashMap<>();
        leftovers.put(0, copy);
        when(inventory.addItem(copy)).thenReturn(leftovers);
        assertTrue(wand.onCommand(alex, command, "wand", new String[0]));
        verify(alex).sendMessage(ConfigManager.errorMessage("wand_inventory_full"));
        bukkit.verify(() -> Bukkit.broadcastMessage(anyString()), never());
    }

    private ItemStack equipWand() {
        ItemManager.wand = mock(ItemStack.class);
        ItemStack held = mock(ItemStack.class);
        when(held.isSimilar(ItemManager.wand)).thenReturn(true);
        PlayerInventory inventory = mock(PlayerInventory.class);
        when(alex.getInventory()).thenReturn(inventory);
        when(inventory.getItemInMainHand()).thenReturn(held);
        return held;
    }

    private PlayerInteractEvent wandClick(ItemStack held, Action action, EquipmentSlot hand) {
        PlayerInteractEvent use = mock(PlayerInteractEvent.class);
        when(use.getPlayer()).thenReturn(alex);
        when(use.getItem()).thenReturn(held);
        when(use.getHand()).thenReturn(hand);
        when(use.getAction()).thenReturn(action);
        return use;
    }

    @Test
    void wandSmiteReplacesOnlyThisDeathAndDoesNotCreditAnEarlierAttacker() {
        PlayerInteractEvent use = wandClick(equipWand(), Action.RIGHT_CLICK_AIR, EquipmentSlot.HAND);
        World world = mock(World.class);
        Location location = new Location(world, 5, 64, 1);
        when(alex.getWorld()).thenReturn(world);
        when(alex.getLocation()).thenReturn(location);
        when(alex.getDisplayName()).thenReturn("nickname");
        when(alex.getKiller()).thenReturn(sam);
        ConfigManager.lightningOnPlayerKill = true;
        PlayerDeathEvent death = mock(PlayerDeathEvent.class);
        when(death.getEntity()).thenReturn(alex);
        doAnswer(call -> {
            Events.onWandDeath(death);
            Events.onPlayerDeathEvent(death);
            return null;
        }).when(alex).setHealth(0);

        Events.powers(use);
        verify(use).setCancelled(true);
        verify(world).strikeLightningEffect(location);
        verifyNoMoreInteractions(world);
        verify(alex).setHealth(0);
        verify(death).setDeathMessage("God looked upon Alex and said, 'aw hell naw.'");
        assertEquals(0, new ConfigPlayer(sam).getConfig().getInt("kills"));
        ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).runTask(eq(instance), task.capture());
        when(alex.getStatistic(Statistic.DEATHS)).thenReturn(1);
        task.getValue().run();
        assertEquals(1, new ConfigPlayer(alex).getConfig().getInt("death_by_nonplayer"));

        PlayerDeathEvent later = mock(PlayerDeathEvent.class);
        when(later.getEntity()).thenReturn(alex);
        Events.onWandDeath(later);
        verify(later, never()).setDeathMessage(any());
    }

    @Test
    void unauthorizedMeleeSmitesTheWielderAndCancelsTheHit() {
        equipWand();
        World world = mock(World.class);
        when(alex.getWorld()).thenReturn(world);
        when(alex.getLocation()).thenReturn(new Location(world, 1, 65, 1));
        EntityDamageByEntityEvent hit = mock(EntityDamageByEntityEvent.class);
        when(hit.getCause()).thenReturn(DamageCause.ENTITY_ATTACK);
        when(hit.getDamager()).thenReturn(alex);
        Events.onWandHit(hit);
        verify(hit).setCancelled(true);
        verify(world).strikeLightningEffect(alex.getLocation());
        verify(alex).setHealth(0);
    }

    @Test
    void nonUseAndAuthorizedAttacksNeverSmite() {
        ItemStack held = equipWand();
        Events.powers(wandClick(held, Action.PHYSICAL, EquipmentSlot.HAND));
        Events.powers(wandClick(held, Action.RIGHT_CLICK_AIR, EquipmentSlot.OFF_HAND));
        Events.powers(wandClick(mock(ItemStack.class), Action.LEFT_CLICK_AIR, EquipmentSlot.HAND));
        EntityDamageByEntityEvent hit = mock(EntityDamageByEntityEvent.class);
        when(hit.getDamager()).thenReturn(alex);
        when(hit.getCause()).thenReturn(DamageCause.THORNS);
        Events.onWandHit(hit);
        when(alex.hasPermission("sd_smp.god.wand")).thenReturn(true);
        when(hit.getCause()).thenReturn(DamageCause.ENTITY_ATTACK);
        Events.onWandHit(hit);
        verify(hit, never()).setCancelled(true);
        verify(alex, never()).setHealth(anyDouble());
    }

    @Test
    void deniedWandCommandDoesNotSmite() {
        new Wand().onCommand(alex, mock(Command.class), "wand", new String[0]);
        verify(alex).sendMessage(ConfigManager.errorMessage("permission"));
        verify(alex, never()).setHealth(anyDouble());
    }

    @Test
    void debrisUsesItsOwnConfiguredMessage() {
        ConfigManager.disableMiningNetherite = true;
        ConfigManager.generalMsgs.put("disable_mining_netherite", "Mining blocked");
        Block block = mock(Block.class);
        when(block.getType()).thenReturn(Material.ANCIENT_DEBRIS);
        when(alex.getGameMode()).thenReturn(GameMode.SURVIVAL);
        BlockBreakEvent event = new BlockBreakEvent(block, alex);
        Events.disableNetheriteMining(event);
        assertTrue(event.isCancelled());
        verify(alex).sendMessage(contains("Mining blocked"));
    }
}

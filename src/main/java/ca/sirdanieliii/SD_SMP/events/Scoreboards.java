package ca.sirdanieliii.SD_SMP.events;

import ca.sirdanieliii.SD_SMP.SD_SMP;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.healthUnderNameText;
import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.healthUnderNameUpdate;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClr;

public final class Scoreboards {
    private static final String OBJ_NAME = "sd_smp_health";
    private static final String OBJ_CRITERIA = "dummy";
    // A minigame may switch a viewer back to an earlier scoreboard.
    private static final Set<Scoreboard> boards = Collections.newSetFromMap(new WeakHashMap<>());
    private static int taskID = -1;

    public static void reloadHealthScoreboard() {
        disableHealthScoreboard();
        taskID = Bukkit.getScheduler().scheduleSyncRepeatingTask(SD_SMP.getThisPlugin(),
                Scoreboards::tick, 0L, healthUnderNameUpdate);
    }

    public static void disableHealthScoreboard() {
        if (taskID != -1) {
            Bukkit.getScheduler().cancelTask(taskID);
            taskID = -1;
        }

        // The main board may have persisted across restarts with no players online.
        ScoreboardManager manager = Bukkit.getScoreboardManager();
        if (manager != null) boards.add(manager.getMainScoreboard());
        for (Player viewer : Bukkit.getOnlinePlayers()) boards.add(viewer.getScoreboard());
        for (Scoreboard board : boards) {
            Objective obj = board.getObjective(OBJ_NAME);
            if (obj != null) obj.unregister();
        }
        boards.clear();
    }

    private static void tick() {
        updateHealth(null);
    }

    private static void updateHealth(Player leaving) {
        Map<String, Integer> healthNow = new HashMap<>();
        Set<Scoreboard> active = new HashSet<>();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.equals(leaving)) continue;
            healthNow.put(player.getName(), (int) Math.ceil(player.getHealth()));
            active.add(player.getScoreboard());
        }

        boards.addAll(active);
        for (Scoreboard board : active) {
            Objective obj = board.getObjective(OBJ_NAME);
            if (obj == null) {
                obj = board.registerNewObjective(OBJ_NAME, OBJ_CRITERIA, translateMsgClr(healthUnderNameText));
                obj.setDisplaySlot(DisplaySlot.BELOW_NAME);
            }
            for (Map.Entry<String, Integer> entry : healthNow.entrySet()) {
                obj.getScore(entry.getKey()).setScore(entry.getValue());
            }
        }
    }

    public static void clearPlayerHealthObjective(Player player) {
        if (taskID == -1) return;

        // Spigot 1.18 resetScores removes the entry from every objective. Rebuild only ours.
        for (Scoreboard board : boards) {
            Objective obj = board.getObjective(OBJ_NAME);
            if (obj != null && obj.getScore(player.getName()).isScoreSet()) obj.unregister();
        }
        updateHealth(player);
    }
}

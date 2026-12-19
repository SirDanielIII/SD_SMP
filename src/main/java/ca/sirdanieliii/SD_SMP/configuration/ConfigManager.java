package ca.sirdanieliii.SD_SMP.configuration;

import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigErrors;
import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigMain;
import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigMessages;
import ca.sirdanieliii.SD_SMP.configuration.configs.ConfigPlayer;
import ca.sirdanieliii.SD_SMP.coords.CoordsUtility;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClr;

public class ConfigManager {

    public static final String BLOCK_FOOTER = "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━";
    public static String pluginName;
    public static String cmdHeader;
    public static String[] motd = new String[2];
    public static boolean motdEnable;
    public static List<String> welcome = new ArrayList<>();
    public static boolean welcomeEnable;
    public static int welcomeFadeIn;
    public static int welcomeStay;
    public static int welcomeFadeOut;
    public static int linesPerPaginatedChat;
    public static double coordsTrackingRadius = 3.0;
    public static boolean signColourCodeSupport;
    public static boolean customJoinMessages;
    public static boolean customJoinMessagesSmileyFace;
    public static String customJoinMessagesClr;
    public static boolean customQuitMessages;
    public static String customQuitMessagesClr;
    public static boolean customSleepMessages;
    public static String customSleepMessagesClr;
    public static boolean lightningOnPlayerKill;
    public static boolean disableNetherPortal;
    public static boolean disableEndPortal;
    public static boolean disableMiningNetherite;
    public static boolean disableSmithingTable;
    public static boolean craftNetheriteTools;
    public static boolean craftNetheriteArmour;
    public static boolean elytraFlightOverworld;
    public static boolean elytraFlightNether;
    public static boolean elytraFlightTheEnd;
    public static boolean healthUnderName;
    public static String healthUnderNameText;
    public static int healthUnderNameUpdate;
    public static List<String> joinMessages = new ArrayList<>();
    public static List<String> quitMessages = new ArrayList<>();
    public static List<String> sleepMessages = new ArrayList<>();
    public static List<String> describeKill = new ArrayList<>();
    public static List<String> describeDeath = new ArrayList<>();
    public static String errorHeader;
    public static String errorClr;
    public static Map<String, String> generalMsgs = new HashMap<>();
    private static int failedPlayerConfigs;

    public static boolean setupPlayerConfig(Player player) {
        return new ConfigPlayer(player).update();
    }

    public static int getFailedPlayerConfigs() {
        return failedPlayerConfigs;
    }

    public static boolean reloadConfigs() {
        failedPlayerConfigs = 0;
        ConfigMain config = new ConfigMain();
        ConfigErrors errorMsgs = new ConfigErrors();
        if (!config.update() || !errorMsgs.update()) return false;
        // The v1 upgrade may have just created messages.yml. Read it after that succeeds.
        ConfigMessages customMsgs = new ConfigMessages();
        if (!customMsgs.update()) return false;

        loadConfigValues(config);
        loadErrorMessages(errorMsgs);
        loadCustomMessages(customMsgs);
        CoordsUtility.loadMainWorldName(Path.of("server.properties"));
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!setupPlayerConfig(player)) failedPlayerConfigs++;
        }
        return true;
    }

    private static void loadConfigValues(ConfigMain config) {
        motd[0] = config.getConfig().getString("motd.line_1");
        motd[1] = config.getConfig().getString("motd.line_2");
        motdEnable = config.getConfig().getBoolean("motd.enabled");

        welcome.clear();
        welcome.add(config.getConfig().getString("welcome.title"));
        welcome.add(config.getConfig().getString("welcome.subtitle"));
        welcomeEnable = config.getConfig().getBoolean("welcome.enabled");
        welcomeFadeIn = config.getConfig().getInt("welcome.fade_in");
        welcomeStay = config.getConfig().getInt("welcome.stay");
        welcomeFadeOut = config.getConfig().getInt("welcome.fade_out");

        linesPerPaginatedChat = config.getConfig().getInt("lines_per_paginated_chat");
        double radius = config.getConfig().getDouble("coords_tracking_radius");
        coordsTrackingRadius = Double.isFinite(radius) && radius > 0 ? radius : 3.0;
        signColourCodeSupport = config.getConfig().getBoolean("sign_colour_codes");

        pluginName = config.getConfig().getString("name");
        cmdHeader = config.getConfig().getString("cmd_header");

        customJoinMessages = config.getConfig().getBoolean("custom-join-messages-enable");
        customJoinMessagesClr = config.getConfig().getString("custom-join-messages-clr");
        customJoinMessagesSmileyFace = config.getConfig().getBoolean("custom-join-messages-smiley-face");
        customQuitMessages = config.getConfig().getBoolean("custom-quit-messages-enable");
        customQuitMessagesClr = config.getConfig().getString("custom-quit-messages-clr");
        customSleepMessages = config.getConfig().getBoolean("custom-sleep-messages-enable");
        customSleepMessagesClr = config.getConfig().getString("custom-sleep-messages-clr");

        lightningOnPlayerKill = config.getConfig().getBoolean("lightning_on_player_kill");
        disableNetherPortal = config.getConfig().getBoolean("disable_nether_portal");
        disableEndPortal = config.getConfig().getBoolean("disable_end_portal");
        disableMiningNetherite = config.getConfig().getBoolean("disable_mining_netherite");
        disableSmithingTable = config.getConfig().getBoolean("disable_smithing_table");

        craftNetheriteTools = config.getConfig().getBoolean("disable_crafting_netherite_tools");
        craftNetheriteArmour = config.getConfig().getBoolean("disable_crafting_netherite_armour");

        elytraFlightOverworld = config.getConfig().getBoolean("elytra_flight.overworld");
        elytraFlightNether = config.getConfig().getBoolean("elytra_flight.nether");
        elytraFlightTheEnd = config.getConfig().getBoolean("elytra_flight.the_end");

        healthUnderName = config.getConfig().getBoolean("health_under_name.enabled");
        healthUnderNameText = config.getConfig().getString("health_under_name.text_after_health");
        healthUnderNameUpdate = config.getConfig().getInt("health_under_name.update_interval");
    }

    private static void loadErrorMessages(ConfigErrors errorMsgs) {
        errorHeader = errorMsgs.getConfig().getString("error_header");
        errorClr = errorMsgs.getConfig().getString("error_clr");

        generalMsgs.clear();
        for (String key : errorMsgs.getConfig().getKeys(false)) {
            generalMsgs.put(key, errorMsgs.getConfig().getString(key));
        }
    }

    private static void loadCustomMessages(ConfigMessages customMsgs) {
        joinMessages = customMsgs.getMessages("join_messages");
        quitMessages = customMsgs.getMessages("quit_messages");
        sleepMessages = customMsgs.getMessages("sleep_messages");
        describeKill = customMsgs.getMessages("describe_kill");
        describeDeath = customMsgs.getMessages("describe_death");
    }

    public static String errorMessage(String error) {
        return translateMsgClr(errorHeader + errorClr + " " + generalMsgs.get(error));
    }
}

package ca.sirdanieliii.SD_SMP.commands;

import ca.sirdanieliii.SD_SMP.items.ItemManager;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.errorMessage;
import static ca.sirdanieliii.SD_SMP.configuration.ConfigManager.generalMsgs;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClr;

public class Wand implements CommandExecutor {
    public static String cmdGroup() {
        return "wand";
    }

    public static String getDescription() {
        return "Summons a powerful wand of the Gods";
    }

    public static String getSyntax() {
        return generalMsgs.get("wand");
    }


    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(errorMessage("player_only"));
            return true;
        }
        if (!(player.hasPermission("sd_smp.god.wand"))) {
            player.sendMessage(errorMessage("permission"));
            return false;
        }
        if (cmd.getName().equalsIgnoreCase("wand")) {
            if (!player.getInventory().addItem(ItemManager.wand.clone()).isEmpty()) {
                player.sendMessage(errorMessage("wand_inventory_full"));
                return true;
            }
            Bukkit.broadcastMessage(translateMsgClr("&4&OA Wand of the Gods has been summoned..."));
            for (Player p : Bukkit.getOnlinePlayers()) p.playSound(player.getLocation(), Sound.AMBIENT_CAVE, 15, 25);
        }
        return true;
    }
}

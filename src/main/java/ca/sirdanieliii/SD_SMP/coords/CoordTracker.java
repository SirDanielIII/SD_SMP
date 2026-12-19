package ca.sirdanieliii.SD_SMP.coords;

import ca.sirdanieliii.SD_SMP.SD_SMP;
import ca.sirdanieliii.SD_SMP.configuration.ConfigManager;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

import static ca.sirdanieliii.SD_SMP.commands.CommandManager.cmdHeader;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClr;
import static ca.sirdanieliii.SD_SMP.utilities.Utilities.translateMsgClrComponent;

public final class CoordTracker {
    private static final Particle.DustOptions DUST = new Particle.DustOptions(Color.fromRGB(128, 225, 255), 0.75F);
    private CoordLocation target;
    private TextComponent actionBar;
    private BukkitTask task;
    private int frame;

    @Nullable
    public CoordLocation getTarget() {
        return target;
    }

    public void start(Player player, CoordLocation destination) {
        stop();
        target = destination;
        actionBar = new TextComponent("Tracking ");
        actionBar.addExtra(target.getComponent());
        frame = 0;
        update(player);
        if (target == null) return; // Already within the arrival radius.

        UUID id = player.getUniqueId();
        task = Bukkit.getScheduler().runTaskTimer(SD_SMP.getThisPlugin(), () -> {
            Player online = Bukkit.getPlayer(id);
            if (online == null) stop();
            else update(online);
        }, 2L, 2L);
    }

    public void stop() {
        if (task != null) task.cancel();
        task = null;
        target = null;
        actionBar = null;
    }

    public void stop(Player player) {
        stop();
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(""));
    }

    public void checkWorld(Player player) {
        if (target != null && !target.worldId().equals(player.getWorld().getUID())) {
            stop(player);
            player.sendMessage(translateMsgClr(cmdHeader("coords") + "&FStopped tracking because you changed worlds."));
        }
    }

    private void update(Player player) {
        checkWorld(player);
        if (target == null) return;
        if (!player.hasPermission("sd_smp.coords.track")) {
            stop(player);
            return;
        }
        Location here = player.getLocation();
        double dx = target.x() - here.getX();
        double dy = target.y() - here.getY();
        double dz = target.z() - here.getZ();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance <= ConfigManager.coordsTrackingRadius) {
            TextComponent message = translateMsgClrComponent(cmdHeader("coords") + "&FReached ");
            message.addExtra(target.getComponent());
            stop(player);
            player.spigot().sendMessage(message);
            return;
        }

        // Two small, viewer-only dots per step. Leave a second for the dust to fade between waves.
        if (frame < 10) {
            double step = Math.min(6.0, distance) / 20.0;
            for (int i = 1; i <= 2; i++) {
                double fraction = (frame * 2 + i) * step / distance;
                player.spawnParticle(Particle.REDSTONE, here.getX() + fraction * dx,
                        here.getY() + 0.9 + fraction * dy, here.getZ() + fraction * dz,
                        1, 0, 0, 0, 0, DUST);
            }
        }
        if (frame % 10 == 0) player.spigot().sendMessage(ChatMessageType.ACTION_BAR, actionBar);
        frame = (frame + 1) % 20;
    }
}

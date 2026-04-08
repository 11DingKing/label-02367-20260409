package com.money.listener;

import com.money.Money;
import com.money.manager.EconomyManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * 玩家事件监听器
 */
public class PlayerListener implements Listener {

    private final Money plugin;
    private final EconomyManager economyManager;

    public PlayerListener(Money plugin) {
        this.plugin = plugin;
        this.economyManager = plugin.getEconomyManager();
    }

    /**
     * 玩家加入服务器时自动创建账户
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        
        // 异步确保账户存在
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            economyManager.ensureAccount(player.getUniqueId(), player.getName());
        });
    }
}

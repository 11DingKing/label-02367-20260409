package com.money.vault;

import com.money.Money;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.plugin.ServicePriority;

import java.util.logging.Logger;

/**
 * Vault 集成钩子
 * 负责注册和注销 Vault 经济服务
 */
public class VaultHook {

    private final Money plugin;
    private final Logger logger;
    private VaultEconomyProvider economyProvider;
    private boolean hooked = false;

    public VaultHook(Money plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }

    /**
     * 尝试挂钩 Vault
     * @return 是否成功挂钩
     */
    public boolean hook() {
        // 检查 Vault 是否已安装
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            logger.info("[Vault] Vault 插件未安装, 跳过 Vault 集成");
            logger.info("[Vault] 如需与商店、领地等插件兼容, 请安装 Vault");
            return false;
        }

        try {
            // 创建经济提供者
            economyProvider = new VaultEconomyProvider(plugin);

            // 注册服务
            Bukkit.getServicesManager().register(
                Economy.class,
                economyProvider,
                plugin,
                ServicePriority.Highest
            );

            hooked = true;
            logger.info("[Vault] 成功注册为 Vault 经济提供者");
            logger.info("[Vault] Money 插件现在可以与所有支持 Vault 的插件兼容");
            return true;
        } catch (Exception e) {
            logger.warning("[Vault] Vault 集成失败: " + e.getMessage());
            return false;
        }
    }

    /**
     * 取消挂钩 Vault
     */
    public void unhook() {
        if (hooked && economyProvider != null) {
            Bukkit.getServicesManager().unregister(Economy.class, economyProvider);
            logger.info("[Vault] 已注销 Vault 经济服务");
            hooked = false;
        }
    }

    /**
     * 检查是否已挂钩
     */
    public boolean isHooked() {
        return hooked;
    }
}

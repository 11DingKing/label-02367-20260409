package com.money.vault;

import com.money.Money;
import com.money.manager.EconomyManager;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.OfflinePlayer;

import java.util.Collections;
import java.util.List;

/**
 * Vault Economy 接口实现
 * 使 Money 插件兼容所有支持 Vault 的插件（商店、领地等）
 */
public class VaultEconomyProvider implements Economy {

    private final Money plugin;
    private final EconomyManager economyManager;

    public VaultEconomyProvider(Money plugin) {
        this.plugin = plugin;
        this.economyManager = plugin.getEconomyManager();
    }

    @Override
    public boolean isEnabled() {
        return plugin.isEnabled();
    }

    @Override
    public String getName() {
        return "Money";
    }

    @Override
    public boolean hasBankSupport() {
        return false; // 不支持银行功能
    }

    @Override
    public int fractionalDigits() {
        return 2; // 支持两位小数
    }

    @Override
    public String format(double amount) {
        return economyManager.formatBalance(amount) + " " + economyManager.getCurrencyName();
    }

    @Override
    public String currencyNamePlural() {
        return economyManager.getCurrencyName();
    }

    @Override
    public String currencyNameSingular() {
        return economyManager.getCurrencyName();
    }

    // ==================== 账户操作 ====================

    @Override
    public boolean hasAccount(OfflinePlayer player) {
        return economyManager.hasAccount(player.getUniqueId());
    }

    @Override
    public boolean hasAccount(String playerName) {
        return economyManager.hasAccount(playerName);
    }

    @Override
    public boolean hasAccount(OfflinePlayer player, String worldName) {
        return hasAccount(player); // 不区分世界
    }

    @Override
    public boolean hasAccount(String playerName, String worldName) {
        return hasAccount(playerName); // 不区分世界
    }

    @Override
    public boolean createPlayerAccount(OfflinePlayer player) {
        return economyManager.createAccount(player.getUniqueId(), player.getName());
    }

    @Override
    public boolean createPlayerAccount(String playerName) {
        // 需要 UUID，尝试从离线玩家获取
        OfflinePlayer player = plugin.getServer().getOfflinePlayer(playerName);
        return createPlayerAccount(player);
    }

    @Override
    public boolean createPlayerAccount(OfflinePlayer player, String worldName) {
        return createPlayerAccount(player); // 不区分世界
    }

    @Override
    public boolean createPlayerAccount(String playerName, String worldName) {
        return createPlayerAccount(playerName); // 不区分世界
    }

    // ==================== 余额操作 ====================

    @Override
    public double getBalance(OfflinePlayer player) {
        return economyManager.getBalance(player.getUniqueId());
    }

    @Override
    public double getBalance(String playerName) {
        return economyManager.getBalance(playerName);
    }

    @Override
    public double getBalance(OfflinePlayer player, String worldName) {
        return getBalance(player); // 不区分世界
    }

    @Override
    public double getBalance(String playerName, String worldName) {
        return getBalance(playerName); // 不区分世界
    }

    @Override
    public boolean has(OfflinePlayer player, double amount) {
        return economyManager.hasEnough(player.getUniqueId(), amount);
    }

    @Override
    public boolean has(String playerName, double amount) {
        return economyManager.hasEnough(playerName, amount);
    }

    @Override
    public boolean has(OfflinePlayer player, String worldName, double amount) {
        return has(player, amount); // 不区分世界
    }

    @Override
    public boolean has(String playerName, String worldName, double amount) {
        return has(playerName, amount); // 不区分世界
    }

    // ==================== 存取款操作 ====================

    @Override
    public EconomyResponse withdrawPlayer(OfflinePlayer player, double amount) {
        if (amount < 0) {
            return new EconomyResponse(0, getBalance(player), 
                EconomyResponse.ResponseType.FAILURE, "金额不能为负数");
        }
        
        if (!has(player, amount)) {
            return new EconomyResponse(0, getBalance(player), 
                EconomyResponse.ResponseType.FAILURE, "余额不足");
        }
        
        boolean success = economyManager.removeBalance(player.getUniqueId(), amount);
        if (success) {
            return new EconomyResponse(amount, getBalance(player), 
                EconomyResponse.ResponseType.SUCCESS, null);
        } else {
            return new EconomyResponse(0, getBalance(player), 
                EconomyResponse.ResponseType.FAILURE, "扣款失败");
        }
    }

    @Override
    public EconomyResponse withdrawPlayer(String playerName, double amount) {
        OfflinePlayer player = plugin.getServer().getOfflinePlayer(playerName);
        return withdrawPlayer(player, amount);
    }

    @Override
    public EconomyResponse withdrawPlayer(OfflinePlayer player, String worldName, double amount) {
        return withdrawPlayer(player, amount); // 不区分世界
    }

    @Override
    public EconomyResponse withdrawPlayer(String playerName, String worldName, double amount) {
        return withdrawPlayer(playerName, amount); // 不区分世界
    }

    @Override
    public EconomyResponse depositPlayer(OfflinePlayer player, double amount) {
        if (amount < 0) {
            return new EconomyResponse(0, getBalance(player), 
                EconomyResponse.ResponseType.FAILURE, "金额不能为负数");
        }
        
        // 确保账户存在
        if (!hasAccount(player)) {
            createPlayerAccount(player);
        }
        
        boolean success = economyManager.addBalance(player.getUniqueId(), amount);
        if (success) {
            return new EconomyResponse(amount, getBalance(player), 
                EconomyResponse.ResponseType.SUCCESS, null);
        } else {
            return new EconomyResponse(0, getBalance(player), 
                EconomyResponse.ResponseType.FAILURE, "存款失败");
        }
    }

    @Override
    public EconomyResponse depositPlayer(String playerName, double amount) {
        OfflinePlayer player = plugin.getServer().getOfflinePlayer(playerName);
        return depositPlayer(player, amount);
    }

    @Override
    public EconomyResponse depositPlayer(OfflinePlayer player, String worldName, double amount) {
        return depositPlayer(player, amount); // 不区分世界
    }

    @Override
    public EconomyResponse depositPlayer(String playerName, String worldName, double amount) {
        return depositPlayer(playerName, amount); // 不区分世界
    }

    // ==================== 银行功能（不支持）====================

    @Override
    public EconomyResponse createBank(String name, OfflinePlayer player) {
        return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED, 
            "Money 插件不支持银行功能");
    }

    @Override
    public EconomyResponse createBank(String name, String player) {
        return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED, 
            "Money 插件不支持银行功能");
    }

    @Override
    public EconomyResponse deleteBank(String name) {
        return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED, 
            "Money 插件不支持银行功能");
    }

    @Override
    public EconomyResponse bankBalance(String name) {
        return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED, 
            "Money 插件不支持银行功能");
    }

    @Override
    public EconomyResponse bankHas(String name, double amount) {
        return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED, 
            "Money 插件不支持银行功能");
    }

    @Override
    public EconomyResponse bankWithdraw(String name, double amount) {
        return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED, 
            "Money 插件不支持银行功能");
    }

    @Override
    public EconomyResponse bankDeposit(String name, double amount) {
        return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED, 
            "Money 插件不支持银行功能");
    }

    @Override
    public EconomyResponse isBankOwner(String name, OfflinePlayer player) {
        return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED, 
            "Money 插件不支持银行功能");
    }

    @Override
    public EconomyResponse isBankOwner(String name, String playerName) {
        return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED, 
            "Money 插件不支持银行功能");
    }

    @Override
    public EconomyResponse isBankMember(String name, OfflinePlayer player) {
        return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED, 
            "Money 插件不支持银行功能");
    }

    @Override
    public EconomyResponse isBankMember(String name, String playerName) {
        return new EconomyResponse(0, 0, EconomyResponse.ResponseType.NOT_IMPLEMENTED, 
            "Money 插件不支持银行功能");
    }

    @Override
    public List<String> getBanks() {
        return Collections.emptyList();
    }
}

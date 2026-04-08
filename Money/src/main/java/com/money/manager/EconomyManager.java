package com.money.manager;

import com.money.Money;
import com.money.config.ConfigManager;
import com.money.data.DatabaseManager;
import com.money.data.PlayerAccount;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.text.DecimalFormat;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * 经济管理器
 * 处理所有经济相关的业务逻辑
 */
public class EconomyManager {

    private final Money plugin;
    private final DatabaseManager databaseManager;
    private final ConfigManager configManager;
    private final DecimalFormat decimalFormat;
    private final Logger logger;

    public EconomyManager(Money plugin, DatabaseManager databaseManager) {
        this.plugin = plugin;
        this.databaseManager = databaseManager;
        this.configManager = plugin.getConfigManager();
        this.decimalFormat = new DecimalFormat("#,##0.00");
        this.logger = plugin.getLogger();
    }

    /**
     * 测试用构造函数
     */
    public EconomyManager(DatabaseManager databaseManager, ConfigManager configManager, Logger logger) {
        this.plugin = null;
        this.databaseManager = databaseManager;
        this.configManager = configManager;
        this.decimalFormat = new DecimalFormat("#,##0.00");
        this.logger = logger;
    }

    /**
     * 获取玩家余额
     */
    public double getBalance(UUID playerUUID) {
        if (playerUUID == null) {
            logger.warning("[Economy] getBalance: UUID 为空");
            return 0.0;
        }
        double balance = databaseManager.getBalance(playerUUID);
        logger.fine("[Economy] 获取余额 UUID=" + playerUUID + " Balance=" + balance);
        return balance;
    }

    /**
     * 通过玩家名获取余额
     */
    public double getBalance(String playerName) {
        if (playerName == null || playerName.isEmpty()) {
            logger.warning("[Economy] getBalance: 玩家名为空");
            return 0.0;
        }
        PlayerAccount account = databaseManager.getAccountByName(playerName);
        double balance = account != null ? account.getBalance() : 0.0;
        logger.fine("[Economy] 获取余额 Name=" + playerName + " Balance=" + balance);
        return balance;
    }

    /**
     * 设置玩家余额
     */
    public boolean setBalance(UUID playerUUID, double amount) {
        if (playerUUID == null) {
            logger.warning("[Economy] setBalance: UUID 为空");
            return false;
        }
        
        if (amount < 0) {
            logger.warning("[Economy] setBalance: 金额不能为负数 Amount=" + amount);
            return false;
        }
        
        double maxBalance = configManager.getMaxBalance();
        if (maxBalance > 0 && amount > maxBalance) {
            logger.info("[Economy] setBalance: 金额超过上限，调整为最大值 Original=" + amount + " Max=" + maxBalance);
            amount = maxBalance;
        }
        
        boolean success = databaseManager.setBalance(playerUUID, amount);
        logger.info("[Economy] 设置余额 UUID=" + playerUUID + " Amount=" + amount + " Success=" + success);
        return success;
    }

    /**
     * 通过玩家名设置余额
     */
    public boolean setBalance(String playerName, double amount) {
        if (playerName == null || playerName.isEmpty()) {
            logger.warning("[Economy] setBalance: 玩家名为空");
            return false;
        }
        
        PlayerAccount account = databaseManager.getAccountByName(playerName);
        if (account == null) {
            logger.warning("[Economy] setBalance: 账户不存在 Name=" + playerName);
            return false;
        }
        return setBalance(account.getUuid(), amount);
    }

    /**
     * 增加玩家余额
     */
    public boolean addBalance(UUID playerUUID, double amount) {
        if (playerUUID == null) {
            logger.warning("[Economy] addBalance: UUID 为空");
            return false;
        }
        
        if (amount <= 0) {
            logger.warning("[Economy] addBalance: 金额必须为正数 Amount=" + amount);
            return false;
        }
        
        double currentBalance = getBalance(playerUUID);
        double maxBalance = configManager.getMaxBalance();
        
        if (maxBalance > 0 && currentBalance + amount > maxBalance) {
            double adjustedAmount = maxBalance - currentBalance;
            if (adjustedAmount <= 0) {
                logger.warning("[Economy] addBalance: 已达到余额上限 Current=" + currentBalance + " Max=" + maxBalance);
                return false;
            }
            logger.info("[Economy] addBalance: 金额调整以符合上限 Original=" + amount + " Adjusted=" + adjustedAmount);
            amount = adjustedAmount;
        }
        
        boolean success = databaseManager.addBalance(playerUUID, amount);
        logger.info("[Economy] 增加余额 UUID=" + playerUUID + " Amount=" + amount + " Success=" + success);
        return success;
    }

    /**
     * 通过玩家名增加余额
     */
    public boolean addBalance(String playerName, double amount) {
        if (playerName == null || playerName.isEmpty()) {
            logger.warning("[Economy] addBalance: 玩家名为空");
            return false;
        }
        
        PlayerAccount account = databaseManager.getAccountByName(playerName);
        if (account == null) {
            logger.warning("[Economy] addBalance: 账户不存在 Name=" + playerName);
            return false;
        }
        return addBalance(account.getUuid(), amount);
    }

    /**
     * 扣除玩家余额
     */
    public boolean removeBalance(UUID playerUUID, double amount) {
        if (playerUUID == null) {
            logger.warning("[Economy] removeBalance: UUID 为空");
            return false;
        }
        
        if (amount <= 0) {
            logger.warning("[Economy] removeBalance: 金额必须为正数 Amount=" + amount);
            return false;
        }
        
        if (!hasEnough(playerUUID, amount)) {
            logger.warning("[Economy] removeBalance: 余额不足 UUID=" + playerUUID + " Required=" + amount);
            return false;
        }
        
        boolean success = databaseManager.removeBalance(playerUUID, amount);
        logger.info("[Economy] 扣除余额 UUID=" + playerUUID + " Amount=" + amount + " Success=" + success);
        return success;
    }

    /**
     * 通过玩家名扣除余额
     */
    public boolean removeBalance(String playerName, double amount) {
        if (playerName == null || playerName.isEmpty()) {
            logger.warning("[Economy] removeBalance: 玩家名为空");
            return false;
        }
        
        PlayerAccount account = databaseManager.getAccountByName(playerName);
        if (account == null) {
            logger.warning("[Economy] removeBalance: 账户不存在 Name=" + playerName);
            return false;
        }
        return removeBalance(account.getUuid(), amount);
    }

    /**
     * 检查余额是否足够
     */
    public boolean hasEnough(UUID playerUUID, double amount) {
        if (playerUUID == null || amount < 0) {
            return false;
        }
        boolean enough = getBalance(playerUUID) >= amount;
        logger.fine("[Economy] 检查余额 UUID=" + playerUUID + " Required=" + amount + " Enough=" + enough);
        return enough;
    }

    /**
     * 通过玩家名检查余额是否足够
     */
    public boolean hasEnough(String playerName, double amount) {
        if (playerName == null || playerName.isEmpty() || amount < 0) {
            return false;
        }
        return getBalance(playerName) >= amount;
    }

    /**
     * 转账
     */
    public boolean transfer(UUID from, UUID to, double amount) {
        if (from == null || to == null) {
            logger.warning("[Economy] transfer: UUID 为空 From=" + from + " To=" + to);
            return false;
        }
        
        if (amount <= 0) {
            logger.warning("[Economy] transfer: 金额必须为正数 Amount=" + amount);
            return false;
        }
        
        if (from.equals(to)) {
            logger.warning("[Economy] transfer: 不能转账给自己 UUID=" + from);
            return false;
        }
        
        double minTransaction = configManager.getMinTransaction();
        if (amount < minTransaction) {
            logger.warning("[Economy] transfer: 金额低于最小交易限制 Amount=" + amount + " Min=" + minTransaction);
            return false;
        }
        
        if (!hasEnough(from, amount)) {
            logger.warning("[Economy] transfer: 发送方余额不足 From=" + from + " Required=" + amount);
            return false;
        }
        
        boolean success = databaseManager.transfer(from, to, amount);
        logger.info("[Economy] 转账 From=" + from + " To=" + to + " Amount=" + amount + " Success=" + success);
        return success;
    }

    /**
     * 检查账户是否存在
     */
    public boolean hasAccount(UUID playerUUID) {
        if (playerUUID == null) {
            return false;
        }
        return databaseManager.accountExists(playerUUID);
    }

    /**
     * 通过玩家名检查账户是否存在
     */
    public boolean hasAccount(String playerName) {
        if (playerName == null || playerName.isEmpty()) {
            return false;
        }
        return databaseManager.accountExistsByName(playerName);
    }

    /**
     * 创建账户
     */
    public boolean createAccount(UUID playerUUID, String playerName) {
        if (playerUUID == null || playerName == null || playerName.isEmpty()) {
            logger.warning("[Economy] createAccount: 参数无效 UUID=" + playerUUID + " Name=" + playerName);
            return false;
        }
        
        if (hasAccount(playerUUID)) {
            logger.fine("[Economy] createAccount: 账户已存在 UUID=" + playerUUID);
            return false;
        }
        
        double startingBalance = configManager.getStartingBalance();
        boolean success = databaseManager.createAccount(playerUUID, playerName, startingBalance);
        logger.info("[Economy] 创建账户 UUID=" + playerUUID + " Name=" + playerName + " StartingBalance=" + startingBalance + " Success=" + success);
        return success;
    }

    /**
     * 确保账户存在，不存在则创建
     */
    public void ensureAccount(UUID playerUUID, String playerName) {
        if (playerUUID == null || playerName == null) {
            logger.warning("[Economy] ensureAccount: 参数无效");
            return;
        }
        
        if (!hasAccount(playerUUID)) {
            createAccount(playerUUID, playerName);
        } else {
            // 更新玩家名称（处理改名情况）
            databaseManager.updatePlayerName(playerUUID, playerName);
        }
    }

    /**
     * 获取货币名称
     */
    public String getCurrencyName() {
        return configManager.getCurrencyName();
    }

    /**
     * 获取货币符号
     */
    public String getCurrencySymbol() {
        return configManager.getCurrencySymbol();
    }

    /**
     * 格式化余额显示
     */
    public String formatBalance(double amount) {
        return decimalFormat.format(amount);
    }

    /**
     * 通过玩家名获取UUID
     */
    public UUID getUUIDByName(String playerName) {
        if (playerName == null || playerName.isEmpty()) {
            return null;
        }
        
        // 先尝试从在线玩家获取
        if (plugin != null) {
            var onlinePlayer = Bukkit.getPlayerExact(playerName);
            if (onlinePlayer != null) {
                return onlinePlayer.getUniqueId();
            }
        }
        
        // 从数据库获取
        PlayerAccount account = databaseManager.getAccountByName(playerName);
        if (account != null) {
            return account.getUuid();
        }
        
        // 尝试从离线玩家获取
        if (plugin != null) {
            @SuppressWarnings("deprecation")
            OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerName);
            if (offlinePlayer.hasPlayedBefore()) {
                return offlinePlayer.getUniqueId();
            }
        }
        
        return null;
    }
}

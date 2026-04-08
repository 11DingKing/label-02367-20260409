package com.money.api;

import com.money.Money;
import org.bukkit.OfflinePlayer;

import java.util.UUID;

/**
 * Money API 接口
 * 供其他插件调用的经济系统接口
 * 
 * 使用方式:
 * MoneyAPI api = MoneyAPI.getInstance();
 * double balance = api.getBalance(player.getUniqueId());
 */
public interface MoneyAPI {

    /**
     * 获取API实例
     * @return MoneyAPI实例，如果插件未加载则返回null
     */
    static MoneyAPI getInstance() {
        Money plugin = Money.getInstance();
        return plugin != null ? plugin.getAPI() : null;
    }

    /**
     * 获取玩家余额
     * @param playerUUID 玩家UUID
     * @return 玩家余额，如果玩家不存在返回0
     */
    double getBalance(UUID playerUUID);

    /**
     * 获取玩家余额
     * @param playerName 玩家名称
     * @return 玩家余额，如果玩家不存在返回0
     */
    double getBalance(String playerName);

    /**
     * 获取玩家余额
     * @param player 离线玩家对象
     * @return 玩家余额
     */
    double getBalance(OfflinePlayer player);

    /**
     * 设置玩家余额
     * @param playerUUID 玩家UUID
     * @param amount 金额
     * @return 是否成功
     */
    boolean setBalance(UUID playerUUID, double amount);

    /**
     * 设置玩家余额
     * @param playerName 玩家名称
     * @param amount 金额
     * @return 是否成功
     */
    boolean setBalance(String playerName, double amount);

    /**
     * 增加玩家余额
     * @param playerUUID 玩家UUID
     * @param amount 金额
     * @return 是否成功
     */
    boolean addBalance(UUID playerUUID, double amount);

    /**
     * 增加玩家余额
     * @param playerName 玩家名称
     * @param amount 金额
     * @return 是否成功
     */
    boolean addBalance(String playerName, double amount);

    /**
     * 扣除玩家余额
     * @param playerUUID 玩家UUID
     * @param amount 金额
     * @return 是否成功
     */
    boolean removeBalance(UUID playerUUID, double amount);

    /**
     * 扣除玩家余额
     * @param playerName 玩家名称
     * @param amount 金额
     * @return 是否成功
     */
    boolean removeBalance(String playerName, double amount);

    /**
     * 检查玩家余额是否足够
     * @param playerUUID 玩家UUID
     * @param amount 金额
     * @return 是否足够
     */
    boolean hasEnough(UUID playerUUID, double amount);

    /**
     * 检查玩家余额是否足够
     * @param playerName 玩家名称
     * @param amount 金额
     * @return 是否足够
     */
    boolean hasEnough(String playerName, double amount);

    /**
     * 玩家间转账
     * @param from 发送方UUID
     * @param to 接收方UUID
     * @param amount 金额
     * @return 是否成功
     */
    boolean transfer(UUID from, UUID to, double amount);

    /**
     * 玩家间转账
     * @param fromName 发送方名称
     * @param toName 接收方名称
     * @param amount 金额
     * @return 是否成功
     */
    boolean transfer(String fromName, String toName, double amount);

    /**
     * 检查玩家账户是否存在
     * @param playerUUID 玩家UUID
     * @return 是否存在
     */
    boolean hasAccount(UUID playerUUID);

    /**
     * 检查玩家账户是否存在
     * @param playerName 玩家名称
     * @return 是否存在
     */
    boolean hasAccount(String playerName);

    /**
     * 创建玩家账户
     * @param playerUUID 玩家UUID
     * @param playerName 玩家名称
     * @return 是否成功
     */
    boolean createAccount(UUID playerUUID, String playerName);

    /**
     * 获取货币名称
     * @return 货币名称
     */
    String getCurrencyName();

    /**
     * 获取货币符号
     * @return 货币符号
     */
    String getCurrencySymbol();

    /**
     * 格式化金额显示
     * @param amount 金额
     * @return 格式化后的字符串
     */
    String formatBalance(double amount);
}

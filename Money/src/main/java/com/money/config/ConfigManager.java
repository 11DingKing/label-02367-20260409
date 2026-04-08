package com.money.config;

import com.money.Money;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * 配置管理器
 */
public class ConfigManager {

    private final Money plugin;
    private FileConfiguration config;

    public ConfigManager(Money plugin) {
        this.plugin = plugin;
        loadConfig();
    }

    /**
     * 加载配置文件
     */
    public void loadConfig() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        this.config = plugin.getConfig();
    }

    /**
     * 重载配置
     */
    public void reload() {
        loadConfig();
    }

    /**
     * 获取初始余额
     */
    public double getStartingBalance() {
        return config.getDouble("economy.starting-balance", 0.0);
    }

    /**
     * 获取货币名称
     */
    public String getCurrencyName() {
        return config.getString("economy.currency-name", "金币");
    }

    /**
     * 获取货币符号
     */
    public String getCurrencySymbol() {
        return config.getString("economy.currency-symbol", "💰");
    }

    /**
     * 获取最小交易金额
     */
    public double getMinTransaction() {
        return config.getDouble("economy.min-transaction", 0.01);
    }

    /**
     * 获取最大余额限制
     */
    public double getMaxBalance() {
        return config.getDouble("economy.max-balance", 0);
    }

    /**
     * 获取请求超时时间(秒)
     */
    public int getRequestTimeout() {
        return config.getInt("request.timeout", 60);
    }

    /**
     * 获取最大待处理请求数
     */
    public int getMaxPendingRequests() {
        return config.getInt("request.max-pending", 5);
    }

    /**
     * 获取消息前缀
     */
    public String getPrefix() {
        return colorize(config.getString("messages.prefix", "&6[Money] &r"));
    }

    /**
     * 获取消息
     */
    public String getMessage(String key) {
        String message = config.getString("messages." + key, "");
        return colorize(message);
    }

    /**
     * 获取带前缀的消息
     */
    public String getPrefixedMessage(String key) {
        return getPrefix() + getMessage(key);
    }

    /**
     * 格式化消息，替换占位符
     */
    public String formatMessage(String key, String... replacements) {
        String message = getPrefixedMessage(key);
        for (int i = 0; i < replacements.length - 1; i += 2) {
            message = message.replace("{" + replacements[i] + "}", replacements[i + 1]);
        }
        return message;
    }

    /**
     * 转换颜色代码
     */
    public String colorize(String message) {
        if (message == null) return "";
        return ChatColor.translateAlternateColorCodes('&', message);
    }
}

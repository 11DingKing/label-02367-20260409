package com.money.util;

import org.bukkit.ChatColor;

/**
 * 消息工具类
 */
public class MessageUtil {

    private MessageUtil() {
        // 工具类不允许实例化
    }

    /**
     * 转换颜色代码
     * @param message 原始消息
     * @return 转换后的消息
     */
    public static String colorize(String message) {
        if (message == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    /**
     * 去除颜色代码
     * @param message 带颜色的消息
     * @return 纯文本消息
     */
    public static String stripColor(String message) {
        if (message == null) {
            return "";
        }
        return ChatColor.stripColor(message);
    }

    /**
     * 格式化消息，替换占位符
     * @param message 原始消息
     * @param replacements 替换对 (key, value, key, value, ...)
     * @return 格式化后的消息
     */
    public static String format(String message, String... replacements) {
        if (message == null) {
            return "";
        }
        
        String result = message;
        for (int i = 0; i < replacements.length - 1; i += 2) {
            result = result.replace("{" + replacements[i] + "}", replacements[i + 1]);
        }
        
        return colorize(result);
    }
}

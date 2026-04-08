package com.money.util;

import org.bukkit.ChatColor;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MessageUtil 单元测试
 */
class MessageUtilTest {

    @Test
    @DisplayName("测试颜色代码转换")
    void testColorize() {
        String input = "&aGreen &cRed";
        String result = MessageUtil.colorize(input);
        
        assertTrue(result.contains(ChatColor.GREEN.toString()), "应该包含绿色代码");
        assertTrue(result.contains(ChatColor.RED.toString()), "应该包含红色代码");
    }

    @Test
    @DisplayName("测试空字符串颜色转换")
    void testColorizeNull() {
        assertEquals("", MessageUtil.colorize(null), "null应该返回空字符串");
        assertEquals("", MessageUtil.colorize(""), "空字符串应该返回空字符串");
    }

    @Test
    @DisplayName("测试去除颜色代码")
    void testStripColor() {
        String input = ChatColor.GREEN + "Green " + ChatColor.RED + "Red";
        String result = MessageUtil.stripColor(input);
        
        assertEquals("Green Red", result, "应该去除所有颜色代码");
    }

    @Test
    @DisplayName("测试去除颜色代码 - 空值")
    void testStripColorNull() {
        assertEquals("", MessageUtil.stripColor(null), "null应该返回空字符串");
        assertEquals("", MessageUtil.stripColor(""), "空字符串应该返回空字符串");
    }

    @Test
    @DisplayName("测试消息格式化")
    void testFormat() {
        String message = "Hello {player}, you have {amount} coins";
        String result = MessageUtil.format(message, "player", "Steve", "amount", "100");
        
        assertEquals("Hello Steve, you have 100 coins", result, "占位符应该被替换");
    }

    @Test
    @DisplayName("测试消息格式化 - 带颜色")
    void testFormatWithColors() {
        String message = "&aHello {player}";
        String result = MessageUtil.format(message, "player", "Steve");
        
        assertTrue(result.contains(ChatColor.GREEN.toString()), "应该包含颜色代码");
        assertTrue(result.contains("Steve"), "应该包含替换后的值");
    }

    @Test
    @DisplayName("测试消息格式化 - 空消息")
    void testFormatNull() {
        assertEquals("", MessageUtil.format(null), "null应该返回空字符串");
        assertEquals("", MessageUtil.format(null, "key", "value"), "null应该返回空字符串");
    }

    @Test
    @DisplayName("测试消息格式化 - 无替换")
    void testFormatNoReplacements() {
        String message = "Hello World";
        String result = MessageUtil.format(message);
        
        assertEquals("Hello World", result, "无替换时应该保持原样");
    }

    @Test
    @DisplayName("测试消息格式化 - 奇数参数")
    void testFormatOddParameters() {
        String message = "Hello {player}";
        // 奇数参数，最后一个会被忽略
        String result = MessageUtil.format(message, "player", "Steve", "extra");
        
        assertEquals("Hello Steve", result, "奇数参数应该正确处理");
    }

    @Test
    @DisplayName("测试消息格式化 - 不存在的占位符")
    void testFormatMissingPlaceholder() {
        String message = "Hello {player}";
        String result = MessageUtil.format(message, "name", "Steve");
        
        assertEquals("Hello {player}", result, "不存在的占位符应该保持原样");
    }

    @Test
    @DisplayName("测试消息格式化 - 多个相同占位符")
    void testFormatMultipleSamePlaceholders() {
        String message = "{player} gave {player} a gift";
        String result = MessageUtil.format(message, "player", "Steve");
        
        assertEquals("Steve gave Steve a gift", result, "所有相同占位符都应该被替换");
    }

    @Test
    @DisplayName("测试消息格式化 - 特殊字符")
    void testFormatSpecialCharacters() {
        String message = "Price: {price}";
        String result = MessageUtil.format(message, "price", "$100.00");
        
        assertEquals("Price: $100.00", result, "特殊字符应该正确处理");
    }

    @Test
    @DisplayName("测试消息格式化 - Unicode字符")
    void testFormatUnicode() {
        String message = "Currency: {symbol}";
        String result = MessageUtil.format(message, "symbol", "💰");
        
        assertEquals("Currency: 💰", result, "Unicode字符应该正确处理");
    }

    @Test
    @DisplayName("测试消息格式化 - 空值替换")
    void testFormatEmptyValue() {
        String message = "Hello {player}";
        String result = MessageUtil.format(message, "player", "");
        
        assertEquals("Hello ", result, "空值应该正确替换");
    }

    @Test
    @DisplayName("测试消息格式化 - 数字值")
    void testFormatNumericValue() {
        String message = "Balance: {balance}";
        String result = MessageUtil.format(message, "balance", "1234.56");
        
        assertEquals("Balance: 1234.56", result, "数字值应该正确替换");
    }
}

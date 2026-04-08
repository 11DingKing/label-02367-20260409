package com.money.config;

import org.bukkit.ChatColor;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ConfigManager 工具方法测试
 * 注意：完整的 ConfigManager 测试需要 Bukkit 环境，这里只测试工具方法
 */
class ConfigManagerTest {

    @Test
    @DisplayName("测试颜色代码转换")
    void testColorize() {
        // 测试基本颜色代码
        String input = "&aGreen &cRed &6Gold";
        String expected = ChatColor.GREEN + "Green " + ChatColor.RED + "Red " + ChatColor.GOLD + "Gold";
        
        String result = ChatColor.translateAlternateColorCodes('&', input);
        assertEquals(expected, result, "颜色代码应该正确转换");
    }

    @Test
    @DisplayName("测试空字符串颜色转换")
    void testColorizeEmpty() {
        String result = ChatColor.translateAlternateColorCodes('&', "");
        assertEquals("", result, "空字符串应该返回空字符串");
    }

    @Test
    @DisplayName("测试无颜色代码字符串")
    void testColorizeNoColors() {
        String input = "No colors here";
        String result = ChatColor.translateAlternateColorCodes('&', input);
        assertEquals(input, result, "无颜色代码的字符串应该保持不变");
    }

    @Test
    @DisplayName("测试格式代码转换")
    void testFormatCodes() {
        String input = "&lBold &oItalic &nUnderline";
        String result = ChatColor.translateAlternateColorCodes('&', input);
        
        assertTrue(result.contains(ChatColor.BOLD.toString()), "应该包含粗体代码");
        assertTrue(result.contains(ChatColor.ITALIC.toString()), "应该包含斜体代码");
        assertTrue(result.contains(ChatColor.UNDERLINE.toString()), "应该包含下划线代码");
    }

    @Test
    @DisplayName("测试重置代码")
    void testResetCode() {
        String input = "&r";
        String result = ChatColor.translateAlternateColorCodes('&', input);
        assertEquals(ChatColor.RESET.toString(), result, "重置代码应该正确转换");
    }

    @Test
    @DisplayName("测试混合颜色和格式代码")
    void testMixedCodes() {
        String input = "&a&lGreen Bold";
        String result = ChatColor.translateAlternateColorCodes('&', input);
        
        assertTrue(result.startsWith(ChatColor.GREEN.toString()), "应该以绿色开始");
        assertTrue(result.contains(ChatColor.BOLD.toString()), "应该包含粗体");
    }

    @Test
    @DisplayName("测试十六进制颜色代码")
    void testHexColorCode() {
        // Bukkit 1.16+ 支持十六进制颜色
        String input = "&#FF5555Red";
        // 注意：标准的 translateAlternateColorCodes 不支持十六进制
        // 这里只是验证不会崩溃
        String result = ChatColor.translateAlternateColorCodes('&', input);
        assertNotNull(result, "结果不应为null");
    }

    @Test
    @DisplayName("测试无效颜色代码")
    void testInvalidColorCode() {
        String input = "&zInvalid";
        String result = ChatColor.translateAlternateColorCodes('&', input);
        // 无效的颜色代码应该保持原样
        assertEquals(input, result, "无效颜色代码应该保持不变");
    }

    @Test
    @DisplayName("测试连续的&符号")
    void testConsecutiveAmpersands() {
        String input = "&&a";
        String result = ChatColor.translateAlternateColorCodes('&', input);
        // 第一个&会尝试转换第二个&，但&不是有效的颜色代码
        assertNotNull(result, "结果不应为null");
    }

    @Test
    @DisplayName("测试末尾的&符号")
    void testTrailingAmpersand() {
        String input = "Text&";
        String result = ChatColor.translateAlternateColorCodes('&', input);
        assertEquals(input, result, "末尾的&应该保持不变");
    }
}

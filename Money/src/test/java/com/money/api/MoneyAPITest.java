package com.money.api;

import com.money.config.ConfigManager;
import com.money.data.DatabaseManager;
import com.money.manager.EconomyManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * MoneyAPI 单元测试
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MoneyAPITest {

    private static DatabaseManager dbManager;
    private static EconomyManager economyManager;
    private static MoneyAPI api;
    private static ConfigManager configManager;
    private static Logger logger;

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void setUp() {
        logger = Logger.getLogger("TestLogger");
        
        // 初始化数据库
        String dbPath = tempDir.resolve("test_api.db").toString();
        dbManager = new DatabaseManager(dbPath, logger);
        assertTrue(dbManager.initialize(), "数据库初始化应该成功");
        
        // Mock ConfigManager
        configManager = mock(ConfigManager.class);
        when(configManager.getStartingBalance()).thenReturn(0.0);
        when(configManager.getCurrencyName()).thenReturn("金币");
        when(configManager.getCurrencySymbol()).thenReturn("💰");
        when(configManager.getMinTransaction()).thenReturn(0.01);
        when(configManager.getMaxBalance()).thenReturn(0.0);
        
        economyManager = new EconomyManager(dbManager, configManager, logger);
        api = new MoneyAPIProvider(economyManager);
    }

    @AfterAll
    static void tearDown() {
        if (dbManager != null) {
            dbManager.close();
        }
    }

    @Test
    @Order(1)
    @DisplayName("测试API获取余额")
    void testGetBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "APIPlayer1";

        economyManager.createAccount(uuid, playerName);
        economyManager.setBalance(uuid, 500.0);

        assertEquals(500.0, api.getBalance(uuid), 0.001, "通过UUID获取余额应该正确");
        assertEquals(500.0, api.getBalance(playerName), 0.001, "通过名称获取余额应该正确");
    }

    @Test
    @Order(2)
    @DisplayName("测试API设置余额")
    void testSetBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "APIPlayer2";

        economyManager.createAccount(uuid, playerName);

        assertTrue(api.setBalance(uuid, 1000.0), "通过UUID设置余额应该成功");
        assertEquals(1000.0, api.getBalance(uuid), 0.001, "余额应该更新");

        assertTrue(api.setBalance(playerName, 2000.0), "通过名称设置余额应该成功");
        assertEquals(2000.0, api.getBalance(uuid), 0.001, "余额应该更新");
    }

    @Test
    @Order(3)
    @DisplayName("测试API增加余额")
    void testAddBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "APIPlayer3";

        economyManager.createAccount(uuid, playerName);
        economyManager.setBalance(uuid, 100.0);

        assertTrue(api.addBalance(uuid, 50.0), "通过UUID增加余额应该成功");
        assertEquals(150.0, api.getBalance(uuid), 0.001, "余额应该增加");

        assertTrue(api.addBalance(playerName, 50.0), "通过名称增加余额应该成功");
        assertEquals(200.0, api.getBalance(uuid), 0.001, "余额应该增加");
    }

    @Test
    @Order(4)
    @DisplayName("测试API扣除余额")
    void testRemoveBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "APIPlayer4";

        economyManager.createAccount(uuid, playerName);
        economyManager.setBalance(uuid, 200.0);

        assertTrue(api.removeBalance(uuid, 50.0), "通过UUID扣除余额应该成功");
        assertEquals(150.0, api.getBalance(uuid), 0.001, "余额应该减少");

        assertTrue(api.removeBalance(playerName, 50.0), "通过名称扣除余额应该成功");
        assertEquals(100.0, api.getBalance(uuid), 0.001, "余额应该减少");
    }

    @Test
    @Order(5)
    @DisplayName("测试API检查余额是否足够")
    void testHasEnough() {
        UUID uuid = UUID.randomUUID();
        String playerName = "APIPlayer5";

        economyManager.createAccount(uuid, playerName);
        economyManager.setBalance(uuid, 100.0);

        assertTrue(api.hasEnough(uuid, 50.0), "余额足够应该返回true");
        assertFalse(api.hasEnough(uuid, 150.0), "余额不足应该返回false");

        assertTrue(api.hasEnough(playerName, 50.0), "通过名称检查余额足够应该返回true");
        assertFalse(api.hasEnough(playerName, 150.0), "通过名称检查余额不足应该返回false");
    }

    @Test
    @Order(6)
    @DisplayName("测试API转账")
    void testTransfer() {
        UUID fromUUID = UUID.randomUUID();
        UUID toUUID = UUID.randomUUID();

        economyManager.createAccount(fromUUID, "APIFrom");
        economyManager.createAccount(toUUID, "APITo");
        economyManager.setBalance(fromUUID, 1000.0);
        economyManager.setBalance(toUUID, 500.0);

        assertTrue(api.transfer(fromUUID, toUUID, 300.0), "转账应该成功");

        assertEquals(700.0, api.getBalance(fromUUID), 0.001, "发送方余额应该减少");
        assertEquals(800.0, api.getBalance(toUUID), 0.001, "接收方余额应该增加");
    }

    @Test
    @Order(7)
    @DisplayName("测试API检查账户是否存在")
    void testHasAccount() {
        UUID uuid = UUID.randomUUID();
        String playerName = "APIPlayer6";

        assertFalse(api.hasAccount(uuid), "账户不应该存在");
        assertFalse(api.hasAccount(playerName), "账户不应该存在");

        economyManager.createAccount(uuid, playerName);

        assertTrue(api.hasAccount(uuid), "账户应该存在");
        assertTrue(api.hasAccount(playerName), "账户应该存在");
    }

    @Test
    @Order(8)
    @DisplayName("测试API创建账户")
    void testCreateAccount() {
        UUID uuid = UUID.randomUUID();
        String playerName = "APIPlayer7";

        assertTrue(api.createAccount(uuid, playerName), "创建账户应该成功");
        assertTrue(api.hasAccount(uuid), "账户应该存在");

        assertFalse(api.createAccount(uuid, playerName), "重复创建应该失败");
    }

    @Test
    @Order(9)
    @DisplayName("测试API获取货币信息")
    void testCurrencyInfo() {
        assertEquals("金币", api.getCurrencyName(), "货币名称应该匹配");
        assertEquals("💰", api.getCurrencySymbol(), "货币符号应该匹配");
    }

    @Test
    @Order(10)
    @DisplayName("测试API格式化余额")
    void testFormatBalance() {
        String formatted = api.formatBalance(1234.56);
        assertNotNull(formatted, "格式化结果不应为空");
        assertTrue(formatted.contains("1,234.56") || formatted.contains("1234.56"), 
            "格式化结果应该包含正确的数字");
    }

    @Test
    @Order(11)
    @DisplayName("测试API边界条件")
    void testEdgeCases() {
        UUID uuid = UUID.randomUUID();
        String playerName = "APIEdgePlayer";

        economyManager.createAccount(uuid, playerName);

        // 测试零金额
        assertFalse(api.addBalance(uuid, 0), "增加零金额应该失败");
        assertFalse(api.removeBalance(uuid, 0), "扣除零金额应该失败");

        // 测试负数金额
        assertFalse(api.addBalance(uuid, -10.0), "增加负数金额应该失败");
        assertFalse(api.removeBalance(uuid, -10.0), "扣除负数金额应该失败");
        assertFalse(api.setBalance(uuid, -10.0), "设置负数余额应该失败");
    }

    @Test
    @Order(12)
    @DisplayName("测试API大金额操作")
    void testLargeAmounts() {
        UUID uuid = UUID.randomUUID();
        String playerName = "APILargePlayer";

        economyManager.createAccount(uuid, playerName);

        double largeAmount = 999999999.99;
        assertTrue(api.setBalance(uuid, largeAmount), "设置大金额应该成功");
        assertEquals(largeAmount, api.getBalance(uuid), 0.001, "大金额应该正确存储");

        assertTrue(api.addBalance(uuid, 0.01), "增加小金额应该成功");
        assertEquals(largeAmount + 0.01, api.getBalance(uuid), 0.001, "金额应该正确计算");
    }

    @Test
    @Order(13)
    @DisplayName("测试API小数精度")
    void testDecimalPrecision() {
        UUID uuid = UUID.randomUUID();
        String playerName = "APIPrecisionPlayer";

        economyManager.createAccount(uuid, playerName);

        api.setBalance(uuid, 100.00);
        api.removeBalance(uuid, 33.33);
        api.removeBalance(uuid, 33.33);
        api.removeBalance(uuid, 33.33);

        // 由于浮点数精度问题，结果可能不是精确的0.01
        double balance = api.getBalance(uuid);
        assertTrue(balance >= 0 && balance < 0.02, "余额应该接近0.01");
    }
}

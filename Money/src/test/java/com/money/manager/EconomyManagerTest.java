package com.money.manager;

import com.money.config.ConfigManager;
import com.money.data.DatabaseManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * EconomyManager 单元测试
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class EconomyManagerTest {

    private static DatabaseManager dbManager;
    private static EconomyManager economyManager;
    private static ConfigManager configManager;
    private static Logger logger;

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void setUp() {
        logger = Logger.getLogger("TestLogger");
        
        // 初始化数据库
        String dbPath = tempDir.resolve("test_economy.db").toString();
        dbManager = new DatabaseManager(dbPath, logger);
        assertTrue(dbManager.initialize(), "数据库初始化应该成功");
        
        // Mock ConfigManager
        configManager = mock(ConfigManager.class);
        when(configManager.getStartingBalance()).thenReturn(0.0);
        when(configManager.getCurrencyName()).thenReturn("金币");
        when(configManager.getCurrencySymbol()).thenReturn("💰");
        when(configManager.getMinTransaction()).thenReturn(0.01);
        when(configManager.getMaxBalance()).thenReturn(0.0); // 0 表示无限制
        
        economyManager = new EconomyManager(dbManager, configManager, logger);
    }

    @AfterAll
    static void tearDown() {
        if (dbManager != null) {
            dbManager.close();
        }
    }

    @Test
    @Order(1)
    @DisplayName("测试创建账户")
    void testCreateAccount() {
        UUID uuid = UUID.randomUUID();
        String playerName = "EcoPlayer1";

        assertTrue(economyManager.createAccount(uuid, playerName), "创建账户应该成功");
        assertTrue(economyManager.hasAccount(uuid), "账户应该存在");
        assertTrue(economyManager.hasAccount(playerName), "通过名称查询账户应该存在");
    }

    @Test
    @Order(2)
    @DisplayName("测试重复创建账户")
    void testDuplicateCreateAccount() {
        UUID uuid = UUID.randomUUID();
        String playerName = "EcoPlayer2";

        assertTrue(economyManager.createAccount(uuid, playerName), "首次创建应该成功");
        assertFalse(economyManager.createAccount(uuid, playerName), "重复创建应该失败");
    }

    @Test
    @Order(3)
    @DisplayName("测试获取余额")
    void testGetBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "EcoPlayer3";

        economyManager.createAccount(uuid, playerName);
        
        assertEquals(0.0, economyManager.getBalance(uuid), 0.001, "初始余额应该为0");
        assertEquals(0.0, economyManager.getBalance(playerName), 0.001, "通过名称获取初始余额应该为0");
    }

    @Test
    @Order(4)
    @DisplayName("测试设置余额")
    void testSetBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "EcoPlayer4";

        economyManager.createAccount(uuid, playerName);

        assertTrue(economyManager.setBalance(uuid, 500.0), "设置余额应该成功");
        assertEquals(500.0, economyManager.getBalance(uuid), 0.001, "余额应该更新");

        assertTrue(economyManager.setBalance(playerName, 1000.0), "通过名称设置余额应该成功");
        assertEquals(1000.0, economyManager.getBalance(uuid), 0.001, "余额应该更新");
    }

    @Test
    @Order(5)
    @DisplayName("测试设置负数余额")
    void testSetNegativeBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "EcoPlayer5";

        economyManager.createAccount(uuid, playerName);
        economyManager.setBalance(uuid, 100.0);

        assertFalse(economyManager.setBalance(uuid, -50.0), "设置负数余额应该失败");
        assertEquals(100.0, economyManager.getBalance(uuid), 0.001, "余额不应改变");
    }

    @Test
    @Order(6)
    @DisplayName("测试增加余额")
    void testAddBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "EcoPlayer6";

        economyManager.createAccount(uuid, playerName);
        economyManager.setBalance(uuid, 100.0);

        assertTrue(economyManager.addBalance(uuid, 50.0), "增加余额应该成功");
        assertEquals(150.0, economyManager.getBalance(uuid), 0.001, "余额应该正确增加");

        assertTrue(economyManager.addBalance(playerName, 50.0), "通过名称增加余额应该成功");
        assertEquals(200.0, economyManager.getBalance(uuid), 0.001, "余额应该正确增加");
    }

    @Test
    @Order(7)
    @DisplayName("测试增加无效金额")
    void testAddInvalidBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "EcoPlayer7";

        economyManager.createAccount(uuid, playerName);
        economyManager.setBalance(uuid, 100.0);

        assertFalse(economyManager.addBalance(uuid, 0), "增加零余额应该失败");
        assertFalse(economyManager.addBalance(uuid, -10.0), "增加负数余额应该失败");
        assertEquals(100.0, economyManager.getBalance(uuid), 0.001, "余额不应改变");
    }

    @Test
    @Order(8)
    @DisplayName("测试扣除余额")
    void testRemoveBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "EcoPlayer8";

        economyManager.createAccount(uuid, playerName);
        economyManager.setBalance(uuid, 100.0);

        assertTrue(economyManager.removeBalance(uuid, 30.0), "扣除余额应该成功");
        assertEquals(70.0, economyManager.getBalance(uuid), 0.001, "余额应该正确扣除");

        assertTrue(economyManager.removeBalance(playerName, 20.0), "通过名称扣除余额应该成功");
        assertEquals(50.0, economyManager.getBalance(uuid), 0.001, "余额应该正确扣除");
    }

    @Test
    @Order(9)
    @DisplayName("测试扣除超过余额的金额")
    void testRemoveExcessBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "EcoPlayer9";

        economyManager.createAccount(uuid, playerName);
        economyManager.setBalance(uuid, 50.0);

        assertFalse(economyManager.removeBalance(uuid, 100.0), "扣除超过余额的金额应该失败");
        assertEquals(50.0, economyManager.getBalance(uuid), 0.001, "余额不应改变");
    }

    @Test
    @Order(10)
    @DisplayName("测试检查余额是否足够")
    void testHasEnough() {
        UUID uuid = UUID.randomUUID();
        String playerName = "EcoPlayer10";

        economyManager.createAccount(uuid, playerName);
        economyManager.setBalance(uuid, 100.0);

        assertTrue(economyManager.hasEnough(uuid, 50.0), "余额足够应该返回 true");
        assertTrue(economyManager.hasEnough(uuid, 100.0), "余额刚好足够应该返回 true");
        assertFalse(economyManager.hasEnough(uuid, 150.0), "余额不足应该返回 false");

        assertTrue(economyManager.hasEnough(playerName, 50.0), "通过名称检查余额足够应该返回 true");
        assertFalse(economyManager.hasEnough(playerName, 150.0), "通过名称检查余额不足应该返回 false");
    }

    @Test
    @Order(11)
    @DisplayName("测试转账成功")
    void testTransferSuccess() {
        UUID fromUUID = UUID.randomUUID();
        UUID toUUID = UUID.randomUUID();

        economyManager.createAccount(fromUUID, "TransferFrom");
        economyManager.createAccount(toUUID, "TransferTo");
        economyManager.setBalance(fromUUID, 1000.0);
        economyManager.setBalance(toUUID, 500.0);

        assertTrue(economyManager.transfer(fromUUID, toUUID, 300.0), "转账应该成功");

        assertEquals(700.0, economyManager.getBalance(fromUUID), 0.001, "发送方余额应该减少");
        assertEquals(800.0, economyManager.getBalance(toUUID), 0.001, "接收方余额应该增加");
    }

    @Test
    @Order(12)
    @DisplayName("测试转账余额不足")
    void testTransferInsufficientBalance() {
        UUID fromUUID = UUID.randomUUID();
        UUID toUUID = UUID.randomUUID();

        economyManager.createAccount(fromUUID, "TransferFrom2");
        economyManager.createAccount(toUUID, "TransferTo2");
        economyManager.setBalance(fromUUID, 100.0);
        economyManager.setBalance(toUUID, 500.0);

        assertFalse(economyManager.transfer(fromUUID, toUUID, 200.0), "余额不足时转账应该失败");

        assertEquals(100.0, economyManager.getBalance(fromUUID), 0.001, "发送方余额不应改变");
        assertEquals(500.0, economyManager.getBalance(toUUID), 0.001, "接收方余额不应改变");
    }

    @Test
    @Order(13)
    @DisplayName("测试转账给自己")
    void testTransferToSelf() {
        UUID uuid = UUID.randomUUID();

        economyManager.createAccount(uuid, "SelfTransfer");
        economyManager.setBalance(uuid, 1000.0);

        assertFalse(economyManager.transfer(uuid, uuid, 100.0), "转账给自己应该失败");
        assertEquals(1000.0, economyManager.getBalance(uuid), 0.001, "余额不应改变");
    }

    @Test
    @Order(14)
    @DisplayName("测试转账金额低于最小限制")
    void testTransferBelowMinimum() {
        when(configManager.getMinTransaction()).thenReturn(10.0);

        UUID fromUUID = UUID.randomUUID();
        UUID toUUID = UUID.randomUUID();

        economyManager.createAccount(fromUUID, "MinTransferFrom");
        economyManager.createAccount(toUUID, "MinTransferTo");
        economyManager.setBalance(fromUUID, 1000.0);

        assertFalse(economyManager.transfer(fromUUID, toUUID, 5.0), "低于最小限制的转账应该失败");

        // 恢复默认值
        when(configManager.getMinTransaction()).thenReturn(0.01);
    }

    @Test
    @Order(15)
    @DisplayName("测试余额上限")
    void testMaxBalance() {
        when(configManager.getMaxBalance()).thenReturn(1000.0);

        UUID uuid = UUID.randomUUID();
        economyManager.createAccount(uuid, "MaxBalancePlayer");

        // 设置超过上限的余额应该被调整
        assertTrue(economyManager.setBalance(uuid, 2000.0), "设置余额应该成功");
        assertEquals(1000.0, economyManager.getBalance(uuid), 0.001, "余额应该被限制在上限");

        // 增加余额超过上限
        economyManager.setBalance(uuid, 900.0);
        assertTrue(economyManager.addBalance(uuid, 200.0), "增加余额应该成功但被限制");
        assertEquals(1000.0, economyManager.getBalance(uuid), 0.001, "余额应该被限制在上限");

        // 恢复默认值
        when(configManager.getMaxBalance()).thenReturn(0.0);
    }

    @Test
    @Order(16)
    @DisplayName("测试确保账户存在")
    void testEnsureAccount() {
        UUID uuid = UUID.randomUUID();
        String playerName = "EnsurePlayer";

        assertFalse(economyManager.hasAccount(uuid), "账户不应该存在");

        economyManager.ensureAccount(uuid, playerName);

        assertTrue(economyManager.hasAccount(uuid), "账户应该被创建");
    }

    @Test
    @Order(17)
    @DisplayName("测试空参数处理")
    void testNullParameters() {
        assertEquals(0.0, economyManager.getBalance((UUID) null), 0.001, "null UUID 应该返回 0");
        assertEquals(0.0, economyManager.getBalance((String) null), 0.001, "null 名称应该返回 0");
        assertEquals(0.0, economyManager.getBalance(""), 0.001, "空名称应该返回 0");

        assertFalse(economyManager.setBalance((UUID) null, 100.0), "null UUID 设置应该失败");
        assertFalse(economyManager.setBalance((String) null, 100.0), "null 名称设置应该失败");

        assertFalse(economyManager.addBalance((UUID) null, 100.0), "null UUID 增加应该失败");
        assertFalse(economyManager.removeBalance((UUID) null, 100.0), "null UUID 扣除应该失败");

        assertFalse(economyManager.transfer(null, UUID.randomUUID(), 100.0), "null from 转账应该失败");
        assertFalse(economyManager.transfer(UUID.randomUUID(), null, 100.0), "null to 转账应该失败");

        assertFalse(economyManager.hasAccount((UUID) null), "null UUID 检查应该返回 false");
        assertFalse(economyManager.hasAccount((String) null), "null 名称检查应该返回 false");

        assertFalse(economyManager.createAccount(null, "Test"), "null UUID 创建应该失败");
        assertFalse(economyManager.createAccount(UUID.randomUUID(), null), "null 名称创建应该失败");
    }

    @Test
    @Order(18)
    @DisplayName("测试货币信息")
    void testCurrencyInfo() {
        assertEquals("金币", economyManager.getCurrencyName(), "货币名称应该匹配");
        assertEquals("💰", economyManager.getCurrencySymbol(), "货币符号应该匹配");
    }

    @Test
    @Order(19)
    @DisplayName("测试格式化余额")
    void testFormatBalance() {
        String formatted = economyManager.formatBalance(1234567.89);
        assertNotNull(formatted, "格式化结果不应为空");
        assertTrue(formatted.contains("1,234,567.89") || formatted.contains("1234567.89"), 
            "格式化结果应该包含正确的数字");
    }

    @Test
    @Order(20)
    @DisplayName("测试不存在账户的操作")
    void testOperationsOnNonExistentAccount() {
        UUID uuid = UUID.randomUUID();
        String playerName = "NonExistent";

        assertEquals(0.0, economyManager.getBalance(uuid), 0.001, "不存在账户余额应该为0");
        assertFalse(economyManager.setBalance(uuid, 100.0), "设置不存在账户余额应该失败");
        assertFalse(economyManager.addBalance(uuid, 100.0), "增加不存在账户余额应该失败");
        assertFalse(economyManager.removeBalance(uuid, 100.0), "扣除不存在账户余额应该失败");

        assertFalse(economyManager.setBalance(playerName, 100.0), "通过名称设置不存在账户余额应该失败");
        assertFalse(economyManager.addBalance(playerName, 100.0), "通过名称增加不存在账户余额应该失败");
        assertFalse(economyManager.removeBalance(playerName, 100.0), "通过名称扣除不存在账户余额应该失败");
    }
}

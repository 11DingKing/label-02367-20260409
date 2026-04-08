package com.money.data;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DatabaseManager 单元测试
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DatabaseManagerTest {

    private static DatabaseManager dbManager;
    private static Logger logger;
    
    @TempDir
    static Path tempDir;

    @BeforeAll
    static void setUp() {
        logger = Logger.getLogger("TestLogger");
        String dbPath = tempDir.resolve("test_money.db").toString();
        dbManager = new DatabaseManager(dbPath, logger);
        assertTrue(dbManager.initialize(), "数据库初始化应该成功");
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
        String playerName = "TestPlayer1";
        double startingBalance = 100.0;

        boolean result = dbManager.createAccount(uuid, playerName, startingBalance);
        assertTrue(result, "创建账户应该成功");

        // 验证账户存在
        assertTrue(dbManager.accountExists(uuid), "账户应该存在");
        assertTrue(dbManager.accountExistsByName(playerName), "通过名称查询账户应该存在");
    }

    @Test
    @Order(2)
    @DisplayName("测试重复创建账户")
    void testDuplicateCreateAccount() {
        UUID uuid = UUID.randomUUID();
        String playerName = "TestPlayer2";

        assertTrue(dbManager.createAccount(uuid, playerName, 0.0), "首次创建应该成功");
        assertFalse(dbManager.createAccount(uuid, playerName, 0.0), "重复创建应该失败");
    }

    @Test
    @Order(3)
    @DisplayName("测试获取账户")
    void testGetAccount() {
        UUID uuid = UUID.randomUUID();
        String playerName = "TestPlayer3";
        double balance = 500.0;

        dbManager.createAccount(uuid, playerName, balance);

        PlayerAccount account = dbManager.getAccount(uuid);
        assertNotNull(account, "账户不应为空");
        assertEquals(uuid, account.getUuid(), "UUID 应该匹配");
        assertEquals(playerName, account.getPlayerName(), "玩家名应该匹配");
        assertEquals(balance, account.getBalance(), 0.001, "余额应该匹配");
    }

    @Test
    @Order(4)
    @DisplayName("测试通过名称获取账户")
    void testGetAccountByName() {
        UUID uuid = UUID.randomUUID();
        String playerName = "TestPlayer4";
        double balance = 250.0;

        dbManager.createAccount(uuid, playerName, balance);

        PlayerAccount account = dbManager.getAccountByName(playerName);
        assertNotNull(account, "账户不应为空");
        assertEquals(uuid, account.getUuid(), "UUID 应该匹配");
        assertEquals(balance, account.getBalance(), 0.001, "余额应该匹配");
    }

    @Test
    @Order(5)
    @DisplayName("测试获取不存在的账户")
    void testGetNonExistentAccount() {
        UUID uuid = UUID.randomUUID();
        PlayerAccount account = dbManager.getAccount(uuid);
        assertNull(account, "不存在的账户应该返回 null");

        account = dbManager.getAccountByName("NonExistentPlayer");
        assertNull(account, "不存在的账户应该返回 null");
    }

    @Test
    @Order(6)
    @DisplayName("测试获取余额")
    void testGetBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "TestPlayer5";
        double balance = 1000.0;

        dbManager.createAccount(uuid, playerName, balance);

        double retrievedBalance = dbManager.getBalance(uuid);
        assertEquals(balance, retrievedBalance, 0.001, "余额应该匹配");
    }

    @Test
    @Order(7)
    @DisplayName("测试设置余额")
    void testSetBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "TestPlayer6";

        dbManager.createAccount(uuid, playerName, 100.0);

        double newBalance = 999.99;
        assertTrue(dbManager.setBalance(uuid, newBalance), "设置余额应该成功");
        assertEquals(newBalance, dbManager.getBalance(uuid), 0.001, "余额应该更新");
    }

    @Test
    @Order(8)
    @DisplayName("测试设置负数余额")
    void testSetNegativeBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "TestPlayer7";

        dbManager.createAccount(uuid, playerName, 100.0);

        assertFalse(dbManager.setBalance(uuid, -50.0), "设置负数余额应该失败");
        assertEquals(100.0, dbManager.getBalance(uuid), 0.001, "余额不应改变");
    }

    @Test
    @Order(9)
    @DisplayName("测试增加余额")
    void testAddBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "TestPlayer8";
        double initialBalance = 100.0;

        dbManager.createAccount(uuid, playerName, initialBalance);

        double addAmount = 50.0;
        assertTrue(dbManager.addBalance(uuid, addAmount), "增加余额应该成功");
        assertEquals(initialBalance + addAmount, dbManager.getBalance(uuid), 0.001, "余额应该正确增加");
    }

    @Test
    @Order(10)
    @DisplayName("测试增加零或负数余额")
    void testAddInvalidBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "TestPlayer9";

        dbManager.createAccount(uuid, playerName, 100.0);

        assertFalse(dbManager.addBalance(uuid, 0), "增加零余额应该失败");
        assertFalse(dbManager.addBalance(uuid, -10.0), "增加负数余额应该失败");
        assertEquals(100.0, dbManager.getBalance(uuid), 0.001, "余额不应改变");
    }

    @Test
    @Order(11)
    @DisplayName("测试扣除余额")
    void testRemoveBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "TestPlayer10";
        double initialBalance = 100.0;

        dbManager.createAccount(uuid, playerName, initialBalance);

        double removeAmount = 30.0;
        assertTrue(dbManager.removeBalance(uuid, removeAmount), "扣除余额应该成功");
        assertEquals(initialBalance - removeAmount, dbManager.getBalance(uuid), 0.001, "余额应该正确扣除");
    }

    @Test
    @Order(12)
    @DisplayName("测试扣除超过余额的金额")
    void testRemoveExcessBalance() {
        UUID uuid = UUID.randomUUID();
        String playerName = "TestPlayer11";
        double initialBalance = 50.0;

        dbManager.createAccount(uuid, playerName, initialBalance);

        assertFalse(dbManager.removeBalance(uuid, 100.0), "扣除超过余额的金额应该失败");
        assertEquals(initialBalance, dbManager.getBalance(uuid), 0.001, "余额不应改变");
    }

    @Test
    @Order(13)
    @DisplayName("测试转账成功")
    void testTransferSuccess() {
        UUID fromUUID = UUID.randomUUID();
        UUID toUUID = UUID.randomUUID();

        dbManager.createAccount(fromUUID, "FromPlayer", 1000.0);
        dbManager.createAccount(toUUID, "ToPlayer", 500.0);

        double transferAmount = 300.0;
        assertTrue(dbManager.transfer(fromUUID, toUUID, transferAmount), "转账应该成功");

        assertEquals(700.0, dbManager.getBalance(fromUUID), 0.001, "发送方余额应该减少");
        assertEquals(800.0, dbManager.getBalance(toUUID), 0.001, "接收方余额应该增加");
    }

    @Test
    @Order(14)
    @DisplayName("测试转账余额不足")
    void testTransferInsufficientBalance() {
        UUID fromUUID = UUID.randomUUID();
        UUID toUUID = UUID.randomUUID();

        dbManager.createAccount(fromUUID, "FromPlayer2", 100.0);
        dbManager.createAccount(toUUID, "ToPlayer2", 500.0);

        assertFalse(dbManager.transfer(fromUUID, toUUID, 200.0), "余额不足时转账应该失败");

        assertEquals(100.0, dbManager.getBalance(fromUUID), 0.001, "发送方余额不应改变");
        assertEquals(500.0, dbManager.getBalance(toUUID), 0.001, "接收方余额不应改变");
    }

    @Test
    @Order(15)
    @DisplayName("测试转账给自己")
    void testTransferToSelf() {
        UUID uuid = UUID.randomUUID();
        dbManager.createAccount(uuid, "SelfPlayer", 1000.0);

        assertFalse(dbManager.transfer(uuid, uuid, 100.0), "转账给自己应该失败");
        assertEquals(1000.0, dbManager.getBalance(uuid), 0.001, "余额不应改变");
    }

    @Test
    @Order(16)
    @DisplayName("测试转账到不存在的账户")
    void testTransferToNonExistent() {
        UUID fromUUID = UUID.randomUUID();
        UUID toUUID = UUID.randomUUID();

        dbManager.createAccount(fromUUID, "FromPlayer3", 1000.0);
        // 不创建 toUUID 的账户

        assertFalse(dbManager.transfer(fromUUID, toUUID, 100.0), "转账到不存在的账户应该失败");
        assertEquals(1000.0, dbManager.getBalance(fromUUID), 0.001, "发送方余额不应改变");
    }

    @Test
    @Order(17)
    @DisplayName("测试更新玩家名称")
    void testUpdatePlayerName() {
        UUID uuid = UUID.randomUUID();
        String oldName = "OldName";
        String newName = "NewName";

        dbManager.createAccount(uuid, oldName, 100.0);
        dbManager.updatePlayerName(uuid, newName);

        PlayerAccount account = dbManager.getAccount(uuid);
        assertNotNull(account, "账户应该存在");
        assertEquals(newName, account.getPlayerName(), "玩家名应该更新");
    }

    @Test
    @Order(18)
    @DisplayName("测试空参数处理")
    void testNullParameters() {
        assertFalse(dbManager.accountExists(null), "null UUID 应该返回 false");
        assertFalse(dbManager.accountExistsByName(null), "null 名称应该返回 false");
        assertFalse(dbManager.accountExistsByName(""), "空名称应该返回 false");
        assertFalse(dbManager.createAccount(null, "Test", 0), "null UUID 创建应该失败");
        assertFalse(dbManager.createAccount(UUID.randomUUID(), null, 0), "null 名称创建应该失败");
        assertFalse(dbManager.createAccount(UUID.randomUUID(), "", 0), "空名称创建应该失败");
        assertNull(dbManager.getAccount(null), "null UUID 获取应该返回 null");
        assertNull(dbManager.getAccountByName(null), "null 名称获取应该返回 null");
    }

    @Test
    @Order(19)
    @DisplayName("测试交易日志记录")
    void testTransactionLogging() {
        int initialCount = dbManager.getTransactionCount();
        
        UUID uuid = UUID.randomUUID();
        dbManager.createAccount(uuid, "LogTestPlayer", 100.0);
        
        // 创建账户会记录一条日志
        assertTrue(dbManager.getTransactionCount() > initialCount, "应该有交易日志记录");
        
        int countAfterCreate = dbManager.getTransactionCount();
        
        dbManager.addBalance(uuid, 50.0);
        assertTrue(dbManager.getTransactionCount() > countAfterCreate, "增加余额应该记录日志");
    }

    @Test
    @Order(20)
    @DisplayName("测试负数初始余额")
    void testNegativeStartingBalance() {
        UUID uuid = UUID.randomUUID();
        assertFalse(dbManager.createAccount(uuid, "NegativePlayer", -100.0), "负数初始余额应该失败");
        assertFalse(dbManager.accountExists(uuid), "账户不应该被创建");
    }
}

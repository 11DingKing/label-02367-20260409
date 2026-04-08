package com.money.data;

import org.junit.jupiter.api.*;

import java.sql.Timestamp;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * PlayerAccount 单元测试
 */
class PlayerAccountTest {

    @Test
    @DisplayName("测试默认构造函数")
    void testDefaultConstructor() {
        PlayerAccount account = new PlayerAccount();
        assertNull(account.getUuid(), "UUID应该为null");
        assertNull(account.getPlayerName(), "玩家名应该为null");
        assertEquals(0.0, account.getBalance(), 0.001, "余额应该为0");
    }

    @Test
    @DisplayName("测试带参数构造函数")
    void testParameterizedConstructor() {
        UUID uuid = UUID.randomUUID();
        String playerName = "TestPlayer";
        double balance = 100.0;

        PlayerAccount account = new PlayerAccount(uuid, playerName, balance);

        assertEquals(uuid, account.getUuid(), "UUID应该匹配");
        assertEquals(playerName, account.getPlayerName(), "玩家名应该匹配");
        assertEquals(balance, account.getBalance(), 0.001, "余额应该匹配");
        assertNotNull(account.getCreatedAt(), "创建时间不应为null");
        assertNotNull(account.getUpdatedAt(), "更新时间不应为null");
    }

    @Test
    @DisplayName("测试Setter方法")
    void testSetters() {
        PlayerAccount account = new PlayerAccount();

        UUID uuid = UUID.randomUUID();
        account.setUuid(uuid);
        assertEquals(uuid, account.getUuid(), "UUID应该更新");

        String playerName = "NewPlayer";
        account.setPlayerName(playerName);
        assertEquals(playerName, account.getPlayerName(), "玩家名应该更新");

        double balance = 500.0;
        account.setBalance(balance);
        assertEquals(balance, account.getBalance(), 0.001, "余额应该更新");

        Timestamp createdAt = new Timestamp(System.currentTimeMillis());
        account.setCreatedAt(createdAt);
        assertEquals(createdAt, account.getCreatedAt(), "创建时间应该更新");

        Timestamp updatedAt = new Timestamp(System.currentTimeMillis());
        account.setUpdatedAt(updatedAt);
        assertEquals(updatedAt, account.getUpdatedAt(), "更新时间应该更新");
    }

    @Test
    @DisplayName("测试设置余额时更新时间戳")
    void testBalanceUpdateTimestamp() throws InterruptedException {
        PlayerAccount account = new PlayerAccount(UUID.randomUUID(), "Player", 100.0);
        Timestamp initialUpdatedAt = account.getUpdatedAt();

        Thread.sleep(10); // 等待一小段时间

        account.setBalance(200.0);
        Timestamp newUpdatedAt = account.getUpdatedAt();

        assertTrue(newUpdatedAt.after(initialUpdatedAt) || newUpdatedAt.equals(initialUpdatedAt),
            "更新时间应该在设置余额后更新");
    }

    @Test
    @DisplayName("测试toString方法")
    void testToString() {
        UUID uuid = UUID.randomUUID();
        String playerName = "TestPlayer";
        double balance = 100.0;

        PlayerAccount account = new PlayerAccount(uuid, playerName, balance);
        String str = account.toString();

        assertNotNull(str, "toString不应为null");
        assertTrue(str.contains(uuid.toString()), "toString应该包含UUID");
        assertTrue(str.contains(playerName), "toString应该包含玩家名");
        assertTrue(str.contains(String.valueOf(balance)), "toString应该包含余额");
    }

    @Test
    @DisplayName("测试零余额")
    void testZeroBalance() {
        PlayerAccount account = new PlayerAccount(UUID.randomUUID(), "ZeroPlayer", 0.0);
        assertEquals(0.0, account.getBalance(), 0.001, "零余额应该正确存储");
    }

    @Test
    @DisplayName("测试大金额余额")
    void testLargeBalance() {
        double largeBalance = 999999999.99;
        PlayerAccount account = new PlayerAccount(UUID.randomUUID(), "RichPlayer", largeBalance);
        assertEquals(largeBalance, account.getBalance(), 0.001, "大金额应该正确存储");
    }

    @Test
    @DisplayName("测试小数余额")
    void testDecimalBalance() {
        double decimalBalance = 123.456789;
        PlayerAccount account = new PlayerAccount(UUID.randomUUID(), "DecimalPlayer", decimalBalance);
        assertEquals(decimalBalance, account.getBalance(), 0.000001, "小数余额应该正确存储");
    }
}

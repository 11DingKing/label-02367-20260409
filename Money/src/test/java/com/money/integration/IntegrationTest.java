package com.money.integration;

import com.money.api.MoneyAPI;
import com.money.api.MoneyAPIProvider;
import com.money.config.ConfigManager;
import com.money.data.DatabaseManager;
import com.money.manager.EconomyManager;
import com.money.manager.RequestManager;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 集成测试
 * 测试多个组件协同工作
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class IntegrationTest {

    private static DatabaseManager dbManager;
    private static EconomyManager economyManager;
    private static RequestManager requestManager;
    private static MoneyAPI api;
    private static ConfigManager configManager;
    private static Logger logger;

    @TempDir
    static Path tempDir;

    @BeforeAll
    static void setUp() {
        logger = Logger.getLogger("IntegrationTestLogger");
        
        // 初始化数据库
        String dbPath = tempDir.resolve("integration_test.db").toString();
        dbManager = new DatabaseManager(dbPath, logger);
        assertTrue(dbManager.initialize(), "数据库初始化应该成功");
        
        // Mock ConfigManager
        configManager = mock(ConfigManager.class);
        when(configManager.getStartingBalance()).thenReturn(100.0); // 新玩家初始100金币
        when(configManager.getCurrencyName()).thenReturn("金币");
        when(configManager.getCurrencySymbol()).thenReturn("💰");
        when(configManager.getMinTransaction()).thenReturn(1.0); // 最小交易1金币
        when(configManager.getMaxBalance()).thenReturn(10000.0); // 最大余额10000
        when(configManager.getRequestTimeout()).thenReturn(60);
        
        economyManager = new EconomyManager(dbManager, configManager, logger);
        requestManager = new RequestManager(configManager, logger);
        api = new MoneyAPIProvider(economyManager);
    }

    @AfterAll
    static void tearDown() {
        if (requestManager != null) {
            requestManager.shutdown();
        }
        if (dbManager != null) {
            dbManager.close();
        }
    }

    @Test
    @Order(1)
    @DisplayName("集成测试：完整的玩家交易流程")
    void testCompleteTransactionFlow() {
        // 1. 创建两个玩家账户
        UUID player1 = UUID.randomUUID();
        UUID player2 = UUID.randomUUID();
        
        assertTrue(api.createAccount(player1, "Player1"), "创建Player1账户应该成功");
        assertTrue(api.createAccount(player2, "Player2"), "创建Player2账户应该成功");
        
        // 2. 验证初始余额
        assertEquals(100.0, api.getBalance(player1), 0.001, "Player1初始余额应该是100");
        assertEquals(100.0, api.getBalance(player2), 0.001, "Player2初始余额应该是100");
        
        // 3. Player1 给 Player2 转账 50
        assertTrue(api.transfer(player1, player2, 50.0), "转账应该成功");
        
        // 4. 验证转账后余额
        assertEquals(50.0, api.getBalance(player1), 0.001, "Player1余额应该是50");
        assertEquals(150.0, api.getBalance(player2), 0.001, "Player2余额应该是150");
        
        // 5. 管理员给 Player1 增加金币
        assertTrue(api.addBalance(player1, 200.0), "增加余额应该成功");
        assertEquals(250.0, api.getBalance(player1), 0.001, "Player1余额应该是250");
        
        // 6. 管理员扣除 Player2 金币
        assertTrue(api.removeBalance(player2, 50.0), "扣除余额应该成功");
        assertEquals(100.0, api.getBalance(player2), 0.001, "Player2余额应该是100");
    }

    @Test
    @Order(2)
    @DisplayName("集成测试：索取请求流程")
    void testRequestFlow() {
        UUID requester = UUID.randomUUID();
        UUID target = UUID.randomUUID();
        
        // 创建账户
        api.createAccount(requester, "Requester");
        api.createAccount(target, "Target");
        api.setBalance(target, 500.0);
        
        // 创建索取请求
        assertTrue(requestManager.createRequest(
            requester, "Requester",
            target, "Target",
            100.0
        ), "创建请求应该成功");
        
        // 验证请求存在
        assertTrue(requestManager.hasPendingRequest(target), "应该有待处理请求");
        
        // 获取请求信息
        RequestManager.MoneyRequest request = requestManager.getPendingRequest(target);
        assertNotNull(request, "请求不应为空");
        assertEquals(100.0, request.getAmount(), 0.001, "请求金额应该是100");
        
        // 接受请求（测试模式）
        RequestManager.MoneyRequest acceptedRequest = requestManager.acceptRequestForTest(target);
        assertNotNull(acceptedRequest, "接受的请求不应为空");
        
        // 验证请求已移除
        assertFalse(requestManager.hasPendingRequest(target), "请求应该被移除");
    }

    @Test
    @Order(3)
    @DisplayName("集成测试：余额上限限制")
    void testBalanceLimit() {
        UUID player = UUID.randomUUID();
        api.createAccount(player, "LimitPlayer");
        
        // 尝试设置超过上限的余额
        api.setBalance(player, 15000.0);
        assertEquals(10000.0, api.getBalance(player), 0.001, "余额应该被限制在10000");
        
        // 尝试增加余额超过上限
        api.setBalance(player, 9500.0);
        api.addBalance(player, 1000.0);
        assertEquals(10000.0, api.getBalance(player), 0.001, "余额应该被限制在10000");
    }

    @Test
    @Order(4)
    @DisplayName("集成测试：最小交易限制")
    void testMinimumTransaction() {
        UUID player1 = UUID.randomUUID();
        UUID player2 = UUID.randomUUID();
        
        api.createAccount(player1, "MinTxPlayer1");
        api.createAccount(player2, "MinTxPlayer2");
        api.setBalance(player1, 1000.0);
        
        // 尝试转账低于最小限制的金额
        assertFalse(api.transfer(player1, player2, 0.5), "低于最小限制的转账应该失败");
        
        // 转账等于最小限制的金额
        assertTrue(api.transfer(player1, player2, 1.0), "等于最小限制的转账应该成功");
    }

    @Test
    @Order(5)
    @DisplayName("集成测试：并发转账安全性")
    void testConcurrentTransfers() throws InterruptedException {
        UUID sender = UUID.randomUUID();
        UUID receiver = UUID.randomUUID();
        
        api.createAccount(sender, "ConcurrentSender");
        api.createAccount(receiver, "ConcurrentReceiver");
        api.setBalance(sender, 1000.0);
        api.setBalance(receiver, 0.0);
        
        int threadCount = 10;
        double transferAmount = 10.0;
        
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        
        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    if (api.transfer(sender, receiver, transferAmount)) {
                        successCount.incrementAndGet();
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        
        latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();
        
        // 验证总金额守恒
        double senderBalance = api.getBalance(sender);
        double receiverBalance = api.getBalance(receiver);
        double totalBalance = senderBalance + receiverBalance;
        
        assertEquals(1000.0, totalBalance, 0.001, "总金额应该守恒");
        assertTrue(successCount.get() > 0, "应该有成功的转账");
        assertEquals(successCount.get() * transferAmount, receiverBalance, 0.001, 
            "接收方余额应该等于成功转账次数乘以金额");
    }

    @Test
    @Order(6)
    @DisplayName("集成测试：账户不存在时的操作")
    void testOperationsOnNonExistentAccount() {
        UUID nonExistent = UUID.randomUUID();
        
        // 所有操作都应该安全失败
        assertEquals(0.0, api.getBalance(nonExistent), 0.001, "不存在账户余额应该是0");
        assertFalse(api.setBalance(nonExistent, 100.0), "设置不存在账户余额应该失败");
        assertFalse(api.addBalance(nonExistent, 100.0), "增加不存在账户余额应该失败");
        assertFalse(api.removeBalance(nonExistent, 100.0), "扣除不存在账户余额应该失败");
        assertFalse(api.hasEnough(nonExistent, 100.0), "检查不存在账户余额应该返回false");
    }

    @Test
    @Order(7)
    @DisplayName("集成测试：多个索取请求")
    void testMultipleRequests() {
        UUID requester1 = UUID.randomUUID();
        UUID requester2 = UUID.randomUUID();
        UUID target1 = UUID.randomUUID();
        UUID target2 = UUID.randomUUID();
        
        // 创建多个请求
        assertTrue(requestManager.createRequest(
            requester1, "Requester1",
            target1, "Target1",
            100.0
        ), "第一个请求应该成功");
        
        assertTrue(requestManager.createRequest(
            requester2, "Requester2",
            target2, "Target2",
            200.0
        ), "第二个请求应该成功");
        
        assertEquals(2, requestManager.getPendingRequestCount(), "应该有2个待处理请求");
        
        // 拒绝第一个请求
        requestManager.refuseRequestForTest(target1);
        assertEquals(1, requestManager.getPendingRequestCount(), "应该有1个待处理请求");
        
        // 接受第二个请求
        requestManager.acceptRequestForTest(target2);
        assertEquals(0, requestManager.getPendingRequestCount(), "应该没有待处理请求");
    }

    @Test
    @Order(8)
    @DisplayName("集成测试：交易日志记录")
    void testTransactionLogging() {
        int initialCount = dbManager.getTransactionCount();
        
        UUID player = UUID.randomUUID();
        api.createAccount(player, "LogTestPlayer");
        
        // 创建账户会记录日志
        assertTrue(dbManager.getTransactionCount() > initialCount, "创建账户应该记录日志");
        
        int countAfterCreate = dbManager.getTransactionCount();
        
        // 设置余额会记录日志
        api.setBalance(player, 500.0);
        assertTrue(dbManager.getTransactionCount() > countAfterCreate, "设置余额应该记录日志");
        
        int countAfterSet = dbManager.getTransactionCount();
        
        // 增加余额会记录日志
        api.addBalance(player, 100.0);
        assertTrue(dbManager.getTransactionCount() > countAfterSet, "增加余额应该记录日志");
    }

    @Test
    @Order(9)
    @DisplayName("集成测试：边界值测试")
    void testBoundaryValues() {
        UUID player = UUID.randomUUID();
        api.createAccount(player, "BoundaryPlayer");
        
        // 测试精确到小数点后两位
        api.setBalance(player, 100.01);
        assertEquals(100.01, api.getBalance(player), 0.001, "小数余额应该正确");
        
        // 测试最小正数
        api.setBalance(player, 0.01);
        assertEquals(0.01, api.getBalance(player), 0.001, "最小正数余额应该正确");
        
        // 测试零余额
        api.setBalance(player, 0.0);
        assertEquals(0.0, api.getBalance(player), 0.001, "零余额应该正确");
    }

    @Test
    @Order(10)
    @DisplayName("集成测试：完整的游戏场景模拟")
    void testGameScenario() {
        // 模拟一个完整的游戏场景
        
        // 1. 三个玩家加入服务器
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        UUID charlie = UUID.randomUUID();
        
        api.createAccount(alice, "Alice");
        api.createAccount(bob, "Bob");
        api.createAccount(charlie, "Charlie");
        
        // 2. 管理员给 Alice 奖励
        api.addBalance(alice, 500.0);
        assertEquals(600.0, api.getBalance(alice), 0.001);
        
        // 3. Alice 给 Bob 转账
        api.transfer(alice, bob, 200.0);
        assertEquals(400.0, api.getBalance(alice), 0.001);
        assertEquals(300.0, api.getBalance(bob), 0.001);
        
        // 4. Bob 向 Charlie 索取金币
        requestManager.createRequest(bob, "Bob", charlie, "Charlie", 50.0);
        assertTrue(requestManager.hasPendingRequest(charlie));
        
        // 5. Charlie 拒绝
        requestManager.refuseRequestForTest(charlie);
        assertFalse(requestManager.hasPendingRequest(charlie));
        
        // 6. Charlie 主动给 Bob 转账
        api.transfer(charlie, bob, 30.0);
        assertEquals(70.0, api.getBalance(charlie), 0.001);
        assertEquals(330.0, api.getBalance(bob), 0.001);
        
        // 7. 验证总金额
        double total = api.getBalance(alice) + api.getBalance(bob) + api.getBalance(charlie);
        assertEquals(800.0, total, 0.001, "总金额应该是初始300 + 奖励500 = 800");
    }
}

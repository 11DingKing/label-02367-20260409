package com.money.data;

import org.junit.jupiter.api.*;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DatabaseManagerConcurrencyTest {

    private static DatabaseManager dbManager;
    private static Logger logger;
    private static final String H2_URL = "jdbc:h2:mem:testdb;DB_CLOSE_DELAY=-1;MODE=MySQL";

    @BeforeEach
    void setUp() {
        logger = Logger.getLogger("TestLogger");
        dbManager = new DatabaseManager(H2_URL, logger);
        assertTrue(dbManager.initialize(), "数据库初始化应该成功");
    }

    @AfterEach
    void tearDown() {
        if (dbManager != null) {
            dbManager.close();
        }
    }

    @Test
    @Order(1)
    @DisplayName("测试连接池初始化")
    void testConnectionPoolInitialization() {
        assertEquals(5, dbManager.getActiveConnections(), "连接池应该有5个活跃连接");
    }

    @Test
    @Order(2)
    @DisplayName("测试多线程同时查询余额 - 无死锁")
    void testConcurrentGetBalance() throws InterruptedException {
        int threadCount = 20;
        UUID testUUID = UUID.randomUUID();
        dbManager.createAccount(testUUID, "TestPlayer", 1000.0);

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicBoolean hasError = new AtomicBoolean(false);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    double balance = dbManager.getBalance(testUUID);
                    assertEquals(1000.0, balance, 0.001, "余额应该一致");
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    hasError.set(true);
                    e.printStackTrace();
                } finally {
                    endLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = endLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertTrue(completed, "所有线程应该在10秒内完成（无死锁）");
        assertFalse(hasError.get(), "不应该有错误发生");
        assertEquals(threadCount, successCount.get(), "所有线程应该成功执行");
    }

    @Test
    @Order(3)
    @DisplayName("测试多线程同时增加余额 - 线程安全")
    void testConcurrentAddBalance() throws InterruptedException {
        int threadCount = 20;
        int addAmount = 10;
        UUID testUUID = UUID.randomUUID();
        double initialBalance = 100.0;
        dbManager.createAccount(testUUID, "TestPlayer", initialBalance);

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(threadCount);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicBoolean hasError = new AtomicBoolean(false);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    boolean result = dbManager.addBalance(testUUID, addAmount);
                    if (result) {
                        successCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    hasError.set(true);
                    e.printStackTrace();
                } finally {
                    endLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = endLatch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertTrue(completed, "所有线程应该在10秒内完成（无死锁）");
        assertFalse(hasError.get(), "不应该有错误发生");
        
        double finalBalance = dbManager.getBalance(testUUID);
        double expectedBalance = initialBalance + (threadCount * addAmount);
        assertEquals(expectedBalance, finalBalance, 0.001, "最终余额应该正确（线程安全）");
    }

    @Test
    @Order(4)
    @DisplayName("测试经典死锁场景 - A→B 和 B→A 同时转账")
    void testBidirectionalTransferDeadlock() throws InterruptedException {
        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();
        double initialBalance = 1000.0;
        double transferAmount = 100.0;

        dbManager.createAccount(playerA, "PlayerA", initialBalance);
        dbManager.createAccount(playerB, "PlayerB", initialBalance);

        int iterations = 50;
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(2);
        AtomicBoolean hasError = new AtomicBoolean(false);
        AtomicInteger aToBSuccess = new AtomicInteger(0);
        AtomicInteger bToASuccess = new AtomicInteger(0);

        executor.submit(() -> {
            try {
                startLatch.await();
                for (int i = 0; i < iterations; i++) {
                    boolean result = dbManager.transfer(playerA, playerB, transferAmount);
                    if (result) {
                        aToBSuccess.incrementAndGet();
                    }
                    Thread.yield();
                }
            } catch (Exception e) {
                hasError.set(true);
                e.printStackTrace();
            } finally {
                endLatch.countDown();
            }
        });

        executor.submit(() -> {
            try {
                startLatch.await();
                for (int i = 0; i < iterations; i++) {
                    boolean result = dbManager.transfer(playerB, playerA, transferAmount);
                    if (result) {
                        bToASuccess.incrementAndGet();
                    }
                    Thread.yield();
                }
            } catch (Exception e) {
                hasError.set(true);
                e.printStackTrace();
            } finally {
                endLatch.countDown();
            }
        });

        startLatch.countDown();
        boolean completed = endLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertTrue(completed, "双向转账不应该导致死锁（30秒超时）");
        assertFalse(hasError.get(), "不应该有错误发生");

        double balanceA = dbManager.getBalance(playerA);
        double balanceB = dbManager.getBalance(playerB);

        double totalMoney = balanceA + balanceB;
        assertEquals(initialBalance * 2, totalMoney, 0.001, "总金额应该保持不变");

        System.out.println("A→B 成功次数: " + aToBSuccess.get());
        System.out.println("B→A 成功次数: " + bToASuccess.get());
        System.out.println("最终余额 A: " + balanceA + ", B: " + balanceB);
    }

    @Test
    @Order(5)
    @DisplayName("测试20个线程同时转账 - 高并发场景")
    void testHighConcurrencyTransfers() throws InterruptedException {
        int playerCount = 10;
        int threadCount = 20;
        int transfersPerThread = 100;
        double initialBalance = 10000.0;
        double transferAmount = 10.0;

        List<UUID> players = new ArrayList<>();
        for (int i = 0; i < playerCount; i++) {
            UUID uuid = UUID.randomUUID();
            players.add(uuid);
            dbManager.createAccount(uuid, "Player" + i, initialBalance);
        }

        double totalInitialMoney = playerCount * initialBalance;

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(threadCount);
        AtomicBoolean hasError = new AtomicBoolean(false);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);

        for (int t = 0; t < threadCount; t++) {
            final int threadId = t;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    ThreadLocalRandom random = ThreadLocalRandom.current();
                    
                    for (int i = 0; i < transfersPerThread; i++) {
                        int fromIdx = random.nextInt(playerCount);
                        int toIdx;
                        do {
                            toIdx = random.nextInt(playerCount);
                        } while (toIdx == fromIdx);

                        UUID from = players.get(fromIdx);
                        UUID to = players.get(toIdx);

                        boolean result = dbManager.transfer(from, to, transferAmount);
                        if (result) {
                            successCount.incrementAndGet();
                        } else {
                            failCount.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    hasError.set(true);
                    e.printStackTrace();
                } finally {
                    endLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = endLatch.await(60, TimeUnit.SECONDS);
        executor.shutdown();

        assertTrue(completed, "高并发转账不应该导致死锁（60秒超时）");
        assertFalse(hasError.get(), "不应该有错误发生");

        double totalFinalMoney = 0.0;
        for (UUID player : players) {
            totalFinalMoney += dbManager.getBalance(player);
        }

        assertEquals(totalInitialMoney, totalFinalMoney, 0.001, "总金额应该保持不变（无数据丢失）");

        System.out.println("成功转账次数: " + successCount.get());
        System.out.println("失败转账次数（余额不足等）: " + failCount.get());
        System.out.println("初始总金额: " + totalInitialMoney);
        System.out.println("最终总金额: " + totalFinalMoney);
    }

    @Test
    @Order(6)
    @DisplayName("测试转账和查询混合操作 - 无死锁")
    void testMixedOperations() throws InterruptedException {
        int threadCount = 20;
        UUID playerA = UUID.randomUUID();
        UUID playerB = UUID.randomUUID();
        
        dbManager.createAccount(playerA, "PlayerA", 10000.0);
        dbManager.createAccount(playerB, "PlayerB", 10000.0);

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(threadCount);
        AtomicBoolean hasError = new AtomicBoolean(false);

        for (int i = 0; i < threadCount; i++) {
            final int idx = i;
            executor.submit(() -> {
                try {
                    startLatch.await();
                    ThreadLocalRandom random = ThreadLocalRandom.current();
                    
                    for (int j = 0; j < 50; j++) {
                        int opType = random.nextInt(4);
                        switch (opType) {
                            case 0:
                                dbManager.getBalance(playerA);
                                break;
                            case 1:
                                dbManager.getBalance(playerB);
                                break;
                            case 2:
                                dbManager.transfer(playerA, playerB, 10.0);
                                break;
                            case 3:
                                dbManager.transfer(playerB, playerA, 10.0);
                                break;
                        }
                    }
                } catch (Exception e) {
                    hasError.set(true);
                    e.printStackTrace();
                } finally {
                    endLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = endLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertTrue(completed, "混合操作不应该导致死锁（30秒超时）");
        assertFalse(hasError.get(), "不应该有错误发生");

        double totalMoney = dbManager.getBalance(playerA) + dbManager.getBalance(playerB);
        assertEquals(20000.0, totalMoney, 0.001, "总金额应该保持不变");
    }

    @Test
    @Order(7)
    @DisplayName("测试连接池在高并发下的复用")
    void testConnectionPoolReuse() throws InterruptedException {
        int threadCount = 30;
        UUID testUUID = UUID.randomUUID();
        dbManager.createAccount(testUUID, "TestPlayer", 1000.0);

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch endLatch = new CountDownLatch(threadCount);
        AtomicBoolean hasError = new AtomicBoolean(false);

        for (int i = 0; i < threadCount; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int j = 0; j < 20; j++) {
                        dbManager.getBalance(testUUID);
                        dbManager.addBalance(testUUID, 1.0);
                        dbManager.removeBalance(testUUID, 1.0);
                    }
                } catch (Exception e) {
                    hasError.set(true);
                    e.printStackTrace();
                } finally {
                    endLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        boolean completed = endLatch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        assertTrue(completed, "连接池复用测试不应该导致死锁（30秒超时）");
        assertFalse(hasError.get(), "不应该有错误发生");
        
        assertEquals(1000.0, dbManager.getBalance(testUUID), 0.001, "余额应该保持不变");
    }
}

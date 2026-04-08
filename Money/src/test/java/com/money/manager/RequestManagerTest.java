package com.money.manager;

import com.money.config.ConfigManager;
import org.junit.jupiter.api.*;

import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * RequestManager 单元测试
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RequestManagerTest {

    private static RequestManager requestManager;
    private static ConfigManager configManager;
    private static Logger logger;

    @BeforeEach
    void setUp() {
        logger = Logger.getLogger("TestLogger");
        
        // Mock ConfigManager
        configManager = mock(ConfigManager.class);
        when(configManager.getRequestTimeout()).thenReturn(60);
        when(configManager.getMaxPendingRequests()).thenReturn(5);
        
        requestManager = new RequestManager(configManager, logger);
    }

    @Test
    @Order(1)
    @DisplayName("测试创建索取请求")
    void testCreateRequest() {
        UUID requesterUUID = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();

        boolean result = requestManager.createRequest(
            requesterUUID, "Requester",
            targetUUID, "Target",
            100.0
        );

        assertTrue(result, "创建请求应该成功");
        assertTrue(requestManager.hasPendingRequest(targetUUID), "应该有待处理请求");
        assertEquals(1, requestManager.getPendingRequestCount(), "待处理请求数量应该为1");
    }

    @Test
    @Order(2)
    @DisplayName("测试同一索取者重复创建请求")
    void testDuplicateRequestFromSameRequester() {
        UUID requesterUUID = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();

        assertTrue(requestManager.createRequest(
            requesterUUID, "Requester",
            targetUUID, "Target",
            100.0
        ), "首次创建应该成功");

        // 同一索取者向同一目标再次发送请求应该失败
        assertFalse(requestManager.createRequest(
            requesterUUID, "Requester",
            targetUUID, "Target",
            200.0
        ), "同一索取者重复创建应该失败");

        assertEquals(1, requestManager.getPendingRequestCount(), "待处理请求数量应该仍为1");
    }

    @Test
    @Order(3)
    @DisplayName("测试获取待处理请求")
    void testGetPendingRequest() {
        UUID requesterUUID = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();
        double amount = 150.0;

        requestManager.createRequest(
            requesterUUID, "Requester",
            targetUUID, "Target",
            amount
        );

        RequestManager.MoneyRequest request = requestManager.getPendingRequest(targetUUID);

        assertNotNull(request, "请求不应为空");
        assertEquals(requesterUUID, request.getRequesterUUID(), "索取者UUID应该匹配");
        assertEquals("Requester", request.getRequesterName(), "索取者名称应该匹配");
        assertEquals(targetUUID, request.getTargetUUID(), "目标UUID应该匹配");
        assertEquals("Target", request.getTargetName(), "目标名称应该匹配");
        assertEquals(amount, request.getAmount(), 0.001, "金额应该匹配");
    }

    @Test
    @Order(4)
    @DisplayName("测试接受请求")
    void testAcceptRequest() {
        UUID requesterUUID = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();
        double amount = 100.0;

        requestManager.createRequest(
            requesterUUID, "Requester",
            targetUUID, "Target",
            amount
        );

        RequestManager.MoneyRequest request = requestManager.acceptRequestForTest(targetUUID);

        assertNotNull(request, "接受的请求不应为空");
        assertEquals(amount, request.getAmount(), 0.001, "金额应该匹配");
        assertFalse(requestManager.hasPendingRequest(targetUUID), "请求应该被移除");
        assertEquals(0, requestManager.getPendingRequestCount(), "待处理请求数量应该为0");
    }

    @Test
    @Order(5)
    @DisplayName("测试拒绝请求")
    void testRefuseRequest() {
        UUID requesterUUID = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();

        requestManager.createRequest(
            requesterUUID, "Requester",
            targetUUID, "Target",
            100.0
        );

        RequestManager.MoneyRequest request = requestManager.refuseRequestForTest(targetUUID);

        assertNotNull(request, "拒绝的请求不应为空");
        assertFalse(requestManager.hasPendingRequest(targetUUID), "请求应该被移除");
        assertEquals(0, requestManager.getPendingRequestCount(), "待处理请求数量应该为0");
    }

    @Test
    @Order(6)
    @DisplayName("测试接受不存在的请求")
    void testAcceptNonExistentRequest() {
        UUID targetUUID = UUID.randomUUID();

        RequestManager.MoneyRequest request = requestManager.acceptRequestForTest(targetUUID);

        assertNull(request, "不存在的请求应该返回null");
    }

    @Test
    @Order(7)
    @DisplayName("测试拒绝不存在的请求")
    void testRefuseNonExistentRequest() {
        UUID targetUUID = UUID.randomUUID();

        RequestManager.MoneyRequest request = requestManager.refuseRequestForTest(targetUUID);

        assertNull(request, "不存在的请求应该返回null");
    }

    @Test
    @Order(8)
    @DisplayName("测试向自己索取")
    void testRequestToSelf() {
        UUID uuid = UUID.randomUUID();

        boolean result = requestManager.createRequest(
            uuid, "Player",
            uuid, "Player",
            100.0
        );

        assertFalse(result, "向自己索取应该失败");
        assertEquals(0, requestManager.getPendingRequestCount(), "不应该有待处理请求");
    }

    @Test
    @Order(9)
    @DisplayName("测试无效金额")
    void testInvalidAmount() {
        UUID requesterUUID = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();

        assertFalse(requestManager.createRequest(
            requesterUUID, "Requester",
            targetUUID, "Target",
            0
        ), "零金额应该失败");

        assertFalse(requestManager.createRequest(
            requesterUUID, "Requester",
            targetUUID, "Target",
            -100.0
        ), "负数金额应该失败");

        assertEquals(0, requestManager.getPendingRequestCount(), "不应该有待处理请求");
    }

    @Test
    @Order(10)
    @DisplayName("测试空参数")
    void testNullParameters() {
        UUID validUUID = UUID.randomUUID();

        assertFalse(requestManager.createRequest(
            null, "Requester",
            validUUID, "Target",
            100.0
        ), "null 索取者UUID应该失败");

        assertFalse(requestManager.createRequest(
            validUUID, "Requester",
            null, "Target",
            100.0
        ), "null 目标UUID应该失败");

        assertNull(requestManager.getPendingRequest(null), "null UUID获取应该返回null");
        assertFalse(requestManager.hasPendingRequest(null), "null UUID检查应该返回false");
    }

    @Test
    @Order(11)
    @DisplayName("测试多个请求")
    void testMultipleRequests() {
        UUID requester1 = UUID.randomUUID();
        UUID requester2 = UUID.randomUUID();
        UUID target1 = UUID.randomUUID();
        UUID target2 = UUID.randomUUID();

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

        assertTrue(requestManager.hasPendingRequest(target1), "Target1应该有待处理请求");
        assertTrue(requestManager.hasPendingRequest(target2), "Target2应该有待处理请求");
    }

    @Test
    @Order(12)
    @DisplayName("测试关闭管理器")
    void testShutdown() {
        UUID requesterUUID = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();

        requestManager.createRequest(
            requesterUUID, "Requester",
            targetUUID, "Target",
            100.0
        );

        assertEquals(1, requestManager.getPendingRequestCount(), "应该有1个待处理请求");

        requestManager.shutdown();

        assertEquals(0, requestManager.getPendingRequestCount(), "关闭后应该没有待处理请求");
        assertFalse(requestManager.hasPendingRequest(targetUUID), "关闭后不应该有待处理请求");
    }

    @Test
    @Order(13)
    @DisplayName("测试请求时间戳")
    void testRequestTimestamp() {
        UUID requesterUUID = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();

        long beforeCreate = System.currentTimeMillis();

        requestManager.createRequest(
            requesterUUID, "Requester",
            targetUUID, "Target",
            100.0
        );

        long afterCreate = System.currentTimeMillis();

        RequestManager.MoneyRequest request = requestManager.getPendingRequest(targetUUID);

        assertNotNull(request, "请求不应为空");
        assertTrue(request.getTimestamp() >= beforeCreate, "时间戳应该在创建之后");
        assertTrue(request.getTimestamp() <= afterCreate, "时间戳应该在创建之前");
    }

    @Test
    @Order(14)
    @DisplayName("测试请求toString")
    void testRequestToString() {
        UUID requesterUUID = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();

        requestManager.createRequest(
            requesterUUID, "Requester",
            targetUUID, "Target",
            100.0
        );

        RequestManager.MoneyRequest request = requestManager.getPendingRequest(targetUUID);

        String str = request.toString();
        assertNotNull(str, "toString不应为空");
        assertTrue(str.contains("Requester"), "toString应该包含索取者名称");
        assertTrue(str.contains("Target"), "toString应该包含目标名称");
        assertTrue(str.contains("100"), "toString应该包含金额");
    }

    @Test
    @Order(15)
    @DisplayName("测试同一索取者向不同目标发送请求")
    void testSameRequesterMultipleTargets() {
        UUID requesterUUID = UUID.randomUUID();
        UUID target1 = UUID.randomUUID();
        UUID target2 = UUID.randomUUID();

        assertTrue(requestManager.createRequest(
            requesterUUID, "Requester",
            target1, "Target1",
            100.0
        ), "向Target1的请求应该成功");

        assertTrue(requestManager.createRequest(
            requesterUUID, "Requester",
            target2, "Target2",
            200.0
        ), "向Target2的请求应该成功");

        assertEquals(2, requestManager.getPendingRequestCount(), "应该有2个待处理请求");
    }

    @Test
    @Order(16)
    @DisplayName("测试多个索取者向同一目标发送请求")
    void testMultipleRequestersToSameTarget() {
        UUID requester1 = UUID.randomUUID();
        UUID requester2 = UUID.randomUUID();
        UUID requester3 = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();

        assertTrue(requestManager.createRequest(
            requester1, "Requester1",
            targetUUID, "Target",
            100.0
        ), "第一个索取者的请求应该成功");

        assertTrue(requestManager.createRequest(
            requester2, "Requester2",
            targetUUID, "Target",
            200.0
        ), "第二个索取者的请求应该成功");

        assertTrue(requestManager.createRequest(
            requester3, "Requester3",
            targetUUID, "Target",
            300.0
        ), "第三个索取者的请求应该成功");

        assertEquals(3, requestManager.getPendingRequestCount(), "应该有3个待处理请求");
        assertEquals(3, requestManager.getPendingRequestCountForPlayer(targetUUID), "目标玩家应该有3个待处理请求");
    }

    @Test
    @Order(17)
    @DisplayName("测试max-pending限制")
    void testMaxPendingLimit() {
        // 设置max-pending为3
        when(configManager.getMaxPendingRequests()).thenReturn(3);
        RequestManager limitedManager = new RequestManager(configManager, logger);

        UUID targetUUID = UUID.randomUUID();

        // 创建3个请求应该都成功
        for (int i = 1; i <= 3; i++) {
            assertTrue(limitedManager.createRequest(
                UUID.randomUUID(), "Requester" + i,
                targetUUID, "Target",
                100.0 * i
            ), "第" + i + "个请求应该成功");
        }

        assertEquals(3, limitedManager.getPendingRequestCountForPlayer(targetUUID), "应该有3个待处理请求");

        // 第4个请求应该失败（达到上限）
        assertFalse(limitedManager.createRequest(
            UUID.randomUUID(), "Requester4",
            targetUUID, "Target",
            400.0
        ), "超过max-pending限制的请求应该失败");

        assertEquals(3, limitedManager.getPendingRequestCountForPlayer(targetUUID), "待处理请求数量应该仍为3");
    }

    @Test
    @Order(18)
    @DisplayName("测试获取所有待处理请求列表")
    void testGetPendingRequests() {
        UUID requester1 = UUID.randomUUID();
        UUID requester2 = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();

        requestManager.createRequest(requester1, "Requester1", targetUUID, "Target", 100.0);
        requestManager.createRequest(requester2, "Requester2", targetUUID, "Target", 200.0);

        var requests = requestManager.getPendingRequests(targetUUID);

        assertEquals(2, requests.size(), "应该返回2个请求");
        assertEquals("Requester1", requests.get(0).getRequesterName(), "第一个请求应该是Requester1");
        assertEquals("Requester2", requests.get(1).getRequesterName(), "第二个请求应该是Requester2");
    }

    @Test
    @Order(19)
    @DisplayName("测试接受请求后可以接收新请求")
    void testAcceptThenNewRequest() {
        UUID requester1 = UUID.randomUUID();
        UUID requester2 = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();

        // 创建第一个请求
        assertTrue(requestManager.createRequest(
            requester1, "Requester1",
            targetUUID, "Target",
            100.0
        ), "第一个请求应该成功");

        // 接受请求
        RequestManager.MoneyRequest accepted = requestManager.acceptRequestForTest(targetUUID);
        assertNotNull(accepted, "接受的请求不应为空");
        assertEquals("Requester1", accepted.getRequesterName(), "接受的应该是Requester1的请求");

        // 现在可以接收新请求
        assertTrue(requestManager.createRequest(
            requester2, "Requester2",
            targetUUID, "Target",
            200.0
        ), "接受后应该可以接收新请求");

        assertEquals(1, requestManager.getPendingRequestCountForPlayer(targetUUID), "应该有1个待处理请求");
    }

    @Test
    @Order(20)
    @DisplayName("测试FIFO顺序处理请求")
    void testFIFOOrder() {
        UUID requester1 = UUID.randomUUID();
        UUID requester2 = UUID.randomUUID();
        UUID requester3 = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();

        requestManager.createRequest(requester1, "First", targetUUID, "Target", 100.0);
        requestManager.createRequest(requester2, "Second", targetUUID, "Target", 200.0);
        requestManager.createRequest(requester3, "Third", targetUUID, "Target", 300.0);

        // 接受请求应该按FIFO顺序
        RequestManager.MoneyRequest first = requestManager.acceptRequestForTest(targetUUID);
        assertEquals("First", first.getRequesterName(), "第一个接受的应该是First");

        RequestManager.MoneyRequest second = requestManager.acceptRequestForTest(targetUUID);
        assertEquals("Second", second.getRequesterName(), "第二个接受的应该是Second");

        RequestManager.MoneyRequest third = requestManager.acceptRequestForTest(targetUUID);
        assertEquals("Third", third.getRequesterName(), "第三个接受的应该是Third");

        assertEquals(0, requestManager.getPendingRequestCount(), "所有请求都应该被处理");
    }

    @Test
    @Order(21)
    @DisplayName("测试请求ID唯一性")
    void testRequestIdUniqueness() {
        UUID requester1 = UUID.randomUUID();
        UUID requester2 = UUID.randomUUID();
        UUID targetUUID = UUID.randomUUID();

        requestManager.createRequest(requester1, "Requester1", targetUUID, "Target", 100.0);
        requestManager.createRequest(requester2, "Requester2", targetUUID, "Target", 200.0);

        var requests = requestManager.getPendingRequests(targetUUID);
        
        assertNotNull(requests.get(0).getRequestId(), "请求ID不应为空");
        assertNotNull(requests.get(1).getRequestId(), "请求ID不应为空");
        assertNotEquals(requests.get(0).getRequestId(), requests.get(1).getRequestId(), "请求ID应该唯一");
    }
}

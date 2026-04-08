package com.money.manager;

import com.money.Money;
import com.money.config.ConfigManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * 索取请求管理器
 * 管理玩家间的金额索取请求
 * 支持每个玩家同时收到多个待处理请求 (由 max-pending 配置控制)
 */
public class RequestManager {

    private final Money plugin;
    private final ConfigManager configManager;
    private final Logger logger;
    
    // 存储待处理的请求: 被索取者UUID -> 请求列表
    private final Map<UUID, List<MoneyRequest>> pendingRequests;
    
    // 存储超时任务: 请求ID -> 超时任务
    private final Map<String, BukkitTask> timeoutTasks;

    public RequestManager(Money plugin) {
        this.plugin = plugin;
        this.configManager = plugin.getConfigManager();
        this.logger = plugin.getLogger();
        this.pendingRequests = new ConcurrentHashMap<>();
        this.timeoutTasks = new ConcurrentHashMap<>();
        logger.info("[Request] 请求管理器初始化完成, 最大待处理请求数: " + configManager.getMaxPendingRequests());
    }

    /**
     * 测试用构造函数
     */
    public RequestManager(ConfigManager configManager, Logger logger) {
        this.plugin = null;
        this.configManager = configManager;
        this.logger = logger;
        this.pendingRequests = new ConcurrentHashMap<>();
        this.timeoutTasks = new ConcurrentHashMap<>();
    }

    /**
     * 创建索取请求
     * @param requester 索取者
     * @param target 被索取者
     * @param amount 金额
     * @return 是否成功创建
     */
    public boolean createRequest(Player requester, Player target, double amount) {
        if (requester == null || target == null) {
            logger.warning("[Request] createRequest: 玩家参数为空");
            return false;
        }
        
        if (amount <= 0) {
            logger.warning("[Request] createRequest: 金额必须为正数 Amount=" + amount);
            return false;
        }
        
        if (requester.equals(target)) {
            logger.warning("[Request] createRequest: 不能向自己索取");
            return false;
        }
        
        UUID targetUUID = target.getUniqueId();
        UUID requesterUUID = requester.getUniqueId();
        
        // 获取目标玩家的待处理请求列表
        List<MoneyRequest> targetRequests = pendingRequests.computeIfAbsent(targetUUID, k -> new ArrayList<>());
        
        synchronized (targetRequests) {
            // 检查是否达到最大待处理请求数
            int maxPending = configManager.getMaxPendingRequests();
            if (targetRequests.size() >= maxPending) {
                logger.info("[Request] createRequest: 目标玩家待处理请求已达上限 Target=" + target.getName() + " Max=" + maxPending);
                return false;
            }
            
            // 检查是否已有来自同一索取者的请求
            boolean hasSameRequester = targetRequests.stream()
                .anyMatch(r -> r.getRequesterUUID().equals(requesterUUID));
            if (hasSameRequester) {
                logger.info("[Request] createRequest: 已有来自该玩家的待处理请求 Requester=" + requester.getName());
                return false;
            }
            
            // 创建请求
            String requestId = UUID.randomUUID().toString();
            MoneyRequest request = new MoneyRequest(
                requestId,
                requesterUUID,
                requester.getName(),
                targetUUID,
                target.getName(),
                amount,
                System.currentTimeMillis()
            );
            
            targetRequests.add(request);
            logger.info("[Request] 创建索取请求: " + requester.getName() + " -> " + target.getName() + 
                " 金额: " + amount + " (待处理: " + targetRequests.size() + "/" + maxPending + ")");
            
            // 设置超时任务（仅在插件环境下）
            if (plugin != null) {
                int timeout = configManager.getRequestTimeout();
                BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    handleTimeout(targetUUID, requestId);
                }, timeout * 20L);
                
                timeoutTasks.put(requestId, task);
                logger.fine("[Request] 设置超时任务 RequestId=" + requestId + " Timeout=" + timeout + "s");
            }
        }
        
        return true;
    }

    /**
     * 创建索取请求（测试用，不需要 Player 对象）
     */
    public boolean createRequest(UUID requesterUUID, String requesterName, UUID targetUUID, String targetName, double amount) {
        if (requesterUUID == null || targetUUID == null) {
            logger.warning("[Request] createRequest: UUID 为空");
            return false;
        }
        
        if (amount <= 0) {
            logger.warning("[Request] createRequest: 金额必须为正数 Amount=" + amount);
            return false;
        }
        
        if (requesterUUID.equals(targetUUID)) {
            logger.warning("[Request] createRequest: 不能向自己索取");
            return false;
        }
        
        List<MoneyRequest> targetRequests = pendingRequests.computeIfAbsent(targetUUID, k -> new ArrayList<>());
        
        synchronized (targetRequests) {
            int maxPending = configManager.getMaxPendingRequests();
            if (targetRequests.size() >= maxPending) {
                logger.info("[Request] createRequest: 目标玩家待处理请求已达上限 Target=" + targetName + " Max=" + maxPending);
                return false;
            }
            
            boolean hasSameRequester = targetRequests.stream()
                .anyMatch(r -> r.getRequesterUUID().equals(requesterUUID));
            if (hasSameRequester) {
                logger.info("[Request] createRequest: 已有来自该玩家的待处理请求 Requester=" + requesterName);
                return false;
            }
            
            String requestId = UUID.randomUUID().toString();
            MoneyRequest request = new MoneyRequest(
                requestId,
                requesterUUID,
                requesterName,
                targetUUID,
                targetName,
                amount,
                System.currentTimeMillis()
            );
            
            targetRequests.add(request);
            logger.info("[Request] 创建索取请求: " + requesterName + " -> " + targetName + " 金额: " + amount);
        }
        
        return true;
    }

    /**
     * 获取玩家的所有待处理请求
     */
    public List<MoneyRequest> getPendingRequests(UUID targetUUID) {
        if (targetUUID == null) {
            return Collections.emptyList();
        }
        List<MoneyRequest> requests = pendingRequests.get(targetUUID);
        return requests != null ? new ArrayList<>(requests) : Collections.emptyList();
    }

    /**
     * 获取玩家的第一个待处理请求 (兼容旧接口)
     */
    public MoneyRequest getPendingRequest(UUID targetUUID) {
        if (targetUUID == null) {
            return null;
        }
        List<MoneyRequest> requests = pendingRequests.get(targetUUID);
        if (requests != null && !requests.isEmpty()) {
            synchronized (requests) {
                return requests.isEmpty() ? null : requests.get(0);
            }
        }
        return null;
    }

    /**
     * 接受请求 (接受第一个待处理请求)
     * 同步版本 - 用于非异步场景
     */
    public boolean acceptRequest(Player target) {
        if (target == null) {
            logger.warning("[Request] acceptRequest: 玩家参数为空");
            return false;
        }
        
        UUID targetUUID = target.getUniqueId();
        MoneyRequest request = removeFirstRequest(targetUUID);
        
        if (request == null) {
            logger.info("[Request] acceptRequest: 没有待处理的请求 Target=" + target.getName());
            return false;
        }
        
        // 取消超时任务
        cancelTimeoutTask(request.getRequestId());
        
        // 执行转账
        if (plugin != null) {
            EconomyManager economyManager = plugin.getEconomyManager();
            boolean success = economyManager.transfer(targetUUID, request.getRequesterUUID(), request.getAmount());
            
            if (success) {
                Player requester = Bukkit.getPlayer(request.getRequesterUUID());
                if (requester != null && requester.isOnline()) {
                    String message = configManager.formatMessage("request-accepted-notify",
                        "player", target.getName(),
                        "amount", economyManager.formatBalance(request.getAmount()),
                        "currency", economyManager.getCurrencyName()
                    );
                    requester.sendMessage(message);
                }
                
                String message = configManager.formatMessage("request-accepted",
                    "player", request.getRequesterName(),
                    "amount", economyManager.formatBalance(request.getAmount()),
                    "currency", economyManager.getCurrencyName()
                );
                target.sendMessage(message);
                
                logger.info("[Request] 索取请求被接受: " + request.getRequesterName() + " <- " + target.getName() + " 金额: " + request.getAmount());
            } else {
                logger.warning("[Request] 索取请求接受失败（转账失败）: " + request.getRequesterName() + " <- " + target.getName());
            }
            
            return success;
        }
        
        logger.info("[Request] 索取请求被接受（测试模式）: " + request.getRequesterName() + " <- " + target.getName());
        return true;
    }

    /**
     * 异步接受请求 - 防止双重支付的原子性操作
     * 先同步移除请求，再异步执行转账
     * @param target 被索取者
     * @param scheduler Bukkit调度器
     * @param plugin 插件实例
     */
    public void acceptRequestAsync(Player target, org.bukkit.scheduler.BukkitScheduler scheduler, Money plugin) {
        if (target == null) {
            logger.warning("[Request] acceptRequestAsync: 玩家参数为空");
            return;
        }
        
        UUID targetUUID = target.getUniqueId();
        
        // 原子性地移除请求 - 在主线程同步执行，防止竞态条件
        MoneyRequest request = removeFirstRequest(targetUUID);
        
        if (request == null) {
            target.sendMessage(configManager.getPrefixedMessage("no-pending-request"));
            logger.info("[Request] acceptRequestAsync: 没有待处理的请求 Target=" + target.getName());
            return;
        }
        
        // 取消超时任务
        cancelTimeoutTask(request.getRequestId());
        
        final UUID requesterUUID = request.getRequesterUUID();
        final double amount = request.getAmount();
        final String requesterName = request.getRequesterName();
        
        logger.info("[Request] 开始处理索取请求: " + requesterName + " <- " + target.getName() + " 金额: " + amount);
        
        // 异步执行转账
        scheduler.runTaskAsynchronously(plugin, () -> {
            EconomyManager economyManager = plugin.getEconomyManager();
            
            // 检查余额
            if (!economyManager.hasEnough(targetUUID, amount)) {
                scheduler.runTask(plugin, () -> {
                    target.sendMessage(configManager.getPrefixedMessage("insufficient-balance"));
                    logger.info("[Request] 索取请求失败（余额不足）: " + requesterName + " <- " + target.getName());
                });
                return;
            }
            
            // 执行转账
            boolean success = economyManager.transfer(targetUUID, requesterUUID, amount);
            
            // 回到主线程发送消息
            scheduler.runTask(plugin, () -> {
                if (success) {
                    // 通知被索取者
                    String message = configManager.formatMessage("request-accepted",
                        "player", requesterName,
                        "amount", economyManager.formatBalance(amount),
                        "currency", economyManager.getCurrencyName()
                    );
                    target.sendMessage(message);
                    
                    // 通知索取者
                    Player requester = Bukkit.getPlayer(requesterUUID);
                    if (requester != null && requester.isOnline()) {
                        String requesterMessage = configManager.formatMessage("request-accepted-notify",
                            "player", target.getName(),
                            "amount", economyManager.formatBalance(amount),
                            "currency", economyManager.getCurrencyName()
                        );
                        requester.sendMessage(requesterMessage);
                    }
                    
                    logger.info("[Request] 索取请求被接受: " + requesterName + " <- " + target.getName() + " 金额: " + amount);
                } else {
                    target.sendMessage(configManager.getPrefixedMessage("give-failed"));
                    logger.warning("[Request] 索取请求接受失败（转账失败）: " + requesterName + " <- " + target.getName());
                }
            });
        });
    }

    /**
     * 接受请求（测试用，返回请求信息）
     */
    public MoneyRequest acceptRequestForTest(UUID targetUUID) {
        if (targetUUID == null) {
            return null;
        }
        
        MoneyRequest request = removeFirstRequest(targetUUID);
        if (request != null) {
            cancelTimeoutTask(request.getRequestId());
            logger.info("[Request] 索取请求被接受（测试）: " + request.getRequesterName() + " <- " + request.getTargetName());
        }
        return request;
    }

    /**
     * 拒绝请求 (拒绝第一个待处理请求)
     */
    public boolean refuseRequest(Player target) {
        if (target == null) {
            logger.warning("[Request] refuseRequest: 玩家参数为空");
            return false;
        }
        
        UUID targetUUID = target.getUniqueId();
        MoneyRequest request = removeFirstRequest(targetUUID);
        
        if (request == null) {
            logger.info("[Request] refuseRequest: 没有待处理的请求 Target=" + target.getName());
            return false;
        }
        
        cancelTimeoutTask(request.getRequestId());
        
        if (plugin != null) {
            Player requester = Bukkit.getPlayer(request.getRequesterUUID());
            if (requester != null && requester.isOnline()) {
                String message = configManager.formatMessage("request-refused-notify",
                    "player", target.getName()
                );
                requester.sendMessage(message);
            }
            
            String message = configManager.formatMessage("request-refused",
                "player", request.getRequesterName()
            );
            target.sendMessage(message);
        }
        
        logger.info("[Request] 索取请求被拒绝: " + request.getRequesterName() + " <- " + target.getName());
        
        return true;
    }

    /**
     * 拒绝请求（测试用）
     */
    public MoneyRequest refuseRequestForTest(UUID targetUUID) {
        if (targetUUID == null) {
            return null;
        }
        
        MoneyRequest request = removeFirstRequest(targetUUID);
        if (request != null) {
            cancelTimeoutTask(request.getRequestId());
            logger.info("[Request] 索取请求被拒绝（测试）: " + request.getRequesterName() + " <- " + request.getTargetName());
        }
        return request;
    }

    /**
     * 移除并返回第一个请求
     */
    private MoneyRequest removeFirstRequest(UUID targetUUID) {
        List<MoneyRequest> requests = pendingRequests.get(targetUUID);
        if (requests == null || requests.isEmpty()) {
            return null;
        }
        
        synchronized (requests) {
            if (requests.isEmpty()) {
                return null;
            }
            MoneyRequest request = requests.remove(0);
            
            // 如果列表为空，移除整个条目
            if (requests.isEmpty()) {
                pendingRequests.remove(targetUUID);
            }
            
            return request;
        }
    }

    /**
     * 处理请求超时
     */
    private void handleTimeout(UUID targetUUID, String requestId) {
        List<MoneyRequest> requests = pendingRequests.get(targetUUID);
        if (requests == null) {
            return;
        }
        
        MoneyRequest request = null;
        synchronized (requests) {
            Iterator<MoneyRequest> iterator = requests.iterator();
            while (iterator.hasNext()) {
                MoneyRequest r = iterator.next();
                if (r.getRequestId().equals(requestId)) {
                    request = r;
                    iterator.remove();
                    break;
                }
            }
            
            if (requests.isEmpty()) {
                pendingRequests.remove(targetUUID);
            }
        }
        
        timeoutTasks.remove(requestId);
        
        if (request == null) {
            return;
        }
        
        logger.info("[Request] 索取请求超时: " + request.getRequesterName() + " -> " + request.getTargetName());
        
        if (plugin != null) {
            Player target = Bukkit.getPlayer(targetUUID);
            if (target != null && target.isOnline()) {
                String message = configManager.formatMessage("request-timeout",
                    "player", request.getRequesterName()
                );
                target.sendMessage(message);
            }
        }
    }

    /**
     * 取消超时任务
     */
    private void cancelTimeoutTask(String requestId) {
        BukkitTask task = timeoutTasks.remove(requestId);
        if (task != null) {
            task.cancel();
            logger.fine("[Request] 取消超时任务 RequestId=" + requestId);
        }
    }

    /**
     * 检查是否有待处理请求
     */
    public boolean hasPendingRequest(UUID targetUUID) {
        if (targetUUID == null) {
            return false;
        }
        List<MoneyRequest> requests = pendingRequests.get(targetUUID);
        return requests != null && !requests.isEmpty();
    }

    /**
     * 获取玩家待处理请求数量
     */
    public int getPendingRequestCountForPlayer(UUID targetUUID) {
        if (targetUUID == null) {
            return 0;
        }
        List<MoneyRequest> requests = pendingRequests.get(targetUUID);
        return requests != null ? requests.size() : 0;
    }

    /**
     * 获取总待处理请求数量
     */
    public int getPendingRequestCount() {
        return pendingRequests.values().stream()
            .mapToInt(List::size)
            .sum();
    }

    /**
     * 关闭管理器，清理资源
     */
    public void shutdown() {
        logger.info("[Request] 关闭请求管理器，清理 " + getPendingRequestCount() + " 个待处理请求");
        
        for (BukkitTask task : timeoutTasks.values()) {
            task.cancel();
        }
        timeoutTasks.clear();
        pendingRequests.clear();
        
        logger.info("[Request] 请求管理器已关闭");
    }

    /**
     * 索取请求数据类
     */
    public static class MoneyRequest {
        private final String requestId;
        private final UUID requesterUUID;
        private final String requesterName;
        private final UUID targetUUID;
        private final String targetName;
        private final double amount;
        private final long timestamp;

        public MoneyRequest(String requestId, UUID requesterUUID, String requesterName, 
                          UUID targetUUID, String targetName, double amount, long timestamp) {
            this.requestId = requestId;
            this.requesterUUID = requesterUUID;
            this.requesterName = requesterName;
            this.targetUUID = targetUUID;
            this.targetName = targetName;
            this.amount = amount;
            this.timestamp = timestamp;
        }

        public String getRequestId() {
            return requestId;
        }

        public UUID getRequesterUUID() {
            return requesterUUID;
        }

        public String getRequesterName() {
            return requesterName;
        }

        public UUID getTargetUUID() {
            return targetUUID;
        }

        public String getTargetName() {
            return targetName;
        }

        public double getAmount() {
            return amount;
        }

        public long getTimestamp() {
            return timestamp;
        }

        @Override
        public String toString() {
            return "MoneyRequest{" +
                    "id=" + requestId +
                    ", requester=" + requesterName +
                    ", target=" + targetName +
                    ", amount=" + amount +
                    ", timestamp=" + timestamp +
                    '}';
        }
    }
}

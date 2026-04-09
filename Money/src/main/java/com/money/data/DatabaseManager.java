package com.money.data;

import com.money.PluginInterface;

import java.io.File;
import java.sql.*;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DatabaseManager {

    private static final int MAX_POOL_SIZE = 5;
    private static final int CONNECTION_TIMEOUT_SECONDS = 5;
    private static final int QUERY_TIMEOUT_SECONDS = 5;
    
    private final PluginInterface plugin;
    private final Logger logger;
    private final String databasePath;
    private final String jdbcUrl;
    private final boolean isH2Database;
    
    private final BlockingQueue<PooledConnection> connectionPool = new LinkedBlockingQueue<>(MAX_POOL_SIZE);
    private final AtomicInteger activeConnections = new AtomicInteger(0);
    private final ReentrantLock poolLock = new ReentrantLock();
    
    private final ExecutorService queryExecutor = Executors.newCachedThreadPool();
    
    private volatile boolean initialized = false;

    public DatabaseManager(PluginInterface plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.databasePath = plugin.getDataFolder().getAbsolutePath() + File.separator + "money.db";
        this.jdbcUrl = "jdbc:sqlite:" + databasePath;
        this.isH2Database = false;
    }

    public DatabaseManager(String dbPath, Logger logger) {
        this.plugin = null;
        this.logger = logger;
        this.databasePath = dbPath;
        if (dbPath.startsWith("jdbc:h2:")) {
            this.jdbcUrl = dbPath;
            this.isH2Database = true;
        } else {
            this.jdbcUrl = "jdbc:sqlite:" + dbPath;
            this.isH2Database = false;
        }
    }

    public boolean initialize() {
        logger.info("[DB] 开始初始化数据库...");
        try {
            if (plugin != null && !plugin.getDataFolder().exists()) {
                boolean created = plugin.getDataFolder().mkdirs();
                logger.info("[DB] 创建数据目录: " + (created ? "成功" : "已存在"));
            }

            if (isH2Database) {
                Class.forName("org.h2.Driver");
            } else {
                Class.forName("org.sqlite.JDBC");
            }
            
            for (int i = 0; i < MAX_POOL_SIZE; i++) {
                Connection conn = createNewConnection();
                if (conn != null) {
                    connectionPool.offer(new PooledConnection(conn));
                    activeConnections.incrementAndGet();
                }
            }
            
            logger.info("[DB] 连接池初始化完成，活跃连接数: " + activeConnections.get());
            
            try (Connection conn = getConnection()) {
                if (conn != null) {
                    createTables(conn);
                }
            }
            
            initialized = true;
            logger.info("[DB] 数据库初始化完成: " + databasePath);
            return true;
        } catch (ClassNotFoundException e) {
            logger.log(Level.SEVERE, "[DB] JDBC 驱动未找到", e);
            return false;
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 数据库初始化失败", e);
            return false;
        }
    }

    private Connection createNewConnection() throws SQLException {
        if (isH2Database) {
            return DriverManager.getConnection(jdbcUrl);
        } else {
            return DriverManager.getConnection(jdbcUrl);
        }
    }

    private void createTables(Connection conn) throws SQLException {
        logger.info("[DB] 创建数据表...");
        
        String autoIncrementType = isH2Database ? "AUTO_INCREMENT" : "AUTOINCREMENT";
        String timestampType = isH2Database ? "TIMESTAMP DEFAULT CURRENT_TIMESTAMP()" : "TIMESTAMP DEFAULT CURRENT_TIMESTAMP";
        
        String createAccountTable = """
            CREATE TABLE IF NOT EXISTS player_accounts (
                uuid VARCHAR(36) PRIMARY KEY,
                player_name VARCHAR(16) NOT NULL,
                balance DOUBLE DEFAULT 0.0,
                created_at %s,
                updated_at %s
            )
            """.formatted(timestampType, timestampType);

        String createTransactionTable = """
            CREATE TABLE IF NOT EXISTS transaction_logs (
                id INTEGER PRIMARY KEY %s,
                from_uuid VARCHAR(36),
                to_uuid VARCHAR(36),
                amount DOUBLE NOT NULL,
                type VARCHAR(20) NOT NULL,
                description VARCHAR(255),
                created_at %s
            )
            """.formatted(autoIncrementType, timestampType);

        String createNameIndex = """
            CREATE INDEX IF NOT EXISTS idx_player_name ON player_accounts(player_name)
            """;

        String createTransactionIndex = """
            CREATE INDEX IF NOT EXISTS idx_transaction_time ON transaction_logs(created_at)
            """;

        try (Statement stmt = conn.createStatement()) {
            stmt.execute(createAccountTable);
            logger.info("[DB] player_accounts 表创建/验证完成");
            
            stmt.execute(createTransactionTable);
            logger.info("[DB] transaction_logs 表创建/验证完成");
            
            stmt.execute(createNameIndex);
            stmt.execute(createTransactionIndex);
            logger.info("[DB] 索引创建/验证完成");
        }
    }

    public Connection getConnection() {
        try {
            PooledConnection pooledConn = connectionPool.poll(CONNECTION_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (pooledConn == null) {
                logger.warning("[DB] 连接池获取超时，尝试创建新连接...");
                poolLock.lock();
                try {
                    if (activeConnections.get() < MAX_POOL_SIZE) {
                        Connection conn = createNewConnection();
                        if (conn != null) {
                            activeConnections.incrementAndGet();
                            return conn;
                        }
                    }
                } finally {
                    poolLock.unlock();
                }
                logger.severe("[DB] 无法获取数据库连接，连接池已满且无法创建新连接");
                return null;
            }
            
            if (pooledConn.isClosed()) {
                logger.info("[DB] 连接已关闭，创建新连接...");
                try {
                    Connection newConn = createNewConnection();
                    if (newConn != null) {
                        return newConn;
                    }
                } catch (SQLException e) {
                    logger.log(Level.WARNING, "[DB] 创建新连接失败", e);
                }
                activeConnections.decrementAndGet();
                return null;
            }
            
            return pooledConn.getConnection();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.warning("[DB] 获取连接被中断");
            return null;
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 获取连接失败", e);
            return null;
        }
    }

    public void releaseConnection(Connection conn) {
        if (conn == null) {
            return;
        }
        
        try {
            if (!conn.isClosed()) {
                if (!conn.getAutoCommit()) {
                    conn.setAutoCommit(true);
                }
                connectionPool.offer(new PooledConnection(conn));
            } else {
                activeConnections.decrementAndGet();
            }
        } catch (SQLException e) {
            logger.log(Level.WARNING, "[DB] 释放连接时出错", e);
            activeConnections.decrementAndGet();
        }
    }

    public void close() {
        logger.info("[DB] 关闭数据库连接池...");
        queryExecutor.shutdown();
        
        PooledConnection pooledConn;
        while ((pooledConn = connectionPool.poll()) != null) {
            try {
                pooledConn.close();
            } catch (SQLException e) {
                logger.log(Level.WARNING, "[DB] 关闭连接失败", e);
            }
        }
        
        activeConnections.set(0);
        initialized = false;
        logger.info("[DB] 数据库连接池已关闭");
    }

    private <T> T executeWithTimeout(Callable<T> task, String operationName) throws SQLException {
        Future<T> future = queryExecutor.submit(task);
        try {
            return future.get(QUERY_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            logger.severe("[DB] 操作超时: " + operationName + " (超过 " + QUERY_TIMEOUT_SECONDS + " 秒)");
            throw new SQLException("操作超时: " + operationName, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            throw new SQLException("操作被中断: " + operationName, e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof SQLException) {
                throw (SQLException) e.getCause();
            }
            throw new SQLException("操作执行失败: " + operationName, e.getCause());
        }
    }

    public boolean accountExists(UUID uuid) {
        if (uuid == null) {
            logger.warning("[DB] accountExists: UUID 为空");
            return false;
        }
        
        Connection conn = getConnection();
        if (conn == null) {
            return false;
        }
        
        try {
            return executeWithTimeout(() -> {
                String sql = "SELECT 1 FROM player_accounts WHERE uuid = ?";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                    stmt.setString(1, uuid.toString());
                    ResultSet rs = stmt.executeQuery();
                    boolean exists = rs.next();
                    logger.fine("[DB] 检查账户存在 UUID=" + uuid + " 结果=" + exists);
                    return exists;
                }
            }, "accountExists");
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 检查账户存在失败 UUID=" + uuid, e);
            return false;
        } finally {
            releaseConnection(conn);
        }
    }

    public boolean accountExistsByName(String playerName) {
        if (playerName == null || playerName.isEmpty()) {
            logger.warning("[DB] accountExistsByName: 玩家名为空");
            return false;
        }
        
        Connection conn = getConnection();
        if (conn == null) {
            return false;
        }
        
        try {
            return executeWithTimeout(() -> {
                String sql = "SELECT 1 FROM player_accounts WHERE player_name = ?";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                    stmt.setString(1, playerName);
                    ResultSet rs = stmt.executeQuery();
                    boolean exists = rs.next();
                    logger.fine("[DB] 检查账户存在 Name=" + playerName + " 结果=" + exists);
                    return exists;
                }
            }, "accountExistsByName");
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 检查账户存在失败 Name=" + playerName, e);
            return false;
        } finally {
            releaseConnection(conn);
        }
    }

    public boolean createAccount(UUID uuid, String playerName, double startingBalance) {
        if (uuid == null || playerName == null || playerName.isEmpty()) {
            logger.warning("[DB] createAccount: 参数无效 UUID=" + uuid + " Name=" + playerName);
            return false;
        }
        
        if (startingBalance < 0) {
            logger.warning("[DB] createAccount: 初始余额不能为负数 Balance=" + startingBalance);
            return false;
        }
        
        logger.info("[DB] 创建玩家账户: " + playerName + " (UUID: " + uuid + ") 初始余额: " + startingBalance);
        
        Connection conn = getConnection();
        if (conn == null) {
            return false;
        }
        
        try {
            return executeWithTimeout(() -> {
                String sql = "INSERT INTO player_accounts (uuid, player_name, balance) VALUES (?, ?, ?)";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                    stmt.setString(1, uuid.toString());
                    stmt.setString(2, playerName);
                    stmt.setDouble(3, startingBalance);
                    stmt.executeUpdate();
                    
                    logTransaction(conn, null, uuid, startingBalance, "CREATE", "账户创建，初始余额: " + startingBalance);
                    logger.info("[DB] 玩家账户创建成功: " + playerName);
                    return true;
                }
            }, "createAccount");
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 创建账户失败 Name=" + playerName, e);
            return false;
        } finally {
            releaseConnection(conn);
        }
    }

    public PlayerAccount getAccount(UUID uuid) {
        if (uuid == null) {
            logger.warning("[DB] getAccount: UUID 为空");
            return null;
        }
        
        Connection conn = getConnection();
        if (conn == null) {
            return null;
        }
        
        try {
            return executeWithTimeout(() -> {
                String sql = "SELECT * FROM player_accounts WHERE uuid = ?";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                    stmt.setString(1, uuid.toString());
                    ResultSet rs = stmt.executeQuery();
                    if (rs.next()) {
                        PlayerAccount account = new PlayerAccount();
                        account.setUuid(UUID.fromString(rs.getString("uuid")));
                        account.setPlayerName(rs.getString("player_name"));
                        account.setBalance(rs.getDouble("balance"));
                        account.setCreatedAt(rs.getTimestamp("created_at"));
                        account.setUpdatedAt(rs.getTimestamp("updated_at"));
                        logger.fine("[DB] 获取账户成功 UUID=" + uuid + " Balance=" + account.getBalance());
                        return account;
                    }
                    logger.fine("[DB] 账户不存在 UUID=" + uuid);
                    return null;
                }
            }, "getAccount");
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 获取账户失败 UUID=" + uuid, e);
            return null;
        } finally {
            releaseConnection(conn);
        }
    }

    public PlayerAccount getAccountByName(String playerName) {
        if (playerName == null || playerName.isEmpty()) {
            logger.warning("[DB] getAccountByName: 玩家名为空");
            return null;
        }
        
        Connection conn = getConnection();
        if (conn == null) {
            return null;
        }
        
        try {
            return executeWithTimeout(() -> {
                String sql = "SELECT * FROM player_accounts WHERE player_name = ?";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                    stmt.setString(1, playerName);
                    ResultSet rs = stmt.executeQuery();
                    if (rs.next()) {
                        PlayerAccount account = new PlayerAccount();
                        account.setUuid(UUID.fromString(rs.getString("uuid")));
                        account.setPlayerName(rs.getString("player_name"));
                        account.setBalance(rs.getDouble("balance"));
                        account.setCreatedAt(rs.getTimestamp("created_at"));
                        account.setUpdatedAt(rs.getTimestamp("updated_at"));
                        logger.fine("[DB] 获取账户成功 Name=" + playerName + " Balance=" + account.getBalance());
                        return account;
                    }
                    logger.fine("[DB] 账户不存在 Name=" + playerName);
                    return null;
                }
            }, "getAccountByName");
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 获取账户失败 Name=" + playerName, e);
            return null;
        } finally {
            releaseConnection(conn);
        }
    }

    public double getBalance(UUID uuid) {
        PlayerAccount account = getAccount(uuid);
        double balance = account != null ? account.getBalance() : 0.0;
        logger.fine("[DB] 获取余额 UUID=" + uuid + " Balance=" + balance);
        return balance;
    }

    public boolean setBalance(UUID uuid, double amount) {
        if (uuid == null) {
            logger.warning("[DB] setBalance: UUID 为空");
            return false;
        }
        
        if (amount < 0) {
            logger.warning("[DB] setBalance: 金额不能为负数 Amount=" + amount);
            return false;
        }
        
        double oldBalance = getBalance(uuid);
        
        Connection conn = getConnection();
        if (conn == null) {
            return false;
        }
        
        try {
            return executeWithTimeout(() -> {
                String sql = "UPDATE player_accounts SET balance = ?, updated_at = CURRENT_TIMESTAMP WHERE uuid = ?";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                    stmt.setDouble(1, amount);
                    stmt.setString(2, uuid.toString());
                    int rows = stmt.executeUpdate();
                    if (rows > 0) {
                        logTransaction(conn, null, uuid, amount, "SET", "余额设置: " + oldBalance + " -> " + amount);
                        logger.info("[DB] 设置余额成功 UUID=" + uuid + " OldBalance=" + oldBalance + " NewBalance=" + amount);
                        return true;
                    }
                    logger.warning("[DB] 设置余额失败: 账户不存在 UUID=" + uuid);
                    return false;
                }
            }, "setBalance");
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 设置余额失败 UUID=" + uuid, e);
            return false;
        } finally {
            releaseConnection(conn);
        }
    }

    public boolean addBalance(UUID uuid, double amount) {
        if (uuid == null) {
            logger.warning("[DB] addBalance: UUID 为空");
            return false;
        }
        
        if (amount <= 0) {
            logger.warning("[DB] addBalance: 金额必须为正数 Amount=" + amount);
            return false;
        }
        
        double oldBalance = getBalance(uuid);
        
        Connection conn = getConnection();
        if (conn == null) {
            return false;
        }
        
        try {
            return executeWithTimeout(() -> {
                String sql = "UPDATE player_accounts SET balance = balance + ?, updated_at = CURRENT_TIMESTAMP WHERE uuid = ?";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                    stmt.setDouble(1, amount);
                    stmt.setString(2, uuid.toString());
                    int rows = stmt.executeUpdate();
                    if (rows > 0) {
                        double newBalance = oldBalance + amount;
                        logTransaction(conn, null, uuid, amount, "ADD", "余额增加: " + oldBalance + " + " + amount + " = " + newBalance);
                        logger.info("[DB] 增加余额成功 UUID=" + uuid + " Amount=+" + amount + " NewBalance=" + newBalance);
                        return true;
                    }
                    logger.warning("[DB] 增加余额失败: 账户不存在 UUID=" + uuid);
                    return false;
                }
            }, "addBalance");
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 增加余额失败 UUID=" + uuid, e);
            return false;
        } finally {
            releaseConnection(conn);
        }
    }

    public boolean removeBalance(UUID uuid, double amount) {
        if (uuid == null) {
            logger.warning("[DB] removeBalance: UUID 为空");
            return false;
        }
        
        if (amount <= 0) {
            logger.warning("[DB] removeBalance: 金额必须为正数 Amount=" + amount);
            return false;
        }
        
        double oldBalance = getBalance(uuid);
        
        Connection conn = getConnection();
        if (conn == null) {
            return false;
        }
        
        try {
            return executeWithTimeout(() -> {
                String sql = "UPDATE player_accounts SET balance = balance - ?, updated_at = CURRENT_TIMESTAMP WHERE uuid = ? AND balance >= ?";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                    stmt.setDouble(1, amount);
                    stmt.setString(2, uuid.toString());
                    stmt.setDouble(3, amount);
                    int rows = stmt.executeUpdate();
                    if (rows > 0) {
                        double newBalance = oldBalance - amount;
                        logTransaction(conn, uuid, null, amount, "REMOVE", "余额扣除: " + oldBalance + " - " + amount + " = " + newBalance);
                        logger.info("[DB] 扣除余额成功 UUID=" + uuid + " Amount=-" + amount + " NewBalance=" + newBalance);
                        return true;
                    }
                    logger.warning("[DB] 扣除余额失败: 余额不足或账户不存在 UUID=" + uuid + " Required=" + amount + " Available=" + oldBalance);
                    return false;
                }
            }, "removeBalance");
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 扣除余额失败 UUID=" + uuid, e);
            return false;
        } finally {
            releaseConnection(conn);
        }
    }

    public boolean transfer(UUID from, UUID to, double amount) {
        if (from == null || to == null) {
            logger.warning("[DB] transfer: UUID 为空 From=" + from + " To=" + to);
            return false;
        }
        
        if (from.equals(to)) {
            logger.warning("[DB] transfer: 不能转账给自己 UUID=" + from);
            return false;
        }
        
        if (amount <= 0) {
            logger.warning("[DB] transfer: 金额必须为正数 Amount=" + amount);
            return false;
        }
        
        Connection conn = getConnection();
        if (conn == null) {
            logger.severe("[DB] transfer: 无法获取数据库连接");
            return false;
        }
        
        try {
            return executeWithTimeout(() -> {
                double fromBalance = getBalanceInternal(conn, from);
                double toBalance = getBalanceInternal(conn, to);
                
                logger.info("[DB] 开始转账: From=" + from + "(" + fromBalance + ") To=" + to + "(" + toBalance + ") Amount=" + amount);
                
                conn.setAutoCommit(false);
                
                try {
                    String deductSql = "UPDATE player_accounts SET balance = balance - ?, updated_at = CURRENT_TIMESTAMP WHERE uuid = ? AND balance >= ?";
                    try (PreparedStatement stmt = conn.prepareStatement(deductSql)) {
                        stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                        stmt.setDouble(1, amount);
                        stmt.setString(2, from.toString());
                        stmt.setDouble(3, amount);
                        if (stmt.executeUpdate() == 0) {
                            conn.rollback();
                            logger.warning("[DB] 转账失败: 发送方余额不足 From=" + from + " Required=" + amount + " Available=" + fromBalance);
                            return false;
                        }
                    }
                    
                    String addSql = "UPDATE player_accounts SET balance = balance + ?, updated_at = CURRENT_TIMESTAMP WHERE uuid = ?";
                    try (PreparedStatement stmt = conn.prepareStatement(addSql)) {
                        stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                        stmt.setDouble(1, amount);
                        stmt.setString(2, to.toString());
                        if (stmt.executeUpdate() == 0) {
                            conn.rollback();
                            logger.warning("[DB] 转账失败: 接收方账户不存在 To=" + to);
                            return false;
                        }
                    }
                    
                    conn.commit();
                    logTransaction(conn, from, to, amount, "TRANSFER", "转账: " + from + " -> " + to + " 金额: " + amount);
                    logger.info("[DB] 转账成功: From=" + from + " To=" + to + " Amount=" + amount);
                    return true;
                } catch (SQLException e) {
                    try {
                        conn.rollback();
                        logger.warning("[DB] 转账事务已回滚");
                    } catch (SQLException ex) {
                        logger.log(Level.SEVERE, "[DB] 回滚事务失败", ex);
                    }
                    throw e;
                }
            }, "transfer");
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 转账失败", e);
            return false;
        } finally {
            releaseConnection(conn);
        }
    }
    
    private double getBalanceInternal(Connection conn, UUID uuid) {
        String sql = "SELECT balance FROM player_accounts WHERE uuid = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            stmt.setString(1, uuid.toString());
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getDouble("balance");
            }
        } catch (SQLException e) {
            logger.log(Level.WARNING, "[DB] 获取余额失败 UUID=" + uuid, e);
        }
        return 0.0;
    }
    
    private void logTransaction(Connection conn, UUID from, UUID to, double amount, String type, String description) {
        String sql = "INSERT INTO transaction_logs (from_uuid, to_uuid, amount, type, description) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            stmt.setString(1, from != null ? from.toString() : null);
            stmt.setString(2, to != null ? to.toString() : null);
            stmt.setDouble(3, amount);
            stmt.setString(4, type);
            stmt.setString(5, description);
            stmt.executeUpdate();
        } catch (SQLException e) {
            logger.log(Level.WARNING, "[DB] 记录交易日志失败", e);
        }
    }

    public void updatePlayerName(UUID uuid, String newName) {
        if (uuid == null || newName == null || newName.isEmpty()) {
            logger.warning("[DB] updatePlayerName: 参数无效 UUID=" + uuid + " Name=" + newName);
            return;
        }
        
        Connection conn = getConnection();
        if (conn == null) {
            return;
        }
        
        try {
            executeWithTimeout(() -> {
                String sql = "UPDATE player_accounts SET player_name = ?, updated_at = CURRENT_TIMESTAMP WHERE uuid = ?";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                    stmt.setString(1, newName);
                    stmt.setString(2, uuid.toString());
                    int rows = stmt.executeUpdate();
                    if (rows > 0) {
                        logger.info("[DB] 更新玩家名称成功 UUID=" + uuid + " NewName=" + newName);
                    }
                    return null;
                }
            }, "updatePlayerName");
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 更新玩家名称失败 UUID=" + uuid, e);
        } finally {
            releaseConnection(conn);
        }
    }

    private void logTransaction(UUID from, UUID to, double amount, String type, String description) {
        Connection conn = getConnection();
        if (conn == null) {
            return;
        }
        
        try {
            executeWithTimeout(() -> {
                String sql = "INSERT INTO transaction_logs (from_uuid, to_uuid, amount, type, description) VALUES (?, ?, ?, ?, ?)";
                try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                    stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                    stmt.setString(1, from != null ? from.toString() : null);
                    stmt.setString(2, to != null ? to.toString() : null);
                    stmt.setDouble(3, amount);
                    stmt.setString(4, type);
                    stmt.setString(5, description);
                    stmt.executeUpdate();
                    logger.fine("[DB] 交易日志记录成功: Type=" + type + " Amount=" + amount);
                    return null;
                }
            }, "logTransaction");
        } catch (SQLException e) {
            logger.log(Level.WARNING, "[DB] 记录交易日志失败", e);
        } finally {
            releaseConnection(conn);
        }
    }

    public int getTransactionCount() {
        Connection conn = getConnection();
        if (conn == null) {
            return 0;
        }
        
        try {
            return executeWithTimeout(() -> {
                String sql = "SELECT COUNT(*) FROM transaction_logs";
                try (PreparedStatement stmt = conn.prepareStatement(sql);
                     ResultSet rs = stmt.executeQuery()) {
                    stmt.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
                    if (rs.next()) {
                        return rs.getInt(1);
                    }
                    return 0;
                }
            }, "getTransactionCount");
        } catch (SQLException e) {
            logger.log(Level.WARNING, "[DB] 获取交易记录数量失败", e);
            return 0;
        } finally {
            releaseConnection(conn);
        }
    }
    
    public int getPoolSize() {
        return connectionPool.size();
    }
    
    public int getActiveConnections() {
        return activeConnections.get();
    }
    
    private static class PooledConnection {
        private final Connection connection;
        private final long createdAt;
        
        public PooledConnection(Connection connection) {
            this.connection = connection;
            this.createdAt = System.currentTimeMillis();
        }
        
        public Connection getConnection() {
            return connection;
        }
        
        public boolean isClosed() throws SQLException {
            return connection == null || connection.isClosed();
        }
        
        public void close() throws SQLException {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        }
    }
}

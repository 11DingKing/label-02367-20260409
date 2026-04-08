package com.money.data;

import com.money.Money;

import java.io.File;
import java.sql.*;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 数据库管理器
 * 使用 SQLite 进行数据持久化
 * 线程安全实现：使用 ReentrantLock 保护数据库连接
 */
public class DatabaseManager {

    private final Money plugin;
    private final Logger logger;
    private Connection connection;
    private final String databasePath;
    
    // 使用 ReentrantLock 保护数据库连接，确保线程安全
    private final ReentrantLock connectionLock = new ReentrantLock();

    public DatabaseManager(Money plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.databasePath = plugin.getDataFolder().getAbsolutePath() + File.separator + "money.db";
    }

    /**
     * 测试用构造函数
     */
    public DatabaseManager(String dbPath, Logger logger) {
        this.plugin = null;
        this.logger = logger;
        this.databasePath = dbPath;
    }

    /**
     * 初始化数据库
     */
    public boolean initialize() {
        logger.info("[DB] 开始初始化数据库...");
        try {
            // 确保数据文件夹存在
            if (plugin != null && !plugin.getDataFolder().exists()) {
                boolean created = plugin.getDataFolder().mkdirs();
                logger.info("[DB] 创建数据目录: " + (created ? "成功" : "已存在"));
            }

            // 建立连接
            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath);
            logger.info("[DB] SQLite 连接建立成功");
            
            // 创建表
            createTables();
            
            logger.info("[DB] 数据库初始化完成: " + databasePath);
            return true;
        } catch (ClassNotFoundException e) {
            logger.log(Level.SEVERE, "[DB] SQLite JDBC 驱动未找到", e);
            return false;
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 数据库初始化失败", e);
            return false;
        }
    }

    /**
     * 创建数据表
     */
    private void createTables() throws SQLException {
        logger.info("[DB] 创建数据表...");
        
        String createAccountTable = """
            CREATE TABLE IF NOT EXISTS player_accounts (
                uuid VARCHAR(36) PRIMARY KEY,
                player_name VARCHAR(16) NOT NULL,
                balance DOUBLE DEFAULT 0.0,
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            )
            """;

        String createTransactionTable = """
            CREATE TABLE IF NOT EXISTS transaction_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                from_uuid VARCHAR(36),
                to_uuid VARCHAR(36),
                amount DOUBLE NOT NULL,
                type VARCHAR(20) NOT NULL,
                description VARCHAR(255),
                created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
            )
            """;

        // 创建索引以提高查询性能
        String createNameIndex = """
            CREATE INDEX IF NOT EXISTS idx_player_name ON player_accounts(player_name)
            """;

        String createTransactionIndex = """
            CREATE INDEX IF NOT EXISTS idx_transaction_time ON transaction_logs(created_at)
            """;

        try (Statement stmt = connection.createStatement()) {
            stmt.execute(createAccountTable);
            logger.info("[DB] player_accounts 表创建/验证完成");
            
            stmt.execute(createTransactionTable);
            logger.info("[DB] transaction_logs 表创建/验证完成");
            
            stmt.execute(createNameIndex);
            stmt.execute(createTransactionIndex);
            logger.info("[DB] 索引创建/验证完成");
        }
    }

    /**
     * 获取数据库连接（线程安全）
     */
    public Connection getConnection() {
        connectionLock.lock();
        try {
            if (connection == null || connection.isClosed()) {
                logger.info("[DB] 重新建立数据库连接...");
                connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath);
            }
            return connection;
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 获取数据库连接失败", e);
            return null;
        } finally {
            connectionLock.unlock();
        }
    }

    /**
     * 关闭数据库连接
     */
    public void close() {
        connectionLock.lock();
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
                logger.info("[DB] 数据库连接已关闭");
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 关闭数据库连接失败", e);
        } finally {
            connectionLock.unlock();
        }
    }

    /**
     * 检查玩家账户是否存在
     */
    public boolean accountExists(UUID uuid) {
        if (uuid == null) {
            logger.warning("[DB] accountExists: UUID 为空");
            return false;
        }
        
        String sql = "SELECT 1 FROM player_accounts WHERE uuid = ?";
        try (PreparedStatement stmt = getConnection().prepareStatement(sql)) {
            stmt.setString(1, uuid.toString());
            ResultSet rs = stmt.executeQuery();
            boolean exists = rs.next();
            logger.fine("[DB] 检查账户存在 UUID=" + uuid + " 结果=" + exists);
            return exists;
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 检查账户存在失败 UUID=" + uuid, e);
            return false;
        }
    }

    /**
     * 通过玩家名检查账户是否存在
     */
    public boolean accountExistsByName(String playerName) {
        if (playerName == null || playerName.isEmpty()) {
            logger.warning("[DB] accountExistsByName: 玩家名为空");
            return false;
        }
        
        String sql = "SELECT 1 FROM player_accounts WHERE player_name = ?";
        try (PreparedStatement stmt = getConnection().prepareStatement(sql)) {
            stmt.setString(1, playerName);
            ResultSet rs = stmt.executeQuery();
            boolean exists = rs.next();
            logger.fine("[DB] 检查账户存在 Name=" + playerName + " 结果=" + exists);
            return exists;
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 检查账户存在失败 Name=" + playerName, e);
            return false;
        }
    }

    /**
     * 创建玩家账户
     */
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
        
        String sql = "INSERT INTO player_accounts (uuid, player_name, balance) VALUES (?, ?, ?)";
        try (PreparedStatement stmt = getConnection().prepareStatement(sql)) {
            stmt.setString(1, uuid.toString());
            stmt.setString(2, playerName);
            stmt.setDouble(3, startingBalance);
            stmt.executeUpdate();
            
            logTransaction(null, uuid, startingBalance, "CREATE", "账户创建，初始余额: " + startingBalance);
            logger.info("[DB] 玩家账户创建成功: " + playerName);
            return true;
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 创建账户失败 Name=" + playerName, e);
            return false;
        }
    }

    /**
     * 获取玩家账户
     */
    public PlayerAccount getAccount(UUID uuid) {
        if (uuid == null) {
            logger.warning("[DB] getAccount: UUID 为空");
            return null;
        }
        
        String sql = "SELECT * FROM player_accounts WHERE uuid = ?";
        try (PreparedStatement stmt = getConnection().prepareStatement(sql)) {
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
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 获取账户失败 UUID=" + uuid, e);
        }
        return null;
    }

    /**
     * 通过玩家名获取账户
     */
    public PlayerAccount getAccountByName(String playerName) {
        if (playerName == null || playerName.isEmpty()) {
            logger.warning("[DB] getAccountByName: 玩家名为空");
            return null;
        }
        
        String sql = "SELECT * FROM player_accounts WHERE player_name = ?";
        try (PreparedStatement stmt = getConnection().prepareStatement(sql)) {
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
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 获取账户失败 Name=" + playerName, e);
        }
        return null;
    }

    /**
     * 获取玩家余额
     */
    public double getBalance(UUID uuid) {
        PlayerAccount account = getAccount(uuid);
        double balance = account != null ? account.getBalance() : 0.0;
        logger.fine("[DB] 获取余额 UUID=" + uuid + " Balance=" + balance);
        return balance;
    }

    /**
     * 设置玩家余额
     */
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
        
        String sql = "UPDATE player_accounts SET balance = ?, updated_at = CURRENT_TIMESTAMP WHERE uuid = ?";
        try (PreparedStatement stmt = getConnection().prepareStatement(sql)) {
            stmt.setDouble(1, amount);
            stmt.setString(2, uuid.toString());
            int rows = stmt.executeUpdate();
            if (rows > 0) {
                logTransaction(null, uuid, amount, "SET", "余额设置: " + oldBalance + " -> " + amount);
                logger.info("[DB] 设置余额成功 UUID=" + uuid + " OldBalance=" + oldBalance + " NewBalance=" + amount);
                return true;
            }
            logger.warning("[DB] 设置余额失败: 账户不存在 UUID=" + uuid);
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 设置余额失败 UUID=" + uuid, e);
        }
        return false;
    }

    /**
     * 增加玩家余额
     */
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
        
        String sql = "UPDATE player_accounts SET balance = balance + ?, updated_at = CURRENT_TIMESTAMP WHERE uuid = ?";
        try (PreparedStatement stmt = getConnection().prepareStatement(sql)) {
            stmt.setDouble(1, amount);
            stmt.setString(2, uuid.toString());
            int rows = stmt.executeUpdate();
            if (rows > 0) {
                double newBalance = oldBalance + amount;
                logTransaction(null, uuid, amount, "ADD", "余额增加: " + oldBalance + " + " + amount + " = " + newBalance);
                logger.info("[DB] 增加余额成功 UUID=" + uuid + " Amount=+" + amount + " NewBalance=" + newBalance);
                return true;
            }
            logger.warning("[DB] 增加余额失败: 账户不存在 UUID=" + uuid);
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 增加余额失败 UUID=" + uuid, e);
        }
        return false;
    }

    /**
     * 扣除玩家余额
     */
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
        
        String sql = "UPDATE player_accounts SET balance = balance - ?, updated_at = CURRENT_TIMESTAMP WHERE uuid = ? AND balance >= ?";
        try (PreparedStatement stmt = getConnection().prepareStatement(sql)) {
            stmt.setDouble(1, amount);
            stmt.setString(2, uuid.toString());
            stmt.setDouble(3, amount);
            int rows = stmt.executeUpdate();
            if (rows > 0) {
                double newBalance = oldBalance - amount;
                logTransaction(uuid, null, amount, "REMOVE", "余额扣除: " + oldBalance + " - " + amount + " = " + newBalance);
                logger.info("[DB] 扣除余额成功 UUID=" + uuid + " Amount=-" + amount + " NewBalance=" + newBalance);
                return true;
            }
            logger.warning("[DB] 扣除余额失败: 余额不足或账户不存在 UUID=" + uuid + " Required=" + amount + " Available=" + oldBalance);
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 扣除余额失败 UUID=" + uuid, e);
        }
        return false;
    }

    /**
     * 转账（线程安全，使用事务）
     */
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
        
        connectionLock.lock();
        try {
            Connection conn = getConnectionInternal();
            if (conn == null) {
                logger.severe("[DB] transfer: 无法获取数据库连接");
                return false;
            }
            
            double fromBalance = getBalanceInternal(conn, from);
            double toBalance = getBalanceInternal(conn, to);
            
            logger.info("[DB] 开始转账: From=" + from + "(" + fromBalance + ") To=" + to + "(" + toBalance + ") Amount=" + amount);
            
            conn.setAutoCommit(false);
            
            // 扣除发送方余额
            String deductSql = "UPDATE player_accounts SET balance = balance - ?, updated_at = CURRENT_TIMESTAMP WHERE uuid = ? AND balance >= ?";
            try (PreparedStatement stmt = conn.prepareStatement(deductSql)) {
                stmt.setDouble(1, amount);
                stmt.setString(2, from.toString());
                stmt.setDouble(3, amount);
                if (stmt.executeUpdate() == 0) {
                    conn.rollback();
                    logger.warning("[DB] 转账失败: 发送方余额不足 From=" + from + " Required=" + amount + " Available=" + fromBalance);
                    return false;
                }
            }
            
            // 增加接收方余额
            String addSql = "UPDATE player_accounts SET balance = balance + ?, updated_at = CURRENT_TIMESTAMP WHERE uuid = ?";
            try (PreparedStatement stmt = conn.prepareStatement(addSql)) {
                stmt.setDouble(1, amount);
                stmt.setString(2, to.toString());
                if (stmt.executeUpdate() == 0) {
                    conn.rollback();
                    logger.warning("[DB] 转账失败: 接收方账户不存在 To=" + to);
                    return false;
                }
            }
            
            conn.commit();
            logTransactionInternal(conn, from, to, amount, "TRANSFER", "转账: " + from + " -> " + to + " 金额: " + amount);
            logger.info("[DB] 转账成功: From=" + from + " To=" + to + " Amount=" + amount);
            return true;
        } catch (SQLException e) {
            try {
                if (connection != null) {
                    connection.rollback();
                }
                logger.warning("[DB] 转账事务已回滚");
            } catch (SQLException ex) {
                logger.log(Level.SEVERE, "[DB] 回滚事务失败", ex);
            }
            logger.log(Level.SEVERE, "[DB] 转账失败", e);
            return false;
        } finally {
            try {
                if (connection != null) {
                    connection.setAutoCommit(true);
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "[DB] 恢复自动提交失败", e);
            }
            connectionLock.unlock();
        }
    }
    
    /**
     * 内部方法：获取连接（不加锁，供已持有锁的方法调用）
     */
    private Connection getConnectionInternal() throws SQLException {
        if (connection == null || connection.isClosed()) {
            connection = DriverManager.getConnection("jdbc:sqlite:" + databasePath);
        }
        return connection;
    }
    
    /**
     * 内部方法：获取余额（不加锁）
     */
    private double getBalanceInternal(Connection conn, UUID uuid) {
        String sql = "SELECT balance FROM player_accounts WHERE uuid = ?";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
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
    
    /**
     * 内部方法：记录交易日志（不加锁）
     */
    private void logTransactionInternal(Connection conn, UUID from, UUID to, double amount, String type, String description) {
        String sql = "INSERT INTO transaction_logs (from_uuid, to_uuid, amount, type, description) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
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

    /**
     * 更新玩家名称
     */
    public void updatePlayerName(UUID uuid, String newName) {
        if (uuid == null || newName == null || newName.isEmpty()) {
            logger.warning("[DB] updatePlayerName: 参数无效 UUID=" + uuid + " Name=" + newName);
            return;
        }
        
        String sql = "UPDATE player_accounts SET player_name = ?, updated_at = CURRENT_TIMESTAMP WHERE uuid = ?";
        try (PreparedStatement stmt = getConnection().prepareStatement(sql)) {
            stmt.setString(1, newName);
            stmt.setString(2, uuid.toString());
            int rows = stmt.executeUpdate();
            if (rows > 0) {
                logger.info("[DB] 更新玩家名称成功 UUID=" + uuid + " NewName=" + newName);
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "[DB] 更新玩家名称失败 UUID=" + uuid, e);
        }
    }

    /**
     * 记录交易日志
     */
    private void logTransaction(UUID from, UUID to, double amount, String type, String description) {
        String sql = "INSERT INTO transaction_logs (from_uuid, to_uuid, amount, type, description) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement stmt = getConnection().prepareStatement(sql)) {
            stmt.setString(1, from != null ? from.toString() : null);
            stmt.setString(2, to != null ? to.toString() : null);
            stmt.setDouble(3, amount);
            stmt.setString(4, type);
            stmt.setString(5, description);
            stmt.executeUpdate();
            logger.fine("[DB] 交易日志记录成功: Type=" + type + " Amount=" + amount);
        } catch (SQLException e) {
            logger.log(Level.WARNING, "[DB] 记录交易日志失败", e);
        }
    }

    /**
     * 获取交易记录数量（用于测试）
     */
    public int getTransactionCount() {
        String sql = "SELECT COUNT(*) FROM transaction_logs";
        try (PreparedStatement stmt = getConnection().prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            logger.log(Level.WARNING, "[DB] 获取交易记录数量失败", e);
        }
        return 0;
    }
}

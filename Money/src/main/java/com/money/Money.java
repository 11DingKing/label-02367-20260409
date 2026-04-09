package com.money;

import com.money.api.MoneyAPI;
import com.money.api.MoneyAPIProvider;
import com.money.command.MoneyCommand;
import com.money.command.MoneyTabCompleter;
import com.money.config.ConfigManager;
import com.money.data.DatabaseManager;
import com.money.listener.PlayerListener;
import com.money.manager.EconomyManager;
import com.money.manager.RequestManager;
import com.money.vault.VaultHook;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

/**
 * Money Plugin 主类
 * Minecraft Paper 1.21.4 货币系统插件
 * 
 * 注意: Minecraft Java 版最新稳定版为 1.21.4
 * 1.21.10 是基岩版 (Bedrock Edition) 的版本号格式
 * 本插件适用于 Java 版 Paper 服务器 1.21.x
 */
public class Money extends JavaPlugin implements PluginInterface {

    private static Money instance;
    private ConfigManager configManager;
    private DatabaseManager databaseManager;
    private EconomyManager economyManager;
    private RequestManager requestManager;
    private MoneyAPI api;
    private VaultHook vaultHook;

    @Override
    public void onEnable() {
        instance = this;
        
        getLogger().info("========================================");
        getLogger().info("  Money Plugin - 货币系统插件");
        getLogger().info("  适用于 Minecraft Java 版 1.21.x");
        getLogger().info("========================================");
        
        // 初始化配置管理器
        this.configManager = new ConfigManager(this);
        getLogger().info("[Init] 配置文件加载完成");
        
        // 初始化数据库
        this.databaseManager = new DatabaseManager(this);
        if (!databaseManager.initialize()) {
            getLogger().severe("[Init] 数据库初始化失败, 插件将被禁用");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getLogger().info("[Init] 数据库初始化完成");
        
        // 初始化经济管理器
        this.economyManager = new EconomyManager(this, databaseManager);
        getLogger().info("[Init] 经济管理器初始化完成");
        
        // 初始化请求管理器
        this.requestManager = new RequestManager(this);
        getLogger().info("[Init] 请求管理器初始化完成");
        
        // 初始化API
        this.api = new MoneyAPIProvider(economyManager);
        getLogger().info("[Init] MoneyAPI 初始化完成");
        
        // 注册命令
        registerCommands();
        
        // 注册事件监听器
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);
        getLogger().info("[Init] 事件监听器注册完成");
        
        // 集成 Vault (如果已安装)
        this.vaultHook = new VaultHook(this);
        vaultHook.hook();
        
        getLogger().info("========================================");
        getLogger().info("  Money 插件已启用 - 版本 " + getDescription().getVersion());
        if (vaultHook.isHooked()) {
            getLogger().info("  Vault 集成: 已启用");
        } else {
            getLogger().info("  Vault 集成: 未启用 (Vault 未安装)");
        }
        getLogger().info("========================================");
    }

    @Override
    public void onDisable() {
        // 注销 Vault 服务
        if (vaultHook != null) {
            vaultHook.unhook();
        }
        
        // 关闭请求管理器
        if (requestManager != null) {
            requestManager.shutdown();
        }
        
        // 关闭数据库连接
        if (databaseManager != null) {
            databaseManager.close();
        }
        
        getLogger().info("Money 插件已禁用");
        instance = null;
    }

    /**
     * 注册命令
     */
    private void registerCommands() {
        PluginCommand moneyCommand = getCommand("money");
        if (moneyCommand != null) {
            MoneyCommand commandExecutor = new MoneyCommand(this);
            moneyCommand.setExecutor(commandExecutor);
            moneyCommand.setTabCompleter(new MoneyTabCompleter());
            getLogger().info("[Init] 命令注册完成");
        } else {
            getLogger().log(Level.SEVERE, "[Init] 无法注册 money 命令");
        }
    }

    /**
     * 获取插件实例
     */
    public static Money getInstance() {
        return instance;
    }

    /**
     * 获取配置管理器
     */
    public ConfigManager getConfigManager() {
        return configManager;
    }

    /**
     * 获取数据库管理器
     */
    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    /**
     * 获取经济管理器
     */
    public EconomyManager getEconomyManager() {
        return economyManager;
    }

    /**
     * 获取请求管理器
     */
    public RequestManager getRequestManager() {
        return requestManager;
    }

    /**
     * 获取API实例
     */
    public MoneyAPI getAPI() {
        return api;
    }

    /**
     * 检查 Vault 是否已集成
     */
    public boolean isVaultHooked() {
        return vaultHook != null && vaultHook.isHooked();
    }
}

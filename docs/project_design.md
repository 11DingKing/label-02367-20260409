# Money Plugin - 项目设计文档

## 版本兼容性

- **目标平台**: Minecraft Java 版 Paper 服务器
- **支持版本**: 1.21.x (当前最新 1.21.4)
- **API 版本**: Paper API 1.21

> 注意: Minecraft 1.21.10 是基岩版版本号格式, Java 版使用 1.21.x 格式

## 1. 系统架构

```mermaid
flowchart TD
    subgraph Minecraft Server
        A[Paper Server 1.21.10] --> B[Money Plugin]
        B --> C[Command Handler]
        B --> D[Economy API]
        B --> E[Data Manager]
        
        C --> C1[PlayerCommands]
        C --> C2[OPCommands]
        
        D --> D1[MoneyAPI Interface]
        D --> D2[MoneyAPIImpl]
        
        E --> E1[SQLite Database]
        E --> E2[PlayerAccount Entity]
        
        F[Other Plugins] --> D1
    end
    
    subgraph Request System
        G[Request Manager] --> G1[Pending Requests Map]
        G --> G2[Request Timeout Handler]
    end
    
    C1 --> G
```

## 2. 数据模型

```mermaid
erDiagram
    PLAYER_ACCOUNT {
        string uuid PK "玩家UUID"
        string player_name "玩家名称"
        double balance "余额"
        timestamp created_at "创建时间"
        timestamp updated_at "更新时间"
    }
    
    TRANSACTION_LOG {
        int id PK "交易ID"
        string from_uuid "发起方UUID"
        string to_uuid "接收方UUID"
        double amount "金额"
        string type "交易类型"
        timestamp created_at "交易时间"
    }
    
    PLAYER_ACCOUNT ||--o{ TRANSACTION_LOG : "发起"
    PLAYER_ACCOUNT ||--o{ TRANSACTION_LOG : "接收"
```

## 3. 命令清单

### 玩家命令
| 命令 | 权限 | 描述 |
|------|------|------|
| `/money` | `money.balance` | 查看自己余额 |
| `/money give <玩家> <金额>` | `money.give` | 支付给某玩家 |
| `/money request <玩家> <金额>` | `money.request` | 向某玩家索取金额 |
| `/money accept` | `money.request` | 接受索取请求 |
| `/money refuse` | `money.request` | 拒绝索取请求 |

### OP命令
| 命令 | 权限 | 描述 |
|------|------|------|
| `/money opgive <玩家> <金额>` | `money.admin` | 给予玩家金额 |
| `/money opset <玩家> <金额>` | `money.admin` | 设置玩家金额 |
| `/money opremove <玩家> <金额>` | `money.admin` | 扣除玩家金额 |
| `/money opreset <玩家>` | `money.admin` | 重置玩家金额 |

## 4. API 接口设计

### 4.1 原生 MoneyAPI

```java
public interface MoneyAPI {
    // 获取余额
    double getBalance(UUID playerUUID);
    double getBalance(String playerName);
    
    // 设置余额
    boolean setBalance(UUID playerUUID, double amount);
    
    // 增加余额
    boolean addBalance(UUID playerUUID, double amount);
    
    // 扣除余额
    boolean removeBalance(UUID playerUUID, double amount);
    
    // 检查余额是否足够
    boolean hasEnough(UUID playerUUID, double amount);
    
    // 转账
    boolean transfer(UUID from, UUID to, double amount);
    
    // 获取API实例
    static MoneyAPI getInstance();
}
```

### 4.2 Vault Economy 接口

Money 插件实现了完整的 Vault Economy 接口, 支持:
- `getBalance()` / `has()` - 余额查询
- `depositPlayer()` - 存款
- `withdrawPlayer()` - 取款
- `createPlayerAccount()` - 创建账户
- `hasAccount()` - 检查账户

这使得 Money 插件可以与所有支持 Vault 的插件兼容, 包括:
- 商店插件 (EssentialsX, ShopGUI+, ChestShop)
- 领地插件 (GriefPrevention, Residence)
- 任务插件 (Quests, BetonQuest)
- 其他经济相关插件
```

## 5. 配置文件结构

```yaml
# config.yml
database:
  type: sqlite  # sqlite / mysql
  
economy:
  starting-balance: 0.0  # 新玩家初始金额
  currency-name: "金币"   # 货币名称
  currency-symbol: "💰"  # 货币符号
  
request:
  timeout: 60  # 索取请求超时时间(秒)
  
messages:
  prefix: "&6[Money] &r"
  balance: "&a你的余额: &e{amount} {currency}"
  give-success: "&a成功支付 &e{amount} {currency} &a给 &b{player}"
  give-received: "&a你收到了来自 &b{player} &a的 &e{amount} {currency}"
  request-sent: "&a已向 &b{player} &a发送索取 &e{amount} {currency} &a的请求"
  request-received: "&b{player} &a向你索取 &e{amount} {currency}&a，输入 /money accept 接受或 /money refuse 拒绝"
  request-accepted: "&a你接受了 &b{player} &a的索取请求"
  request-refused: "&c你拒绝了 &b{player} &a的索取请求"
  no-pending-request: "&c你没有待处理的索取请求"
  insufficient-balance: "&c余额不足"
  player-not-found: "&c找不到该玩家"
  invalid-amount: "&c无效的金额"
```

## 6. 项目结构

```
Money/
├── pom.xml
├── src/
│   └── main/
│       ├── java/
│       │   └── com/
│       │       └── money/
│       │           ├── Money.java                 # 主类
│       │           ├── api/
│       │           │   ├── MoneyAPI.java          # API接口
│       │           │   └── MoneyAPIProvider.java  # API提供者
│       │           ├── command/
│       │           │   ├── MoneyCommand.java      # 命令处理器
│       │           │   └── MoneyTabCompleter.java # Tab补全
│       │           ├── config/
│       │           │   └── ConfigManager.java     # 配置管理
│       │           ├── data/
│       │           │   ├── DatabaseManager.java   # 数据库管理
│       │           │   └── PlayerAccount.java     # 玩家账户实体
│       │           ├── listener/
│       │           │   └── PlayerListener.java    # 玩家事件监听
│       │           ├── manager/
│       │           │   ├── EconomyManager.java    # 经济管理
│       │           │   └── RequestManager.java    # 索取请求管理
│       │           ├── util/
│       │           │   └── MessageUtil.java       # 消息工具
│       │           └── vault/
│       │               ├── VaultHook.java         # Vault集成钩子
│       │               └── VaultEconomyProvider.java # Vault经济实现
│       └── resources/
│           ├── plugin.yml
│           └── config.yml
├── Dockerfile
└── README.md
```

# Money Plugin

Minecraft Paper 服务器货币系统插件

## How to Run

```bash
cd label-02367
docker-compose up --build -d
```

## Services

| 服务 | 端口 | 描述 |
|------|------|------|
| Minecraft Server | 25565 | Paper 1.21.4 服务器 (Java 21) |

## 测试账号

- 服务器地址: `localhost:25565`
- 服务器模式: 离线模式 (可使用任意用户名)
- Minecraft 版本: 1.21.x
- 新玩家初始金币: 100

## 题目内容

创建一个适用于 Minecraft Paper 服务器的货币系统:

**玩家命令:**
- `/money` - 查看余额
- `/money give [玩家] [金额]` - 支付给某玩家
- `/money request [玩家] [金额]` - 向某玩家索取金额
- `/money accept` - 接受索取
- `/money refuse` - 拒绝索取

**OP 命令:**
- `/money opgive [玩家] [金额]` - 给予玩家金额
- `/money opset [玩家] [金额]` - 设置玩家金额
- `/money opremove [玩家] [金额]` - 扣除玩家金额
- `/money opreset [玩家]` - 重置玩家金额

**API 接口:** 提供 MoneyAPI 和 Vault Economy 接口供其他插件调用

---

# 质检测试方案

## 环境要求

- Docker Desktop 已安装并运行
- 端口 25565 未被占用
- 终端/命令行工具

## 启动与停止

```bash
# 启动（首次构建约 3-5 分钟）
docker-compose up --build -d

# 查看日志，看到 "Done (xx.xxxs)!" 表示启动成功，Ctrl+C 退出
docker-compose logs -f minecraft

# 停止
docker-compose down

# 停止并清除所有数据（重新测试时用）
docker-compose down -v
```

## 方案一：Docker 控制台测试（无需客户端）

服务器已内置 RCON（远程控制台），可以直接从宿主机发送命令。

容器内自带 `rcon.py` 脚本，用法：

```bash
# 检查插件是否加载
docker exec money-minecraft-server python3 /minecraft/rcon.py "plugins"

# 查看帮助
docker exec money-minecraft-server python3 /minecraft/rcon.py "money help"

# 查看在线玩家
docker exec money-minecraft-server python3 /minecraft/rcon.py "list"
```

也可以用 `docker attach` 进入服务器控制台直接输入命令：

```bash
docker attach money-minecraft-server
```

> 进入后直接输入命令即可（不需要加 `/`）。退出控制台按 `Ctrl+P` 然后 `Ctrl+Q`（不要按 `Ctrl+C`，会关闭服务器）。

**注意：** OP 管理命令（如 `money opgive`）和玩家命令（如 `money give`）需要目标玩家曾经登录过服务器（登录时自动创建账户）。纯控制台测试可验证插件加载和命令注册，完整功能测试请使用方案二或方案三。

## 方案二：自动化 Bot 测试（推荐，纯 Docker 全覆盖）

使用内置的 mineflayer 测试 bot，自动模拟两个玩家登录并执行所有测试用例，无需安装 Minecraft 客户端。

```bash
# 一键启动服务器 + 运行全部测试
docker-compose --profile test up --build
```

测试 bot 会等待服务器健康检查通过后自动执行，覆盖以下场景：

- 插件加载检查
- 查看余额（新玩家初始 100 金币）
- OP 命令：opgive / opset / opremove / opreset
- 双人转账：give
- 双人索取 + 接受：request + accept
- 双人索取 + 拒绝：request + refuse
- 异常输入：不存在的玩家、负数金额、余额不足、无待处理请求

测试完成后会输出结果汇总，全部通过显示 `🎉 全部测试通过!`。

如果只想单独跑测试（服务器已在运行）：

```bash
docker-compose --profile test run --rm test-bot
```

## 方案三：Minecraft 客户端测试（手动完整验证）

这是最完整的测试方式，能覆盖所有功能。

### 连接服务器

1. 打开 Minecraft Java 版 1.21.x 客户端
2. 多人游戏 → 添加服务器 → 地址: `localhost:25565`
3. 服务器为离线模式，使用任意用户名进入（如 `Tester1`）

### 获取 OP 权限

在另一个终端窗口执行：

```bash
docker exec -i money-minecraft-server rcon-cli op Tester1
```

如果 rcon-cli 不可用，用 attach 方式：

```bash
docker attach money-minecraft-server
# 输入：op Tester1
# 按 Ctrl+P Ctrl+Q 退出
```

### 单人测试用例

在游戏聊天框中依次输入：

| # | 命令 | 预期结果 |
|---|------|----------|
| 1 | `/money` | 显示余额 100 金币 |
| 2 | `/money help` | 显示命令帮助列表 |
| 3 | `/money opgive @p 500` | 提示成功，余额变为 600 |
| 4 | `/money` | 确认余额 600 |
| 5 | `/money opset @p 1000` | 提示成功，余额变为 1000 |
| 6 | `/money opremove @p 200` | 提示成功，余额变为 800 |
| 7 | `/money opreset @p` | 余额重置为初始值 100 |

### 双人测试用例（需要两个客户端）

用两个不同用户名分别连接服务器（如 `PlayerA` 和 `PlayerB`），两人都给 OP 权限。

| # | 操作者 | 命令 | 预期结果 |
|---|--------|------|----------|
| 1 | A | `/money give PlayerB 50` | A 余额 -50，B 余额 +50 |
| 2 | A | `/money` | 确认 A 余额减少 |
| 3 | B | `/money` | 确认 B 余额增加 |
| 4 | A | `/money request PlayerB 30` | B 收到索取请求提示 |
| 5 | B | `/money accept` | B 余额 -30，A 余额 +30 |
| 6 | A | `/money request PlayerB 20` | B 再次收到索取请求 |
| 7 | B | `/money refuse` | 请求被拒绝，双方余额不变 |

### 异常测试用例

| # | 命令 | 预期结果 |
|---|------|----------|
| 1 | `/money give NotExistPlayer 100` | 提示玩家不存在或不在线 |
| 2 | `/money give PlayerB -100` | 提示金额无效 |
| 3 | `/money give PlayerB 99999` | 提示余额不足 |
| 4 | `/money give @p 100` | 提示不能给自己转账 |
| 5 | `/money accept` | 提示没有待处理的请求 |
| 6 | `/money refuse` | 提示没有待处理的请求 |

### 数据持久化测试

1. 用 `/money opset @p 999` 设置一个特殊余额
2. 执行 `docker-compose restart minecraft` 重启服务器
3. 重新连接后执行 `/money`，确认余额仍为 999

## 测试结果检查清单

| 功能 | 通过 |
|------|------|
| 服务器正常启动，日志显示 "Done" | ☐ |
| 插件加载成功，`plugins` 显示 Money | ☐ |
| `/money` 查看余额正常 | ☐ |
| `/money help` 显示帮助信息 | ☐ |
| `/money opgive` 给予金币正常 | ☐ |
| `/money opset` 设置余额正常 | ☐ |
| `/money opremove` 扣除金币正常 | ☐ |
| `/money opreset` 重置余额正常 | ☐ |
| `/money give` 玩家间转账正常 | ☐ |
| `/money request` + `accept` 索取并接受正常 | ☐ |
| `/money request` + `refuse` 索取并拒绝正常 | ☐ |
| 异常输入有合理错误提示 | ☐ |
| 中文消息无乱码 | ☐ |
| 重启后数据持久化 | ☐ |

---

## 技术特性

| 特性 | 说明 |
|------|------|
| Java 版本 | Java 21 (Minecraft 1.21+ 标准环境) |
| 数据库 | SQLite 持久化存储 |
| 异步处理 | 所有数据库操作异步执行，不阻塞主线程 |
| 线程安全 | 数据库连接使用 ReentrantLock 保护，防止并发问题 |
| 原子性操作 | 索取请求处理采用先移除后转账策略，防止双重支付 |
| 事务支持 | 转账操作使用数据库事务，确保数据一致性 |
| 配置化 | 所有消息可在 config.yml 中自定义 |
| 多重请求 | 支持每玩家同时收到多个索取请求 (max-pending 配置) |
| Vault 支持 | 兼容商店、领地等主流插件 |
| API 接口 | 提供 MoneyAPI 供其他插件调用 |

---

## 常见问题

**Q: Docker 构建失败?**
```bash
# 清理缓存重新构建
docker-compose build --no-cache
docker-compose up -d
```

**Q: 服务器启动失败?**
```bash
# 检查端口占用
lsof -i :25565
# 查看详细日志
docker-compose logs minecraft
```

**Q: 如何查看实时日志?**
```bash
docker-compose logs -f minecraft
```

**Q: 如何重启服务器?**
```bash
docker-compose restart minecraft
```

**Q: 数据存储在哪里?**
- 插件数据: 容器内 `/minecraft/plugins/Money/`
- 数据库文件: `money.db` (SQLite)

---

## 版本兼容性

- 目标平台: Minecraft **Java 版** Paper 服务器
- 支持版本: 1.21.x (当前 1.21.4)
- 运行环境: Java 21
- 注: 1.21.10 为基岩版版本号格式，本插件仅适用于 Java 版

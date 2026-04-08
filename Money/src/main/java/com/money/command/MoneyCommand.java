package com.money.command;

import com.money.Money;
import com.money.config.ConfigManager;
import com.money.manager.EconomyManager;
import com.money.manager.RequestManager;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitScheduler;

import java.util.UUID;

/**
 * Money 命令处理器
 * 所有数据库操作均在异步线程执行，避免阻塞主线程
 */
public class MoneyCommand implements CommandExecutor {

    private final Money plugin;
    private final ConfigManager configManager;
    private final EconomyManager economyManager;
    private final RequestManager requestManager;
    private final BukkitScheduler scheduler;

    public MoneyCommand(Money plugin) {
        this.plugin = plugin;
        this.configManager = plugin.getConfigManager();
        this.economyManager = plugin.getEconomyManager();
        this.requestManager = plugin.getRequestManager();
        this.scheduler = Bukkit.getScheduler();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            return handleBalance(sender);
        }

        String subCommand = args[0].toLowerCase();

        return switch (subCommand) {
            case "give" -> handleGive(sender, args);
            case "request" -> handleRequest(sender, args);
            case "accept" -> handleAccept(sender);
            case "refuse" -> handleRefuse(sender);
            case "opgive" -> handleOpGive(sender, args);
            case "opset" -> handleOpSet(sender, args);
            case "opremove" -> handleOpRemove(sender, args);
            case "opreset" -> handleOpReset(sender, args);
            case "help" -> handleHelp(sender);
            default -> handleHelp(sender);
        };
    }

    /**
     * 查看余额 - 异步执行
     */
    private boolean handleBalance(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(configManager.getPrefixedMessage("player-only"));
            return true;
        }

        if (!player.hasPermission("money.balance")) {
            player.sendMessage(configManager.getPrefixedMessage("no-permission"));
            return true;
        }

        // 异步查询余额
        scheduler.runTaskAsynchronously(plugin, () -> {
            double balance = economyManager.getBalance(player.getUniqueId());
            
            // 回到主线程发送消息
            scheduler.runTask(plugin, () -> {
                String message = configManager.formatMessage("balance",
                    "amount", economyManager.formatBalance(balance),
                    "currency", economyManager.getCurrencyName()
                );
                player.sendMessage(message);
            });
        });
        
        return true;
    }

    /**
     * 支付给其他玩家 - 异步执行
     */
    private boolean handleGive(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(configManager.getPrefixedMessage("player-only"));
            return true;
        }

        if (!player.hasPermission("money.give")) {
            player.sendMessage(configManager.getPrefixedMessage("no-permission"));
            return true;
        }

        if (args.length < 3) {
            player.sendMessage(configManager.getPrefixedMessage("usage-give"));
            return true;
        }

        String targetName = args[1];
        double amount;

        try {
            amount = Double.parseDouble(args[2]);
            if (amount <= 0) {
                player.sendMessage(configManager.getPrefixedMessage("invalid-amount"));
                return true;
            }
        } catch (NumberFormatException e) {
            player.sendMessage(configManager.getPrefixedMessage("invalid-amount"));
            return true;
        }

        // 检查目标玩家 (主线程)
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            player.sendMessage(configManager.getPrefixedMessage("player-offline"));
            return true;
        }

        if (target.equals(player)) {
            player.sendMessage(configManager.getPrefixedMessage("cannot-self"));
            return true;
        }

        final double finalAmount = amount;
        final UUID playerUUID = player.getUniqueId();
        final UUID targetUUID = target.getUniqueId();
        final String playerName = player.getName();
        final String finalTargetName = target.getName();

        // 异步执行转账
        scheduler.runTaskAsynchronously(plugin, () -> {
            // 检查余额
            if (!economyManager.hasEnough(playerUUID, finalAmount)) {
                scheduler.runTask(plugin, () -> 
                    player.sendMessage(configManager.getPrefixedMessage("insufficient-balance")));
                return;
            }

            // 执行转账
            boolean success = economyManager.transfer(playerUUID, targetUUID, finalAmount);
            
            // 回到主线程发送消息
            scheduler.runTask(plugin, () -> {
                if (success) {
                    String senderMessage = configManager.formatMessage("give-success",
                        "amount", economyManager.formatBalance(finalAmount),
                        "currency", economyManager.getCurrencyName(),
                        "player", finalTargetName
                    );
                    player.sendMessage(senderMessage);

                    Player onlineTarget = Bukkit.getPlayer(targetUUID);
                    if (onlineTarget != null) {
                        String receiverMessage = configManager.formatMessage("give-received",
                            "amount", economyManager.formatBalance(finalAmount),
                            "currency", economyManager.getCurrencyName(),
                            "player", playerName
                        );
                        onlineTarget.sendMessage(receiverMessage);
                    }
                } else {
                    player.sendMessage(configManager.getPrefixedMessage("give-failed"));
                }
            });
        });

        return true;
    }

    /**
     * 向其他玩家索取金额
     */
    private boolean handleRequest(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(configManager.getPrefixedMessage("player-only"));
            return true;
        }

        if (!player.hasPermission("money.request")) {
            player.sendMessage(configManager.getPrefixedMessage("no-permission"));
            return true;
        }

        if (args.length < 3) {
            player.sendMessage(configManager.getPrefixedMessage("usage-request"));
            return true;
        }

        String targetName = args[1];
        double amount;

        try {
            amount = Double.parseDouble(args[2]);
            if (amount <= 0) {
                player.sendMessage(configManager.getPrefixedMessage("invalid-amount"));
                return true;
            }
        } catch (NumberFormatException e) {
            player.sendMessage(configManager.getPrefixedMessage("invalid-amount"));
            return true;
        }

        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            player.sendMessage(configManager.getPrefixedMessage("player-offline"));
            return true;
        }

        if (target.equals(player)) {
            player.sendMessage(configManager.getPrefixedMessage("cannot-self"));
            return true;
        }

        // 创建请求 (内存操作，无需异步)
        if (requestManager.createRequest(player, target, amount)) {
            String senderMessage = configManager.formatMessage("request-sent",
                "player", target.getName(),
                "amount", economyManager.formatBalance(amount),
                "currency", economyManager.getCurrencyName()
            );
            player.sendMessage(senderMessage);

            String targetMessage = configManager.formatMessage("request-received",
                "player", player.getName(),
                "amount", economyManager.formatBalance(amount),
                "currency", economyManager.getCurrencyName()
            );
            target.sendMessage(targetMessage);
        } else {
            player.sendMessage(configManager.getPrefixedMessage("request-pending"));
        }

        return true;
    }

    /**
     * 接受索取请求 - 异步执行
     * 使用 RequestManager 封装的业务方法，确保原子性操作
     */
    private boolean handleAccept(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(configManager.getPrefixedMessage("player-only"));
            return true;
        }

        if (!player.hasPermission("money.request")) {
            player.sendMessage(configManager.getPrefixedMessage("no-permission"));
            return true;
        }

        // 委托给 RequestManager 处理，内部会原子性地移除请求并执行转账
        // RequestManager.acceptRequestAsync 会先移除请求再异步执行转账，防止双重支付
        requestManager.acceptRequestAsync(player, scheduler, plugin);
        
        return true;
    }

    /**
     * 拒绝索取请求
     * 使用 RequestManager 封装的业务方法
     */
    private boolean handleRefuse(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(configManager.getPrefixedMessage("player-only"));
            return true;
        }

        if (!player.hasPermission("money.request")) {
            player.sendMessage(configManager.getPrefixedMessage("no-permission"));
            return true;
        }

        // 委托给 RequestManager 处理
        if (!requestManager.refuseRequest(player)) {
            player.sendMessage(configManager.getPrefixedMessage("no-pending-request"));
        }

        return true;
    }

    /**
     * OP给予金额 - 异步执行
     */
    private boolean handleOpGive(CommandSender sender, String[] args) {
        if (!sender.hasPermission("money.admin")) {
            sender.sendMessage(configManager.getPrefixedMessage("no-permission"));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(configManager.getPrefixedMessage("usage-opgive"));
            return true;
        }

        String targetName = args[1];
        double amount;

        try {
            amount = Double.parseDouble(args[2]);
            if (amount <= 0) {
                sender.sendMessage(configManager.getPrefixedMessage("invalid-amount"));
                return true;
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(configManager.getPrefixedMessage("invalid-amount"));
            return true;
        }

        final double finalAmount = amount;
        final String finalTargetName = targetName;

        // 异步执行
        scheduler.runTaskAsynchronously(plugin, () -> {
            UUID targetUUID = economyManager.getUUIDByName(finalTargetName);
            if (targetUUID == null) {
                scheduler.runTask(plugin, () -> 
                    sender.sendMessage(configManager.getPrefixedMessage("player-not-found")));
                return;
            }

            boolean success = economyManager.addBalance(targetUUID, finalAmount);
            
            scheduler.runTask(plugin, () -> {
                if (success) {
                    String message = configManager.formatMessage("op-give-success",
                        "player", finalTargetName,
                        "amount", economyManager.formatBalance(finalAmount),
                        "currency", economyManager.getCurrencyName()
                    );
                    sender.sendMessage(message);
                } else {
                    sender.sendMessage(configManager.getPrefixedMessage("op-failed"));
                }
            });
        });

        return true;
    }

    /**
     * OP设置金额 - 异步执行
     */
    private boolean handleOpSet(CommandSender sender, String[] args) {
        if (!sender.hasPermission("money.admin")) {
            sender.sendMessage(configManager.getPrefixedMessage("no-permission"));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(configManager.getPrefixedMessage("usage-opset"));
            return true;
        }

        String targetName = args[1];
        double amount;

        try {
            amount = Double.parseDouble(args[2]);
            if (amount < 0) {
                sender.sendMessage(configManager.getPrefixedMessage("invalid-amount"));
                return true;
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(configManager.getPrefixedMessage("invalid-amount"));
            return true;
        }

        final double finalAmount = amount;
        final String finalTargetName = targetName;

        // 异步执行
        scheduler.runTaskAsynchronously(plugin, () -> {
            UUID targetUUID = economyManager.getUUIDByName(finalTargetName);
            if (targetUUID == null) {
                scheduler.runTask(plugin, () -> 
                    sender.sendMessage(configManager.getPrefixedMessage("player-not-found")));
                return;
            }

            boolean success = economyManager.setBalance(targetUUID, finalAmount);
            
            scheduler.runTask(plugin, () -> {
                if (success) {
                    String message = configManager.formatMessage("op-set-success",
                        "player", finalTargetName,
                        "amount", economyManager.formatBalance(finalAmount),
                        "currency", economyManager.getCurrencyName()
                    );
                    sender.sendMessage(message);
                } else {
                    sender.sendMessage(configManager.getPrefixedMessage("op-failed"));
                }
            });
        });

        return true;
    }

    /**
     * OP扣除金额 - 异步执行
     */
    private boolean handleOpRemove(CommandSender sender, String[] args) {
        if (!sender.hasPermission("money.admin")) {
            sender.sendMessage(configManager.getPrefixedMessage("no-permission"));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(configManager.getPrefixedMessage("usage-opremove"));
            return true;
        }

        String targetName = args[1];
        double amount;

        try {
            amount = Double.parseDouble(args[2]);
            if (amount <= 0) {
                sender.sendMessage(configManager.getPrefixedMessage("invalid-amount"));
                return true;
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(configManager.getPrefixedMessage("invalid-amount"));
            return true;
        }

        final double finalAmount = amount;
        final String finalTargetName = targetName;

        // 异步执行
        scheduler.runTaskAsynchronously(plugin, () -> {
            UUID targetUUID = economyManager.getUUIDByName(finalTargetName);
            if (targetUUID == null) {
                scheduler.runTask(plugin, () -> 
                    sender.sendMessage(configManager.getPrefixedMessage("player-not-found")));
                return;
            }

            boolean success = economyManager.removeBalance(targetUUID, finalAmount);
            
            scheduler.runTask(plugin, () -> {
                if (success) {
                    String message = configManager.formatMessage("op-remove-success",
                        "player", finalTargetName,
                        "amount", economyManager.formatBalance(finalAmount),
                        "currency", economyManager.getCurrencyName()
                    );
                    sender.sendMessage(message);
                } else {
                    sender.sendMessage(configManager.getPrefixedMessage("insufficient-balance"));
                }
            });
        });

        return true;
    }

    /**
     * OP重置金额 - 异步执行
     */
    private boolean handleOpReset(CommandSender sender, String[] args) {
        if (!sender.hasPermission("money.admin")) {
            sender.sendMessage(configManager.getPrefixedMessage("no-permission"));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(configManager.getPrefixedMessage("usage-opreset"));
            return true;
        }

        String targetName = args[1];
        final String finalTargetName = targetName;

        // 异步执行
        scheduler.runTaskAsynchronously(plugin, () -> {
            UUID targetUUID = economyManager.getUUIDByName(finalTargetName);
            if (targetUUID == null) {
                scheduler.runTask(plugin, () -> 
                    sender.sendMessage(configManager.getPrefixedMessage("player-not-found")));
                return;
            }

            double startingBalance = configManager.getStartingBalance();
            boolean success = economyManager.setBalance(targetUUID, startingBalance);
            
            scheduler.runTask(plugin, () -> {
                if (success) {
                    String message = configManager.formatMessage("op-reset-success",
                        "player", finalTargetName
                    );
                    sender.sendMessage(message);
                } else {
                    sender.sendMessage(configManager.getPrefixedMessage("op-failed"));
                }
            });
        });

        return true;
    }

    /**
     * 显示帮助信息
     */
    private boolean handleHelp(CommandSender sender) {
        sender.sendMessage(configManager.getMessage("help-header"));
        sender.sendMessage(configManager.getMessage("help-balance"));
        sender.sendMessage(configManager.getMessage("help-give"));
        sender.sendMessage(configManager.getMessage("help-request"));
        sender.sendMessage(configManager.getMessage("help-accept"));
        sender.sendMessage(configManager.getMessage("help-refuse"));

        if (sender.hasPermission("money.admin")) {
            sender.sendMessage(configManager.getMessage("help-admin-header"));
            sender.sendMessage(configManager.getMessage("help-opgive"));
            sender.sendMessage(configManager.getMessage("help-opset"));
            sender.sendMessage(configManager.getMessage("help-opremove"));
            sender.sendMessage(configManager.getMessage("help-opreset"));
        }

        return true;
    }
}

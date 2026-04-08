package com.money.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Money 命令 Tab 补全器
 */
public class MoneyTabCompleter implements TabCompleter {

    private static final List<String> PLAYER_COMMANDS = Arrays.asList(
        "give", "request", "accept", "refuse", "help"
    );

    private static final List<String> ADMIN_COMMANDS = Arrays.asList(
        "opgive", "opset", "opremove", "opreset"
    );

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();

        if (args.length == 1) {
            // 第一个参数：子命令
            String input = args[0].toLowerCase();
            
            // 添加玩家命令
            completions.addAll(PLAYER_COMMANDS.stream()
                .filter(cmd -> cmd.startsWith(input))
                .collect(Collectors.toList()));
            
            // 如果有管理员权限，添加管理员命令
            if (sender.hasPermission("money.admin")) {
                completions.addAll(ADMIN_COMMANDS.stream()
                    .filter(cmd -> cmd.startsWith(input))
                    .collect(Collectors.toList()));
            }
        } else if (args.length == 2) {
            // 第二个参数：玩家名
            String subCommand = args[0].toLowerCase();
            String input = args[1].toLowerCase();
            
            if (isPlayerTargetCommand(subCommand)) {
                completions.addAll(getOnlinePlayerNames(input, sender));
            }
        } else if (args.length == 3) {
            // 第三个参数：金额
            String subCommand = args[0].toLowerCase();
            
            if (isAmountCommand(subCommand)) {
                completions.addAll(Arrays.asList("10", "50", "100", "500", "1000"));
            }
        }

        return completions;
    }

    /**
     * 检查是否是需要玩家目标的命令
     */
    private boolean isPlayerTargetCommand(String subCommand) {
        return Arrays.asList("give", "request", "opgive", "opset", "opremove", "opreset")
            .contains(subCommand);
    }

    /**
     * 检查是否是需要金额的命令
     */
    private boolean isAmountCommand(String subCommand) {
        return Arrays.asList("give", "request", "opgive", "opset", "opremove")
            .contains(subCommand);
    }

    /**
     * 获取在线玩家名称列表
     */
    private List<String> getOnlinePlayerNames(String input, CommandSender sender) {
        return Bukkit.getOnlinePlayers().stream()
            .filter(player -> !player.equals(sender))
            .map(Player::getName)
            .filter(name -> name.toLowerCase().startsWith(input))
            .collect(Collectors.toList());
    }
}

package com.money.api;

import com.money.manager.EconomyManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.util.UUID;

/**
 * MoneyAPI 实现类
 */
public class MoneyAPIProvider implements MoneyAPI {

    private final EconomyManager economyManager;

    public MoneyAPIProvider(EconomyManager economyManager) {
        this.economyManager = economyManager;
    }

    @Override
    public double getBalance(UUID playerUUID) {
        return economyManager.getBalance(playerUUID);
    }

    @Override
    public double getBalance(String playerName) {
        return economyManager.getBalance(playerName);
    }

    @Override
    public double getBalance(OfflinePlayer player) {
        return getBalance(player.getUniqueId());
    }

    @Override
    public boolean setBalance(UUID playerUUID, double amount) {
        return economyManager.setBalance(playerUUID, amount);
    }

    @Override
    public boolean setBalance(String playerName, double amount) {
        return economyManager.setBalance(playerName, amount);
    }

    @Override
    public boolean addBalance(UUID playerUUID, double amount) {
        return economyManager.addBalance(playerUUID, amount);
    }

    @Override
    public boolean addBalance(String playerName, double amount) {
        return economyManager.addBalance(playerName, amount);
    }

    @Override
    public boolean removeBalance(UUID playerUUID, double amount) {
        return economyManager.removeBalance(playerUUID, amount);
    }

    @Override
    public boolean removeBalance(String playerName, double amount) {
        return economyManager.removeBalance(playerName, amount);
    }

    @Override
    public boolean hasEnough(UUID playerUUID, double amount) {
        return economyManager.hasEnough(playerUUID, amount);
    }

    @Override
    public boolean hasEnough(String playerName, double amount) {
        return economyManager.hasEnough(playerName, amount);
    }

    @Override
    public boolean transfer(UUID from, UUID to, double amount) {
        return economyManager.transfer(from, to, amount);
    }

    @Override
    public boolean transfer(String fromName, String toName, double amount) {
        OfflinePlayer from = Bukkit.getOfflinePlayer(fromName);
        OfflinePlayer to = Bukkit.getOfflinePlayer(toName);
        return transfer(from.getUniqueId(), to.getUniqueId(), amount);
    }

    @Override
    public boolean hasAccount(UUID playerUUID) {
        return economyManager.hasAccount(playerUUID);
    }

    @Override
    public boolean hasAccount(String playerName) {
        return economyManager.hasAccount(playerName);
    }

    @Override
    public boolean createAccount(UUID playerUUID, String playerName) {
        return economyManager.createAccount(playerUUID, playerName);
    }

    @Override
    public String getCurrencyName() {
        return economyManager.getCurrencyName();
    }

    @Override
    public String getCurrencySymbol() {
        return economyManager.getCurrencySymbol();
    }

    @Override
    public String formatBalance(double amount) {
        return economyManager.formatBalance(amount);
    }
}

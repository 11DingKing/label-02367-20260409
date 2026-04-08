package com.money.data;

import java.sql.Timestamp;
import java.util.UUID;

/**
 * 玩家账户实体类
 */
public class PlayerAccount {

    private UUID uuid;
    private String playerName;
    private double balance;
    private Timestamp createdAt;
    private Timestamp updatedAt;

    public PlayerAccount() {
    }

    public PlayerAccount(UUID uuid, String playerName, double balance) {
        this.uuid = uuid;
        this.playerName = playerName;
        this.balance = balance;
        this.createdAt = new Timestamp(System.currentTimeMillis());
        this.updatedAt = new Timestamp(System.currentTimeMillis());
    }

    public UUID getUuid() {
        return uuid;
    }

    public void setUuid(UUID uuid) {
        this.uuid = uuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    public double getBalance() {
        return balance;
    }

    public void setBalance(double balance) {
        this.balance = balance;
        this.updatedAt = new Timestamp(System.currentTimeMillis());
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Timestamp updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public String toString() {
        return "PlayerAccount{" +
                "uuid=" + uuid +
                ", playerName='" + playerName + '\'' +
                ", balance=" + balance +
                ", createdAt=" + createdAt +
                ", updatedAt=" + updatedAt +
                '}';
    }
}

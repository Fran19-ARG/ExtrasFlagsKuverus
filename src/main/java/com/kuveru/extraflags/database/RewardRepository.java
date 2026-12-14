package com.kuveru.extraflags.database;

import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;
import java.io.*;
import java.sql.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class RewardRepository {
    public record Reward(long id, UUID winner, UUID loser, ItemStack item) {}
    private final DatabaseManager database;
    public RewardRepository(DatabaseManager database) { this.database = database; }

    public void add(UUID winner, UUID loser, ItemStack item) throws SQLException, IOException {
        byte[] data = serialize(item);
        try (PreparedStatement ps = database.connection().prepareStatement(
                "INSERT INTO rewards(winner,loser,item,created_at) VALUES(?,?,?,?)")) {
            ps.setString(1, winner.toString());
            ps.setString(2, loser.toString());
            ps.setBytes(3, data);
            ps.setLong(4, System.currentTimeMillis());
            ps.executeUpdate();
        }
    }

    public List<Reward> pending(UUID winner) throws SQLException, IOException {
        List<Reward> result = new ArrayList<>();
        try (PreparedStatement ps = database.connection().prepareStatement(
                "SELECT id,winner,loser,item FROM rewards WHERE winner=? AND status='PENDING' ORDER BY id")) {
            ps.setString(1, winner.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(new Reward(rs.getLong(1),
                    UUID.fromString(rs.getString(2)), UUID.fromString(rs.getString(3)),
                    deserialize(rs.getBytes(4))));
            }
        }
        return result;
    }

    public void markClaimed(long id) throws SQLException {
        try (PreparedStatement ps = database.connection().prepareStatement(
                "UPDATE rewards SET status='CLAIMED' WHERE id=? AND status='PENDING'")) {
            ps.setLong(1, id); ps.executeUpdate();
        }
    }

    public int count(UUID winner) throws SQLException {
        try (PreparedStatement ps = database.connection().prepareStatement(
                "SELECT COUNT(*) FROM rewards WHERE winner=? AND status='PENDING'")) {
            ps.setString(1, winner.toString());
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : 0; }
        }
    }

    private byte[] serialize(ItemStack item) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (BukkitObjectOutputStream out = new BukkitObjectOutputStream(new GZIPOutputStream(bytes))) {
            out.writeObject(item);
        }
        return bytes.toByteArray();
    }

    private ItemStack deserialize(byte[] data) throws IOException {
        try (BukkitObjectInputStream in = new BukkitObjectInputStream(
                new GZIPInputStream(new ByteArrayInputStream(data)))) {
            try { return (ItemStack) in.readObject(); }
            catch (ClassNotFoundException ex) { throw new IOException(ex); }
        }
    }
}

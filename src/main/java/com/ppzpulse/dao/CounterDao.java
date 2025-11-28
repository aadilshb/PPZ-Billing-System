package com.ppzpulse.dao;

import com.ppzpulse.db.Database;
import java.sql.*;

public class CounterDao {

    public int incrementAndGet(Connection c, String key) throws SQLException {
        try (PreparedStatement up = c.prepareStatement("UPDATE counters SET last_value = last_value + 1 WHERE key=?")) {
            up.setString(1, key);
            if (up.executeUpdate() == 0) {
                try (PreparedStatement ins = c.prepareStatement("INSERT INTO counters(key,last_value) VALUES(?,1)")) {
                    ins.setString(1, key);
                    ins.executeUpdate();
                }
            }
        }
        try (PreparedStatement q = c.prepareStatement("SELECT last_value FROM counters WHERE key=?")) {
            q.setString(1, key);
            try (ResultSet rs = q.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** Reset a counter to zero (create row if missing). */
    public void reset(Connection c, String key) throws SQLException {
        try (PreparedStatement up = c.prepareStatement("UPDATE counters SET last_value = 0 WHERE key=?")) {
            up.setString(1, key);
            if (up.executeUpdate() == 0) {
                try (PreparedStatement ins = c.prepareStatement("INSERT INTO counters(key,last_value) VALUES(?,0)")) {
                    ins.setString(1, key);
                    ins.executeUpdate();
                }
            }
        }
    }
}
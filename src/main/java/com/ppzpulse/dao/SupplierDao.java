package com.ppzpulse.dao;

import com.ppzpulse.db.Database;
import com.ppzpulse.model.Supplier;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class SupplierDao {

    public List<Supplier> findAll() {
        String sql = "SELECT id,name,gstin,phone,address,state_code,is_active FROM suppliers ORDER BY name";
        List<Supplier> list = new ArrayList<>();
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Load suppliers failed", e);
        }
        return list;
    }

    public Supplier insert(Supplier s) {
        String sql = """
            INSERT INTO suppliers(name,gstin,phone,address,state_code,is_active,created_at)
            VALUES(?,?,?,?,?,1,datetime('now'))
            """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, s);
            ps.setString(5, s.getStateCode());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) s.setId(keys.getInt(1));
            }
            return s;
        } catch (SQLException e) {
            throw new RuntimeException("Insert supplier failed", e);
        }
    }

    public void update(Supplier s) {
        String sql = """
            UPDATE suppliers SET name=?, gstin=?, phone=?, address=?, state_code=?, is_active=?
            WHERE id=?
            """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, s);
            ps.setString(5, s.getStateCode());
            ps.setInt(6, s.isActive() ? 1 : 0);
            ps.setInt(7, s.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Update supplier failed", e);
        }
    }

    public void delete(int id) {
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM suppliers WHERE id=?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Delete supplier failed", e);
        }
    }

    private void bind(PreparedStatement ps, Supplier s) throws SQLException {
        ps.setString(1, s.getName());
        ps.setString(2, s.getGstin());
        ps.setString(3, s.getPhone());
        ps.setString(4, s.getAddress());
    }

    private Supplier map(ResultSet rs) throws SQLException {
        Supplier s = new Supplier();
        s.setId(rs.getInt("id"));
        s.setName(rs.getString("name"));
        s.setGstin(rs.getString("gstin"));
        s.setPhone(rs.getString("phone"));
        s.setAddress(rs.getString("address"));
        s.setStateCode(rs.getString("state_code"));
        s.setActive(rs.getInt("is_active") == 1);
        return s;
    }
    
    public Supplier findById(int id) {
        String sql = "SELECT id,name,gstin,phone,address,state_code,is_active FROM suppliers WHERE id=?";
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return map(rs);
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException("Find supplier by id failed", e);
        }
        return null;
    }
}

package com.ppzpulse.dao;

import com.ppzpulse.db.Database;
import com.ppzpulse.model.Customer;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class CustomerDao {

    public List<Customer> findAll() {
        String sql = "SELECT id,name,gstin,phone,address,state_code,is_active FROM customers ORDER BY name";
        List<Customer> out = new ArrayList<>();
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) out.add(map(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Load customers failed", e);
        }
        return out;
    }

    public List<Customer> searchByName(String q) {
        String sql = "SELECT id,name,gstin,phone,address,state_code,is_active FROM customers WHERE name LIKE ? ORDER BY name";
        List<Customer> out = new ArrayList<>();
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, "%" + q + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(map(rs));
            }
        } catch (SQLException e) {
            throw new RuntimeException("Search customers failed", e);
        }
        return out;
    }

    public Customer insert(Customer x) {
        String sql = """
            INSERT INTO customers(name,gstin,phone,address,state_code,is_active,created_at)
            VALUES(?,?,?,?,?,1,datetime('now'))
            """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, x);
            ps.setString(5, x.getStateCode());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) x.setId(keys.getInt(1));
            }
            return x;
        } catch (SQLException e) {
            throw new RuntimeException("Insert customer failed", e);
        }
    }

    public void update(Customer x) {
        String sql = "UPDATE customers SET name=?, gstin=?, phone=?, address=?, state_code=?, is_active=? WHERE id=?";
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, x);
            ps.setString(5, x.getStateCode());
            ps.setInt(6, x.isActive() ? 1 : 0);
            ps.setInt(7, x.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Update customer failed", e);
        }
    }

    public void delete(int id) {
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM customers WHERE id=?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Delete customer failed", e);
        }
    }

    private void bind(PreparedStatement ps, Customer x) throws SQLException {
        ps.setString(1, x.getName());
        ps.setString(2, x.getGstin());
        ps.setString(3, x.getPhone());
        ps.setString(4, x.getAddress());
    }

    private Customer map(ResultSet rs) throws SQLException {
        Customer c = new Customer();
        c.setId(rs.getInt("id"));
        c.setName(rs.getString("name"));
        c.setGstin(rs.getString("gstin"));
        c.setPhone(rs.getString("phone"));
        c.setAddress(rs.getString("address"));
        c.setStateCode(rs.getString("state_code"));
        c.setActive(rs.getInt("is_active") == 1);
        return c;
    }
}

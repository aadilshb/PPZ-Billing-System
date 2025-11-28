package com.ppzpulse.dao;

import com.ppzpulse.db.Database;
import com.ppzpulse.model.Product;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class ProductDao {

    public List<Product> findAll() {
        String sql = "SELECT id,name,hsn_code,unit,gst_rate,sale_price,purchase_price,stock_qty,min_stock,is_active " +
                     "FROM products ORDER BY name";
        List<Product> list = new ArrayList<>();
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Load products failed", e);
        }
        return list;
    }

    public Product insert(Product p) {
        String sql = """
            INSERT INTO products(name,hsn_code,unit,gst_rate,sale_price,purchase_price,stock_qty,min_stock,is_active,created_at,updated_at)
            VALUES(?,?,?,?,?,?,?,?,1,datetime('now'),datetime('now'))
            """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, p);
            ps.setDouble(7, p.getStockQty());
            ps.setDouble(8, p.getMinStock());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) p.setId(keys.getInt(1));
            }
            return p;
        } catch (SQLException e) {
            throw new RuntimeException("Insert product failed", e);
        }
    }

    public void update(Product p) {
        String sql = """
            UPDATE products SET name=?,hsn_code=?,unit=?,gst_rate=?,sale_price=?,purchase_price=?,
                                stock_qty=?,min_stock=?,is_active=?,updated_at=datetime('now')
            WHERE id=?
            """;
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, p.getName());
            ps.setString(2, p.getHsnCode());
            ps.setString(3, p.getUnit());
            ps.setDouble(4, p.getGstRate());
            ps.setDouble(5, p.getSalePrice());
            ps.setDouble(6, p.getPurchasePrice());
            ps.setDouble(7, p.getStockQty());
            ps.setDouble(8, p.getMinStock());
            ps.setInt(9, p.isActive() ? 1 : 0);
            ps.setInt(10, p.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Update product failed", e);
        }
    }

    public void delete(int id) {
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM products WHERE id=?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Delete product failed", e);
        }
    }

    /** Increment stock (used by purchases). */
 // NEW: same-connection version (preferred inside services)
    public void addStock(Connection c, int productId, double qty) throws SQLException {
        String sql = "UPDATE products SET stock_qty = stock_qty + ?, updated_at=datetime('now') WHERE id=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDouble(1, qty);
            ps.setInt(2, productId);
            ps.executeUpdate();
        }
    }

    public void reduceStock(Connection c, int productId, double qty) throws SQLException {
        String sql = "UPDATE products SET stock_qty = stock_qty - ?, updated_at=datetime('now') WHERE id=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDouble(1, qty);
            ps.setInt(2, productId);
            ps.executeUpdate();
        }
    }

    // Keep the old convenience methods (they just open their own connection)
    public void addStock(int productId, double qty) {
        try (Connection c = Database.getInstance().getConnection()) {
            addStock(c, productId, qty);
        } catch (SQLException e) {
            throw new RuntimeException("Add stock failed", e);
        }
    }

    public void reduceStock(int productId, double qty) {
        try (Connection c = Database.getInstance().getConnection()) {
            reduceStock(c, productId, qty);
        } catch (SQLException e) {
            throw new RuntimeException("Reduce stock failed", e);
        }
    }


    private void bind(PreparedStatement ps, Product p) throws SQLException {
        ps.setString(1, p.getName());
        ps.setString(2, p.getHsnCode());
        ps.setString(3, p.getUnit());
        ps.setDouble(4, p.getGstRate());
        ps.setDouble(5, p.getSalePrice());
        ps.setDouble(6, p.getPurchasePrice());
    }

    private Product map(ResultSet rs) throws SQLException {
        Product p = new Product();
        p.setId(rs.getInt("id"));
        p.setName(rs.getString("name"));
        p.setHsnCode(rs.getString("hsn_code"));
        p.setUnit(rs.getString("unit"));
        p.setGstRate(rs.getDouble("gst_rate"));
        p.setSalePrice(rs.getDouble("sale_price"));
        p.setPurchasePrice(rs.getDouble("purchase_price"));
        p.setStockQty(rs.getDouble("stock_qty"));
        p.setMinStock(rs.getDouble("min_stock"));
        p.setActive(rs.getInt("is_active") == 1);
        return p;
    }
    
 // Update last cost to the latest unit cost (simple)
    public void updateLastCost(Connection c, int productId, double unitCost, double qty) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE products SET purchase_price=?, updated_at=datetime('now') WHERE id=?")) {
            ps.setDouble(1, unitCost);
            ps.setInt(2, productId);
            ps.executeUpdate();
        }
    }

    // (Optional) Weighted average cost
    public void updateWeightedAvgCost(Connection c, int productId, double newQty, double newUnitCost) throws SQLException {
        // read current stock & cost
        double oldStock = 0, oldCost = 0;
        try (PreparedStatement q = c.prepareStatement("SELECT stock_qty, purchase_price FROM products WHERE id=?")) {
            q.setInt(1, productId);
            try (ResultSet rs = q.executeQuery()) {
                if (rs.next()) {
                    oldStock = rs.getDouble(1);
                    oldCost  = rs.getDouble(2);
                }
            }
        }
        double totalQty = oldStock + newQty;
        double newAvg = totalQty <= 0 ? newUnitCost
                       : ((oldStock * oldCost) + (newQty * newUnitCost)) / totalQty;
        try (PreparedStatement u = c.prepareStatement(
                "UPDATE products SET purchase_price=?, updated_at=datetime('now') WHERE id=?")) {
            u.setDouble(1, Math.round(newAvg * 100.0)/100.0);
            u.setInt(2, productId);
            u.executeUpdate();
        }
    }
    
    /** Find products where stock is below minimum threshold. */
    public List<Product> findLowStock() {
        String sql = """
            SELECT id,name,hsn_code,unit,gst_rate,sale_price,purchase_price,stock_qty,min_stock,is_active
            FROM products
            WHERE is_active=1 AND stock_qty < min_stock
            ORDER BY name
        """;
        List<Product> list = new ArrayList<>();
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(map(rs));
        } catch (SQLException e) {
            throw new RuntimeException("Load low-stock products failed", e);
        }
        return list;
    }
    
    public int countLowStock() {
        String sql = "SELECT COUNT(*) FROM products WHERE stock_qty < min_stock";
        try (Connection c = Database.getInstance().getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getInt(1);
            return 0;
        } catch (SQLException e) {
            throw new RuntimeException("Count low stock failed", e);
        }
    }



}

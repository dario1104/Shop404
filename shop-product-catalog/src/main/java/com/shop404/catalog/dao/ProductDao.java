package com.shop404.catalog.dao;

import com.shop404.catalog.model.Product;
import com.shop404.catalog.model.StockReservation;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ProductDao {
    private static final String COLUMNS = "p.id,p.name,p.description,p.extended_description,p.price,p.brand,p.image,p.category_id,c.name AS category,p.active,p.stock_quantity,p.created_at,p.updated_at";
    private static final String FROM = " FROM products p JOIN categories c ON c.id=p.category_id ";

    public List<Product> findRandomActive(String category, int limit) throws SQLException {
        String sql = "SELECT " + COLUMNS + FROM + "WHERE p.active=TRUE" + (category == null ? "" : " AND c.name=?") + " ORDER BY RAND()" + (limit > 0 ? " LIMIT ?" : "");
        List<Product> products = new ArrayList<>();
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement(sql)) {
            int parameter = 1;
            if (category != null) s.setString(parameter++, category);
            if (limit > 0) s.setInt(parameter, limit);
            try (ResultSet r = s.executeQuery()) { while (r.next()) products.add(map(r)); }
        }
        return products;
    }
    /**
     * Dettaglio pubblico: include anche i prodotti attivi con stock zero, così
     * l'XML può riportare "Esaurito". I prodotti disattivati restano invisibili.
     */
    public Optional<Product> findActiveById(long id) throws SQLException {
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement("SELECT " + COLUMNS + FROM + "WHERE p.id=? AND p.active=TRUE")) {
            s.setLong(1, id);
            try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
        }
    }
    public List<Product> findAll() throws SQLException {
        List<Product> products = new ArrayList<>();
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement("SELECT " + COLUMNS + FROM + "ORDER BY p.id DESC"); ResultSet r = s.executeQuery()) {
            while (r.next()) products.add(map(r));
        }
        return products;
    }
    public Optional<Product> findById(long id) throws SQLException {
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement("SELECT " + COLUMNS + FROM + "WHERE p.id=?")) {
            s.setLong(1, id); try (ResultSet r = s.executeQuery()) { return r.next() ? Optional.of(map(r)) : Optional.empty(); }
        }
    }
    public void insert(Product p) throws SQLException {
        try (Connection c = Database.getConnection()) {
            long categoryId = new CategoryDao().findIdByName(c, p.getCategory());
            if (categoryId == 0) throw new SQLException("Categoria inesistente");
            String sql = "INSERT INTO products(name,description,extended_description,price,brand,image,category_id,active,stock_quantity) VALUES(?,?,?,?,?,?,?,?,?)";
            try (PreparedStatement s = c.prepareStatement(sql)) { bind(s, p, categoryId); s.executeUpdate(); }
        }
    }
    public boolean update(Product p) throws SQLException {
        try (Connection c = Database.getConnection()) {
            long categoryId = new CategoryDao().findIdByName(c, p.getCategory());
            if (categoryId == 0) throw new SQLException("Categoria inesistente");
            String sql = "UPDATE products SET name=?,description=?,extended_description=?,price=?,brand=?,image=?,category_id=?,active=?,stock_quantity=? WHERE id=?";
            try (PreparedStatement s = c.prepareStatement(sql)) { bind(s, p, categoryId); s.setLong(10, p.getId()); return s.executeUpdate() == 1; }
        }
    }
    public boolean deactivate(long id) throws SQLException {
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement("UPDATE products SET active=FALSE WHERE id=? AND active=TRUE")) { s.setLong(1, id); return s.executeUpdate() == 1; }
    }
    public boolean setActive(long id, boolean active) throws SQLException {
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement("UPDATE products SET active=? WHERE id=?")) { s.setBoolean(1, active); s.setLong(2, id); return s.executeUpdate() == 1; }
    }
    public boolean reserveStock(List<StockReservation> reservations) throws SQLException {
        List<StockReservation> ordered = reservations.stream()
                .sorted(java.util.Comparator.comparingLong(StockReservation::productId)).toList();
        try (Connection c = Database.getConnection()) {
            boolean originalAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try (PreparedStatement s = c.prepareStatement(
                    "UPDATE products SET stock_quantity=stock_quantity-? WHERE id=? AND active=TRUE AND stock_quantity>=?")) {
                for (StockReservation reservation : ordered) {
                    s.setInt(1, reservation.quantity());
                    s.setLong(2, reservation.productId());
                    s.setInt(3, reservation.quantity());
                    if (s.executeUpdate() != 1) {
                        c.rollback();
                        return false;
                    }
                }
                c.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException rollbackError) { e.addSuppressed(rollbackError); }
                throw e;
            } finally {
                try { c.setAutoCommit(originalAutoCommit); } catch (SQLException resetError) { /* connessione scartata dal pool */ }
            }
        }
    }
    public boolean releaseStock(List<StockReservation> reservations) throws SQLException {
        List<StockReservation> ordered = reservations.stream()
                .sorted(java.util.Comparator.comparingLong(StockReservation::productId)).toList();
        try (Connection c = Database.getConnection()) {
            boolean originalAutoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try (PreparedStatement s = c.prepareStatement(
                    "UPDATE products SET stock_quantity=stock_quantity+? WHERE id=?")) {
                for (StockReservation reservation : ordered) {
                    s.setInt(1, reservation.quantity());
                    s.setLong(2, reservation.productId());
                    if (s.executeUpdate() != 1) {
                        c.rollback();
                        return false;
                    }
                }
                c.commit();
                return true;
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException rollbackError) { e.addSuppressed(rollbackError); }
                throw e;
            } finally {
                try { c.setAutoCommit(originalAutoCommit); } catch (SQLException resetError) { /* connessione scartata dal pool */ }
            }
        }
    }
    private static void bind(PreparedStatement s, Product p, long categoryId) throws SQLException {
        s.setString(1, p.getName()); s.setString(2, p.getDescription()); s.setString(3, p.getExtendedDescription());
        s.setBigDecimal(4, p.getPrice()); s.setString(5, p.getBrand()); s.setString(6, p.getImage());
        s.setLong(7, categoryId); s.setBoolean(8, p.isActive()); s.setInt(9, p.getStockQuantity());
    }
    private static Product map(ResultSet r) throws SQLException {
        Product p = new Product(); p.setId(r.getLong("id")); p.setName(r.getString("name"));
        p.setDescription(r.getString("description")); p.setExtendedDescription(r.getString("extended_description"));
        p.setPrice(r.getBigDecimal("price")); p.setBrand(r.getString("brand")); p.setImage(r.getString("image"));
        p.setCategoryId(r.getLong("category_id")); p.setCategory(r.getString("category")); p.setActive(r.getBoolean("active"));
        p.setStockQuantity(r.getInt("stock_quantity"));
        Timestamp created = r.getTimestamp("created_at"), updated = r.getTimestamp("updated_at");
        if (created != null) p.setCreatedAt(created.toLocalDateTime()); if (updated != null) p.setUpdatedAt(updated.toLocalDateTime());
        return p;
    }
}

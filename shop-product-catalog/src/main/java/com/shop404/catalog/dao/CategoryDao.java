package com.shop404.catalog.dao;

import com.shop404.catalog.model.Category;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class CategoryDao {
    public List<Category> findAll() throws SQLException {
        String sql = "SELECT id,name,description FROM categories ORDER BY name";
        List<Category> categories = new ArrayList<>();
        try (Connection c = Database.getConnection(); PreparedStatement s = c.prepareStatement(sql); ResultSet r = s.executeQuery()) {
            while (r.next()) categories.add(new Category(r.getLong("id"), r.getString("name"), r.getString("description")));
        }
        return categories;
    }
    public long findIdByName(Connection connection, String name) throws SQLException {
        try (PreparedStatement s = connection.prepareStatement("SELECT id FROM categories WHERE name=?")) {
            s.setString(1, name);
            try (ResultSet r = s.executeQuery()) { return r.next() ? r.getLong(1) : 0; }
        }
    }
}

package com.shop404.catalog.controller;

import com.shop404.catalog.dao.Database;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/** Endpoint diagnostico minimale per verificare datasource e schema in esecuzione. */
@WebServlet("/health/db")
public class DatabaseHealthServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT DATABASE() AS database_name, COUNT(*) AS product_count FROM products");
             ResultSet result = statement.executeQuery()) {
            result.next();
            response.setStatus(HttpServletResponse.SC_OK);
            response.getWriter().printf(
                    "{\"status\":\"UP\",\"database\":\"%s\",\"products\":%d}%n",
                    result.getString("database_name"), result.getLong("product_count"));
        } catch (Exception exception) {
            getServletContext().log("Catalog database health check failed", exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.getWriter().write("{\"status\":\"DOWN\",\"database\":\"shop404_product_catalog\"}\n");
        }
    }
}

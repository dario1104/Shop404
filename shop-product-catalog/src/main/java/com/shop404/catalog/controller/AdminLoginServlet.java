package com.shop404.catalog.controller;

import com.shop404.catalog.filter.AdminAuthFilter;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

@WebServlet("/admin/login")
public class AdminLoginServlet extends HttpServlet {
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (AdminAuthFilter.isAuthenticated(request)) { response.sendRedirect(request.getContextPath() + "/admin/products"); return; }
        request.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(request, response);
    }
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String username = request.getParameter("username"), password = request.getParameter("password");
        if (username != null && password != null && constantTimeEquals(username, lookup("java:comp/env/adminUsername"))
                && constantTimeEquals(password, lookup("java:comp/env/adminPassword"))) {
            AdminAuthFilter.invalidateSession(request);
            request.getSession(true).setAttribute("loggedIn", true);
            response.sendRedirect(request.getContextPath() + "/admin/products");
        } else {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            request.setAttribute("error", "Credenziali non valide"); doGet(request, response);
        }
    }
    private static String lookup(String name) {
        try {
            Object value = new InitialContext().lookup(name);
            if (value == null || value.toString().isBlank() || value.toString().startsWith("INSERIRE_LOCALE"))
                throw new IllegalStateException("Configurazione amministratore mancante: " + name);
            return value.toString();
        } catch (NamingException e) { throw new IllegalStateException("Configurazione JNDI non disponibile: " + name, e); }
    }

    private static boolean constantTimeEquals(String left, String right) {
        return MessageDigest.isEqual(left.getBytes(StandardCharsets.UTF_8), right.getBytes(StandardCharsets.UTF_8));
    }
}

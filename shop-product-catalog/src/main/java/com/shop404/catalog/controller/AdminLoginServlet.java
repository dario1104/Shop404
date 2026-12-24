package com.shop404.catalog.controller;

import com.shop404.catalog.config.AppConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

@WebServlet("/admin/login")
public class AdminLoginServlet extends HttpServlet {
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (isAuthenticated(request)) { response.sendRedirect(request.getContextPath() + "/admin/products"); return; }
        request.getRequestDispatcher("/WEB-INF/views/login.jsp").forward(request, response);
    }
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String username = request.getParameter("username"), password = request.getParameter("password");
        if (username != null && password != null && constantTimeEquals(username, AppConfig.getAdminUsername())
                && constantTimeEquals(password, AppConfig.getAdminPassword())) {
            HttpSession old = request.getSession(false); if (old != null) old.invalidate();
            request.getSession(true).setAttribute("loggedIn", true);
            response.sendRedirect(request.getContextPath() + "/admin/products");
        } else {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            request.setAttribute("error", "Credenziali non valide"); doGet(request, response);
        }
    }
    private static boolean isAuthenticated(HttpServletRequest request) {
        HttpSession session = request.getSession(false); return session != null && Boolean.TRUE.equals(session.getAttribute("loggedIn"));
    }
    private static boolean constantTimeEquals(String left, String right) {
        return MessageDigest.isEqual(left.getBytes(StandardCharsets.UTF_8), right.getBytes(StandardCharsets.UTF_8));
    }
}

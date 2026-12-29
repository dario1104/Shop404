package com.shop404.catalog.controller;

import com.shop404.catalog.filter.AdminAuthFilter;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/admin/logout")
public class AdminLogoutServlet extends HttpServlet {
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        AdminAuthFilter.invalidateSession(request);
        response.sendRedirect(request.getContextPath() + "/admin/login");
    }
}

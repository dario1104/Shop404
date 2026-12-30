package com.shop404.catalog.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.lang.reflect.Proxy;
import org.junit.jupiter.api.Test;

class ContextRootServletTest {
    @Test
    void redirectsContextRootToAdminLogin() throws Exception {
        HttpServletRequest request = (HttpServletRequest) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{HttpServletRequest.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("getContextPath")) {
                        return "/shop404-product-catalog";
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        String[] redirect = new String[1];
        HttpServletResponse response = (HttpServletResponse) Proxy.newProxyInstance(
                getClass().getClassLoader(), new Class<?>[]{HttpServletResponse.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("sendRedirect")) {
                        redirect[0] = (String) args[0];
                        return null;
                    }
                    throw new UnsupportedOperationException(method.getName());
                });

        new ContextRootServlet().doGet(request, response);

        assertEquals("/shop404-product-catalog/admin/login", redirect[0]);
    }
}

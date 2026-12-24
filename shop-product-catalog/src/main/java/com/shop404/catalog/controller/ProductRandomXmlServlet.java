package com.shop404.catalog.controller;

import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.service.*;
import com.shop404.catalog.service.impl.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet(urlPatterns = {"/api/products/random", "/api/products.xml"})
public class ProductRandomXmlServlet extends HttpServlet {
    private ProductService productService;
    private ProductXmlService productXmlService;
    @Override public void init() { productService = new ProductServiceImpl(); productXmlService = new ProductXmlServiceImpl(); }
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String category = request.getParameter("categoria"); if (category == null) category = request.getParameter("category");
        String requestedLimit = request.getParameter("limit"); int limit = 0;
        try {
            if (category == null || category.isBlank()) { CategoriesXmlServlet.sendXmlError(response, 400, "Specificare la categoria"); return; }
            if (requestedLimit != null) limit = Integer.parseInt(requestedLimit);
            String normalizedCategory = category.trim().toLowerCase(java.util.Locale.ROOT);
            String xml = productXmlService.productsXml(normalizedCategory, productService.findRandomActiveProducts(normalizedCategory, limit));
            CategoriesXmlServlet.sendXml(response, xml);
        } catch (IllegalArgumentException e) {
            CategoriesXmlServlet.sendXmlError(response, 400, "Categoria o limite non valido");
        } catch (CatalogException e) {
            getServletContext().log("Product feed request failed", e); CategoriesXmlServlet.sendXmlError(response, 503, "Catalogo temporaneamente non disponibile");
        }
    }
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
    @Override protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
    @Override protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
}

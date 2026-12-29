package com.shop404.catalog.controller;

import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.service.*;
import com.shop404.catalog.service.impl.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/api/products/random")
public class ProductRandomXmlServlet extends HttpServlet {
    private ProductService productService;
    private ProductXmlService productXmlService;
    @Override public void init() { productService = new ProductServiceImpl(); productXmlService = new ProductXmlServiceImpl(); }
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String category = request.getParameter("categoria");
        try {
            if (category == null || category.isBlank()) { CategoriesXmlServlet.sendXmlError(response, 400, "Specificare la categoria"); return; }
            String normalizedCategory = productService.normalizeCategory(category);
            String xml = productXmlService.productsXml(normalizedCategory, productService.findRandomActiveProducts(normalizedCategory));
            CategoriesXmlServlet.sendXml(response, xml);
        } catch (IllegalArgumentException e) {
            CategoriesXmlServlet.sendXmlError(response, 400, "Categoria non valida");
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

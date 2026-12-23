package com.shop404.catalog.controller;

import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.service.*;
import com.shop404.catalog.service.impl.*;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/api/products/*")
public class ProductDetailXmlServlet extends HttpServlet {
    private ProductService productService;
    private ProductXmlService productXmlService;
    @Override public void init() { productService = new ProductServiceImpl(); productXmlService = new ProductXmlServiceImpl(); }
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getPathInfo();
        if (path == null || path.length() < 2 || path.substring(1).contains("/")) { CategoriesXmlServlet.sendXmlError(response, 400, "Identificativo prodotto non valido"); return; }
        try {
            long id = Long.parseLong(path.substring(1));
            var product = productService.findActiveProduct(id);
            if (product.isEmpty()) { CategoriesXmlServlet.sendXmlError(response, 404, "Prodotto non trovato"); return; }
            CategoriesXmlServlet.sendXml(response, productXmlService.productXml(product.get()));
        } catch (NumberFormatException e) { CategoriesXmlServlet.sendXmlError(response, 400, "Identificativo prodotto non valido"); }
        catch (CatalogException e) { getServletContext().log("Product detail request failed", e); CategoriesXmlServlet.sendXmlError(response, 503, "Catalogo temporaneamente non disponibile"); }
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

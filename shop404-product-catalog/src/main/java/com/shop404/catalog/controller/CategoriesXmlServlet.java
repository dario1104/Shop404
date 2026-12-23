package com.shop404.catalog.controller;

import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.service.*;
import com.shop404.catalog.service.impl.*;
import com.shop404.catalog.xml.ApiErrorXml;
import com.shop404.catalog.xml.JaxbXmlCodec;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.IOException;

@WebServlet("/api/categories")
public class CategoriesXmlServlet extends HttpServlet {
    private ProductService productService;
    private ProductXmlService productXmlService;
    @Override public void init() { productService = new ProductServiceImpl(); productXmlService = new ProductXmlServiceImpl(); }
    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try { sendXml(response, productXmlService.categoriesXml(productService.findCategories())); }
        catch (CatalogException e) { getServletContext().log("Categories request failed", e); sendXmlError(response, 503, "Categorie temporaneamente non disponibili"); }
    }
    static void sendXml(HttpServletResponse response, String xml) throws IOException {
        response.setCharacterEncoding("UTF-8"); response.setContentType("application/xml; charset=UTF-8"); response.getWriter().write(xml);
    }
    static void sendXmlError(HttpServletResponse response, int status, String message) throws IOException {
        response.resetBuffer(); response.setStatus(status); response.setCharacterEncoding("UTF-8");
        response.setContentType("application/xml; charset=UTF-8");
        response.getWriter().write(JaxbXmlCodec.marshal(new ApiErrorXml(message)));
    }
    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        sendXmlError(response, 405, "Metodo non consentito");
    }
    @Override protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        sendXmlError(response, 405, "Metodo non consentito");
    }
    @Override protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        sendXmlError(response, 405, "Metodo non consentito");
    }
}

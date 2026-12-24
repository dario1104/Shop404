package com.shop404.catalog.controller;

import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.service.ProductService;
import com.shop404.catalog.service.impl.ProductServiceImpl;
import com.shop404.catalog.xml.InventoryReservationXml;
import com.shop404.catalog.xml.JaxbXmlCodec;
import jakarta.xml.bind.JAXBException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.List;

@WebServlet(urlPatterns = {"/api/inventory/reservations", "/api/inventory/releases"})
public class InventoryReservationServlet extends HttpServlet {
    private static final String TOKEN_HEADER = "X-Shop404-Internal-Token";
    private static final int MAX_REQUEST_BYTES = 16 * 1024;
    private ProductService productService;

    @Override public void init() {
        productService = new ProductServiceImpl();
    }

    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String configuredToken = System.getenv("SHOP404_CATALOG_INTERNAL_TOKEN");
        if (configuredToken == null || configuredToken.isBlank()) {
            getServletContext().log("Inventory reservation token is not configured");
            CategoriesXmlServlet.sendXmlError(response, 503, "Prenotazione inventario non configurata");
            return;
        }
        String suppliedToken = request.getHeader(TOKEN_HEADER);
        if (suppliedToken == null || !MessageDigest.isEqual(
                configuredToken.getBytes(StandardCharsets.UTF_8), suppliedToken.getBytes(StandardCharsets.UTF_8))) {
            CategoriesXmlServlet.sendXmlError(response, 401, "Richiesta interna non autorizzata");
            return;
        }
        if (request.getContentLengthLong() > MAX_REQUEST_BYTES) {
            CategoriesXmlServlet.sendXmlError(response, 413, "Richiesta troppo grande");
            return;
        }
        if (request.getContentType() == null || !request.getContentType().toLowerCase(java.util.Locale.ROOT)
                .startsWith("application/xml")) {
            CategoriesXmlServlet.sendXmlError(response, 415, "È richiesto XML");
            return;
        }

        try {
            request.setCharacterEncoding(StandardCharsets.UTF_8.name());
            String xml = readRequest(request);
            InventoryReservationXml reservation = JaxbXmlCodec.unmarshal(xml, InventoryReservationXml.class);
            if (reservation.getItems() == null || reservation.getItems().isEmpty()) {
                CategoriesXmlServlet.sendXmlError(response, 400, "La prenotazione deve contenere almeno un prodotto");
                return;
            }
            if (reservation.getItems().size() > 100) {
                CategoriesXmlServlet.sendXmlError(response, 400, "La prenotazione supera il limite di prodotti");
                return;
            }
            List<com.shop404.catalog.model.StockReservation> items = reservation.toReservations();
            boolean isRelease = "/api/inventory/releases".equals(request.getServletPath());
            if (isRelease) {
                if (!productService.releaseStock(items)) {
                    CategoriesXmlServlet.sendXmlError(response, 404, "Uno o più prodotti da ripristinare non trovati");
                    return;
                }
            } else if (!productService.reserveStock(items)) {
                CategoriesXmlServlet.sendXmlError(response, 409, "Quantità non disponibile per uno o più prodotti");
                return;
            }
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
        } catch (JAXBException | IllegalArgumentException e) {
            CategoriesXmlServlet.sendXmlError(response, 400, "Dati della prenotazione non validi");
        } catch (CatalogException e) {
            getServletContext().log("Inventory reservation failed", e);
            CategoriesXmlServlet.sendXmlError(response, 503, "Impossibile aggiornare il magazzino");
        }
    }

    private static String readRequest(HttpServletRequest request) throws IOException {
        StringBuilder xml = new StringBuilder();
        char[] buffer = new char[2048];
        int count;
        try (var reader = request.getReader()) {
            while ((count = reader.read(buffer)) != -1) {
                if (xml.length() + count > MAX_REQUEST_BYTES) throw new IllegalArgumentException("Richiesta troppo grande");
                xml.append(buffer, 0, count);
            }
        }
        return xml.toString();
    }

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }

    @Override protected void doPut(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }

    @Override protected void doDelete(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CategoriesXmlServlet.sendXmlError(response, 405, "Metodo non consentito");
    }
}

package com.shop404.catalog.controller;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.regex.Pattern;

@WebServlet("/images/*")
public class ProductImageServlet extends HttpServlet {
    private static final Pattern UPLOADED_IMAGE = Pattern.compile("[0-9a-fA-F-]{36}\\.(png|jpg|gif)");
    private static final Pattern CATALOG_IMAGE = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]{0,100}\\.(png|jpg|gif)");

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getPathInfo();
        if (path == null || !path.startsWith("/") || path.indexOf('/', 1) >= 0) {
            CategoriesXmlServlet.sendXmlError(response, 404, "Immagine non trovata");
            return;
        }
        String name = path.substring(1);

        if (UPLOADED_IMAGE.matcher(name).matches() || CATALOG_IMAGE.matcher(name).matches()) {
            serveImage(name, response);
        } else {
            CategoriesXmlServlet.sendXmlError(response, 404, "Immagine non trovata");
        }
    }

    private void serveImage(String name, HttpServletResponse response) throws IOException {
        InputStream input;
        long contentLength = -1;
        if (UPLOADED_IMAGE.matcher(name).matches()) {
            Path root = uploadDirectory();
            Path image = root.resolve(name).normalize();
            if (!image.startsWith(root) || !Files.isRegularFile(image)) {
                CategoriesXmlServlet.sendXmlError(response, 404, "Immagine non trovata");
                return;
            }
            contentLength = Files.size(image);
            input = Files.newInputStream(image);
        } else {
            input = getServletContext().getResourceAsStream("/images/" + name);
            if (input == null) {
                CategoriesXmlServlet.sendXmlError(response, 404, "Immagine non trovata");
                return;
            }
        }

        response.setContentType(contentType(name));
        response.setHeader("X-Content-Type-Options", "nosniff");
        if (contentLength >= 0) response.setContentLengthLong(contentLength);
        try (input; var output = response.getOutputStream()) {
            input.transferTo(output);
        }
    }

    private static Path uploadDirectory() {
        String base = System.getProperty("catalina.base");
        if (base == null || base.isBlank()) throw new IllegalStateException("Directory immagini non configurata");
        return Paths.get(base, "shop404-product-images").toAbsolutePath().normalize();
    }

    private static String contentType(String name) {
        return switch (name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)) {
            case "png" -> "image/png";
            case "gif" -> "image/gif";
            default -> "image/jpeg";
        };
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

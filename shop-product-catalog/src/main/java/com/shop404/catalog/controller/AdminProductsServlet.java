package com.shop404.catalog.controller;

import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.model.Product;
import com.shop404.catalog.service.ProductService;
import com.shop404.catalog.service.impl.ProductServiceImpl;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;

@WebServlet("/admin/products")
@MultipartConfig(maxFileSize = 5 * 1024 * 1024, maxRequestSize = 6 * 1024 * 1024)
public class AdminProductsServlet extends HttpServlet {
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final String UPLOADED_IMAGE_PREFIX = "/images/";
    private ProductService productService;

    @Override public void init() { productService = new ProductServiceImpl(); }

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String action = request.getParameter("action");
        try {
            if ("new".equals(action)) { request.setAttribute("product", new Product()); forwardForm(request, response); return; }
            if ("edit".equals(action)) {
                long id = parseId(request.getParameter("id"));
                Product product = productService.findProduct(id).orElse(null);
                if (product == null) { response.sendError(404); return; }
                request.setAttribute("product", product); forwardForm(request, response); return;
            }
            request.setAttribute("products", productService.findAllProducts());
            request.getRequestDispatcher("/WEB-INF/views/products.jsp").forward(request, response);
        } catch (IllegalArgumentException e) { response.sendError(400, "Identificativo prodotto non valido"); }
        catch (CatalogException e) { getServletContext().log("Admin product listing failed", e); response.sendError(503, "Catalogo temporaneamente non disponibile"); }
    }

    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        Path uploadedFile = null;
        String action = null;
        try {
            action = request.getParameter("action");
            if ("deactivate".equals(action)) {
                long id = parseId(request.getParameter("id"));
                if (productService.findProduct(id).isEmpty()) { response.sendError(404); return; }
                productService.deactivateProduct(id);
                redirectList(request, response); return;
            }
            if ("activate".equals(action)) {
                long id = parseId(request.getParameter("id"));
                if (!productService.setProductActive(id, true)) { response.sendError(404); return; }
                redirectList(request, response); return;
            }
            if (!"create".equals(action) && !"update".equals(action)) { response.sendError(400, "Azione non valida"); return; }

            Product product = fromRequest(request);
            String previousImage = product.getImage();
            if ("update".equals(action)) {
                product.setId(parseId(request.getParameter("id")));
                Product existingProduct = productService.findProduct(product.getId()).orElse(null);
                if (existingProduct == null) { response.sendError(404); return; }
                previousImage = existingProduct.getImage();
            }

            uploadedFile = saveImageFile(request.getPart("imageFile"));
            if (uploadedFile != null) product.setImage(UPLOADED_IMAGE_PREFIX + uploadedFile.getFileName());

            if ("update".equals(action)) {
                if (!productService.updateProduct(product)) {
                    deleteQuietly(uploadedFile);
                    response.sendError(404);
                    return;
                }
                deleteReplacedUpload(previousImage, product.getImage());
            } else {
                productService.createProduct(product);
            }
            redirectList(request, response);
        } catch (IllegalArgumentException e) {
            deleteQuietly(uploadedFile);
            forwardFormError(request, response, action, e.getMessage());
        } catch (CatalogException e) {
            deleteQuietly(uploadedFile);
            getServletContext().log("Admin product operation failed", e);
            boolean activationAction = "deactivate".equals(action) || "activate".equals(action);
            forwardFormError(request, response, action,
                    activationAction ? "Operazione non riuscita: riprova più tardi" : "Salvataggio non riuscito: controlla i dati e riprova");
        } catch (IllegalStateException e) {
            deleteQuietly(uploadedFile);
            getServletContext().log("Admin product upload rejected", e);
            forwardFormError(request, response, action, "L'immagine non può superare 5 MB");
        } catch (ServletException e) {
            deleteQuietly(uploadedFile);
            getServletContext().log("Admin product request failed", e);
            forwardFormError(request, response, action, "Richiesta non valida");
        }
    }

    private void forwardFormError(HttpServletRequest request, HttpServletResponse response, String action, String message)
            throws ServletException, IOException {
        request.setAttribute("error", message == null ? "Operazione non riuscita" : message);
        if ("deactivate".equals(action) || "activate".equals(action)) {
            request.setAttribute("products", productService.findAllProducts());
            request.getRequestDispatcher("/WEB-INF/views/products.jsp").forward(request, response);
            return;
        }
        request.setAttribute("product", fromRequestSafe(request));
        forwardForm(request, response);
    }

    private static long parseId(String value) {
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new IllegalArgumentException("Identificativo prodotto non valido");
            return id;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Identificativo prodotto non valido");
        }
    }

    private static Product fromRequest(HttpServletRequest request) {
        Product p = new Product(); p.setName(trim(request.getParameter("name"))); p.setDescription(trim(request.getParameter("description")));
        p.setExtendedDescription(trim(request.getParameter("extendedDescription"))); p.setBrand(trim(request.getParameter("brand")));
        p.setImage(trim(request.getParameter("existingImage"))); p.setCategory(trim(request.getParameter("category")));
        String[] activeValues = request.getParameterValues("active");
        p.setActive(activeValues == null || Arrays.asList(activeValues).contains("true"));
        try { p.setPrice(new BigDecimal(request.getParameter("price"))); } catch (RuntimeException e) { throw new IllegalArgumentException("Inserisci un prezzo valido"); }
        try { p.setStockQuantity(Integer.parseInt(request.getParameter("stockQuantity"))); } catch (RuntimeException e) { throw new IllegalArgumentException("Inserisci una disponibilità valida"); }
        return p;
    }

    private static Product fromRequestSafe(HttpServletRequest request) {
        Product p = new Product();
        try {
            p.setName(trim(request.getParameter("name"))); p.setDescription(trim(request.getParameter("description")));
            p.setExtendedDescription(trim(request.getParameter("extendedDescription"))); p.setBrand(trim(request.getParameter("brand")));
            p.setImage(trim(request.getParameter("existingImage"))); p.setCategory(trim(request.getParameter("category")));
            String[] activeValues = request.getParameterValues("active");
            p.setActive(activeValues == null || Arrays.asList(activeValues).contains("true"));
            try { p.setPrice(new BigDecimal(request.getParameter("price"))); } catch (RuntimeException ignored) { }
            try { p.setStockQuantity(Integer.parseInt(request.getParameter("stockQuantity"))); } catch (RuntimeException ignored) { }
            try { p.setId(Long.parseLong(request.getParameter("id"))); } catch (RuntimeException ignored) { }
        } catch (RuntimeException ignored) {
            // Richiesta multipart non leggibile (ad esempio upload oltre il limite): il form viene riproposto vuoto.
        }
        return p;
    }

    private static String trim(String s) { return s == null ? "" : s.trim(); }

    private Path saveImageFile(Part part) throws IOException, ServletException {
        if (part == null || part.getSize() == 0) return null;
        if (part.getSize() > MAX_IMAGE_BYTES) throw new IllegalArgumentException("L'immagine non può superare 5 MB");
        byte[] bytes;
        try (var input = part.getInputStream()) { bytes = input.readAllBytes(); }
        if (bytes.length == 0) return null;
        if (bytes.length > MAX_IMAGE_BYTES) throw new IllegalArgumentException("L'immagine non può superare 5 MB");
        BufferedImage image;
        try (var input = new ByteArrayInputStream(bytes)) { image = ImageIO.read(input); }
        if (image == null) throw new IllegalArgumentException("Carica un'immagine PNG, JPEG o GIF valida");
        String format;
        try (var imageInput = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (imageInput == null) throw new IllegalArgumentException("Carica un'immagine PNG, JPEG o GIF valida");
            var readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) throw new IllegalArgumentException("Carica un'immagine PNG, JPEG o GIF valida");
            var reader = readers.next();
            try { format = reader.getFormatName().toLowerCase(Locale.ROOT); } finally { reader.dispose(); }
        }
        String extension = switch (format) {
            case "png" -> "png";
            case "jpeg", "jpg" -> "jpg";
            case "gif" -> "gif";
            default -> throw new IllegalArgumentException("Formato immagine non supportato: usa PNG, JPEG o GIF");
        };
        Path directory = imagesDirectory();
        Files.createDirectories(directory);
        String filename = UUID.randomUUID() + "." + extension;
        Path target = directory.resolve(filename).normalize();
        if (!target.startsWith(directory)) throw new IllegalArgumentException("Nome immagine non valido");
        Files.write(target, bytes);
        return target;
    }

    private static Path imagesDirectory() {
        String base = System.getProperty("catalina.base");
        if (base == null || base.isBlank()) throw new IllegalStateException("Directory immagini non configurata");
        return Paths.get(base, "shop404-product-images").toAbsolutePath().normalize();
    }

    private void deleteReplacedUpload(String previousImage, String currentImage) {
        if (previousImage == null || previousImage.equals(currentImage)) return;
        String name = null;
        if (previousImage.startsWith(UPLOADED_IMAGE_PREFIX)) name = previousImage.substring(UPLOADED_IMAGE_PREFIX.length());
        else if (previousImage.startsWith("/images/")) name = previousImage.substring("/images/".length());
        if (name == null || !name.matches("[0-9a-fA-F-]{36}\\.(png|jpg|gif)")) return;
        try {
            Path directory = imagesDirectory();
            Path oldImage = directory.resolve(name).normalize();
            if (oldImage.startsWith(directory)) Files.deleteIfExists(oldImage);
        } catch (IOException | RuntimeException e) {
            getServletContext().log("Impossibile eliminare la vecchia immagine caricata", e);
        }
    }

    private void deleteQuietly(Path path) {
        if (path == null) return;
        try { Files.deleteIfExists(path); }
        catch (IOException e) { getServletContext().log("Impossibile eliminare l'immagine caricata", e); }
    }

    private void forwardForm(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        var labels = new java.util.LinkedHashMap<String, String>();
        for (com.shop404.catalog.model.Category category : productService.findCategories()) {
            String name = category.getName();
            labels.put(name, Character.toUpperCase(name.charAt(0)) + name.substring(1));
        }
        request.setAttribute("categoryLabels", labels);
        request.getRequestDispatcher("/WEB-INF/views/product-form.jsp").forward(request, response);
    }

    private static void redirectList(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.sendRedirect(request.getContextPath() + "/admin/products");
    }
}

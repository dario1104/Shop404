package com.shop404.catalog.service.impl;

import com.shop404.catalog.dao.CategoryDao;
import com.shop404.catalog.dao.ProductDao;
import com.shop404.catalog.exception.CatalogException;
import com.shop404.catalog.model.Category;
import com.shop404.catalog.model.Product;
import com.shop404.catalog.model.StockReservation;
import com.shop404.catalog.service.ProductService;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

public class ProductServiceImpl implements ProductService {
    private final ProductDao products;
    private final CategoryDao categories;
    public ProductServiceImpl() { this(new ProductDao(), new CategoryDao()); }
    public ProductServiceImpl(ProductDao products, CategoryDao categories) { this.products = products; this.categories = categories; }
    @Override public List<Product> findRandomActiveProducts(String category, int limit) {
        if (limit < 0) throw new IllegalArgumentException("Il limite non può essere negativo");
        try { return products.findRandomActive(normalizeCategory(category), limit); }
        catch (SQLException e) { throw new CatalogException("Catalogo temporaneamente non disponibile", e); }
    }
    @Override public Optional<Product> findActiveProduct(long id) {
        if (id <= 0) return Optional.empty();
        try { return products.findActiveById(id); }
        catch (SQLException e) { throw new CatalogException("Catalogo temporaneamente non disponibile", e); }
    }
    @Override public List<Category> findCategories() {
        try { return categories.findAll(); }
        catch (SQLException e) { throw new CatalogException("Categorie temporaneamente non disponibili", e); }
    }
    @Override public List<Product> findAllProducts() {
        try { return products.findAll(); }
        catch (SQLException e) { throw new CatalogException("Catalogo temporaneamente non disponibile", e); }
    }
    @Override public Optional<Product> findProduct(long id) {
        if (id <= 0) return Optional.empty();
        try { return products.findById(id); }
        catch (SQLException e) { throw new CatalogException("Catalogo temporaneamente non disponibile", e); }
    }
    @Override public void createProduct(Product product) {
        validate(product);
        try { products.insert(product); }
        catch (java.sql.SQLIntegrityConstraintViolationException e) {
            if (isDuplicateKey(e)) throw new IllegalArgumentException("Esiste già un prodotto con questo nome nella categoria selezionata", e);
            throw new CatalogException("Impossibile creare il prodotto", e);
        }
        catch (SQLException e) { throw new CatalogException("Impossibile creare il prodotto", e); }
    }
    @Override public boolean updateProduct(Product product) {
        validate(product);
        if (product.getId() <= 0) throw new IllegalArgumentException("Identificativo prodotto non valido");
        try {
            Optional<Product> existing = products.findById(product.getId());
            if (existing.isEmpty()) return false;
            return products.update(product);
        }
        catch (IllegalArgumentException e) { throw e; }
        catch (java.sql.SQLIntegrityConstraintViolationException e) {
            if (isDuplicateKey(e)) throw new IllegalArgumentException("Esiste già un prodotto con questo nome nella categoria selezionata", e);
            throw new CatalogException("Impossibile aggiornare il prodotto", e);
        }
        catch (SQLException e) { throw new CatalogException("Impossibile aggiornare il prodotto", e); }
    }
    @Override public boolean deactivateProduct(long id) {
        if (id <= 0) throw new IllegalArgumentException("Identificativo prodotto non valido");
        try {
            Optional<Product> existing = products.findById(id);
            if (existing.isEmpty() || !existing.get().isActive()) return false;
            return products.deactivate(id);
        }
        catch (IllegalArgumentException e) { throw e; }
        catch (SQLException e) { throw new CatalogException("Impossibile disattivare il prodotto", e); }
    }
    @Override public boolean setProductActive(long id, boolean active) {
        if (id <= 0) throw new IllegalArgumentException("Identificativo prodotto non valido");
        try { return products.setActive(id, active); }
        catch (SQLException e) { throw new CatalogException("Impossibile aggiornare la disponibilità del prodotto", e); }
    }
    @Override public boolean reserveStock(List<StockReservation> reservations) {
        validateReservations(reservations);
        try { return products.reserveStock(reservations); }
        catch (SQLException e) { throw new CatalogException("Impossibile aggiornare le quantità del catalogo", e); }
    }
    @Override public boolean releaseStock(List<StockReservation> reservations) {
        validateReservations(reservations);
        try { return products.releaseStock(reservations); }
        catch (SQLException e) { throw new CatalogException("Impossibile ripristinare le quantità del catalogo", e); }
    }
    private static void validateReservations(List<StockReservation> reservations) {
        if (reservations == null || reservations.isEmpty())
            throw new IllegalArgumentException("La prenotazione deve contenere almeno un prodotto");
        var productIds = new HashSet<Long>();
        for (StockReservation reservation : reservations) {
            if (reservation == null || reservation.productId() <= 0 || reservation.quantity() <= 0)
                throw new IllegalArgumentException("Prodotto e quantità richiesta non validi");
            if (!productIds.add(reservation.productId()))
                throw new IllegalArgumentException("Prodotti duplicati nella prenotazione");
        }
    }
    private static boolean isDuplicateKey(java.sql.SQLIntegrityConstraintViolationException e) {
        return e.getErrorCode() == 1062 || "23000".equals(e.getSQLState());
    }
    @Override public String normalizeCategory(String category) {
        if (category == null || category.isBlank()) return null;
        String normalized = category.trim().toLowerCase(java.util.Locale.ROOT);
        if (findCategories().stream().noneMatch(c -> c.getName().equals(normalized))) throw new IllegalArgumentException("Categoria non valida");
        return normalized;
    }
    private void validate(Product p) {
        if (p == null || p.getName() == null || p.getName().isBlank() || p.getName().length() > 200)
            throw new IllegalArgumentException("Nome prodotto obbligatorio (massimo 200 caratteri)");
        if (p.getPrice() == null || p.getPrice().signum() < 0 || p.getPrice().scale() > 2 || p.getPrice().precision() > 12)
            throw new IllegalArgumentException("Prezzo non valido");
        if (p.getStockQuantity() < 0) throw new IllegalArgumentException("La disponibilità non può essere negativa");
        if (p.getDescription() != null && p.getDescription().length() > 65535) throw new IllegalArgumentException("Descrizione troppo lunga");
        if (p.getExtendedDescription() != null && p.getExtendedDescription().length() > 65535) throw new IllegalArgumentException("Descrizione estesa troppo lunga");
        if (p.getCategory() == null || findCategories().stream().noneMatch(c -> c.getName().equals(p.getCategory())))
            throw new IllegalArgumentException("Categoria non valida");
    }
}

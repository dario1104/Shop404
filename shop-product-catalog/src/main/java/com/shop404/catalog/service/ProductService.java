package com.shop404.catalog.service;

import com.shop404.catalog.model.Category;
import com.shop404.catalog.model.Product;
import com.shop404.catalog.model.StockReservation;
import java.util.List;
import java.util.Optional;

/** Catalog use-case contract. */
public interface ProductService {
    List<Product> findRandomActiveProducts(String category, int limit);
    String normalizeCategory(String category);
    Optional<Product> findActiveProduct(long id);
    List<Category> findCategories();
    List<Product> findAllProducts();
    Optional<Product> findProduct(long id);
    void createProduct(Product product);
    boolean updateProduct(Product product);
    boolean deactivateProduct(long id);
    boolean setProductActive(long id, boolean active);
    boolean reserveStock(List<StockReservation> reservations);
    boolean releaseStock(List<StockReservation> reservations);
}

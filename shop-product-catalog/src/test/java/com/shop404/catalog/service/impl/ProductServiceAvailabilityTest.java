package com.shop404.catalog.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shop404.catalog.dao.CategoryDao;
import com.shop404.catalog.dao.ProductDao;
import com.shop404.catalog.model.Category;
import com.shop404.catalog.model.Product;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ProductServiceAvailabilityTest {
    @Test
    void allowsDeactivationBelowFiveActiveProducts() {
        var dao = new FakeProductDao(product(1, "casa", true, 1));
        var service = new ProductServiceImpl(dao, new FakeCategoryDao());

        assertTrue(service.deactivateProduct(1));
    }

    @Test
    void allowsCategoryMoveBelowFiveTotalProducts() {
        var current = product(1, "casa", true, 1);
        var updated = product(1, "libri", true, 1);
        var dao = new FakeProductDao(current);
        var service = new ProductServiceImpl(dao, new FakeCategoryDao());

        assertTrue(service.updateProduct(updated));
    }

    @Test
    void allowsUpdateThatDeactivatesProduct() {
        var current = product(1, "casa", true, 1);
        var updated = product(1, "casa", false, 1);
        var dao = new FakeProductDao(current);
        var service = new ProductServiceImpl(dao, new FakeCategoryDao());

        assertTrue(service.updateProduct(updated));
    }

    @Test
    void returnsFeedWithFewerThanFiveActiveProducts() {
        var dao = new FakeProductDao(null);
        dao.random = List.of(product(1, "casa", true, 1), product(2, "casa", true, 1),
                product(3, "casa", true, 1), product(4, "casa", true, 1));
        var service = new ProductServiceImpl(dao, new FakeCategoryDao());

        var result = service.findRandomActiveProducts("casa");

        assertEquals(4, result.size());
    }

    @Test
    void returnsMoreThanFiveActiveProducts() {
        var dao = new FakeProductDao(null);
        dao.random = List.of(product(1, "casa", true, 1), product(2, "casa", true, 1),
                product(3, "casa", true, 1), product(4, "casa", true, 1),
                product(5, "casa", true, 1), product(6, "casa", true, 1));
        var service = new ProductServiceImpl(dao, new FakeCategoryDao());

        var result = service.findRandomActiveProducts("casa");

        assertEquals(6, result.size());
    }

    @Test
    void keepsZeroStockProductInRandomFeed() {
        var dao = new FakeProductDao(null);
        dao.random = List.of(product(1, "casa", true, 0), product(2, "casa", true, 1),
                product(3, "casa", true, 1), product(4, "casa", true, 1), product(5, "casa", true, 1));
        var service = new ProductServiceImpl(dao, new FakeCategoryDao());

        var result = service.findRandomActiveProducts("casa");

        assertEquals(5, result.size());
        assertEquals(0, result.get(0).getStockQuantity());
    }

    private static Product product(long id, String category, boolean active, int stock) {
        var product = new Product();
        product.setId(id);
        product.setName("Prodotto " + id);
        product.setDescription("Descrizione");
        product.setExtendedDescription("Descrizione estesa");
        product.setPrice(new BigDecimal("10.00"));
        product.setBrand("Marca");
        product.setImage("/images/prodotto.jpg");
        product.setCategory(category);
        product.setActive(active);
        product.setStockQuantity(stock);
        return product;
    }

    private static final class FakeCategoryDao extends CategoryDao {
        @Override public List<Category> findAll() {
            return List.of(new Category(1, "casa", "Casa"), new Category(2, "libri", "Libri"));
        }
    }

    private static final class FakeProductDao extends ProductDao {
        private final Product existing;
        private List<Product> random = List.of();

        private FakeProductDao(Product existing) {
            this.existing = existing;
        }

        @Override public Optional<Product> findById(long id) {
            return Optional.ofNullable(existing);
        }

        @Override public List<Product> findRandomActive(String category) {
            return random;
        }

        @Override public boolean deactivate(long id) {
            return true;
        }

        @Override public boolean setActive(long id, boolean active) {
            return true;
        }

        @Override public boolean update(Product product) {
            return true;
        }
    }
}

package com.shop404.catalog.service.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shop404.catalog.model.Category;
import com.shop404.catalog.model.Product;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProductXmlServiceImplTest {
    private final ProductXmlServiceImpl service = new ProductXmlServiceImpl();

    @Test
    void writesProductsXmlWithEscapingAndAvailability() {
        Product available = product(1L, "Tazza <blu> & rossa", new BigDecimal("12.50"), true, 3);
        Product exhausted = product(2L, "Piattino", new BigDecimal("5.00"), true, 0);

        String xml = service.productsXml("casa", List.of(available, exhausted));

        assertTrue(xml.contains("<prodotti categoria=\"casa\">"));
        assertTrue(xml.contains("<nome>Tazza &lt;blu&gt; &amp; rossa</nome>"));
        assertTrue(xml.contains("<prezzo>12.50</prezzo>"));
        assertTrue(xml.contains("<immagine>/images/prodotto.jpg</immagine>"));
        assertTrue(xml.contains("<disponibilita>Disponibile</disponibilita>"));
        assertTrue(xml.contains("<disponibilita>Esaurito</disponibilita>"));
    }

    @Test
    void writesSingleProductXml() {
        Product product = product(9L, "Lampada", new BigDecimal("30.00"), false, 5);

        String xml = service.productXml(product);

        assertTrue(xml.startsWith("<?xml version="));
        assertTrue(xml.contains("encoding=\"UTF-8\""));
        assertTrue(xml.contains("<prodotto>"));
        assertTrue(xml.contains("<id>9</id>"));
        assertTrue(xml.contains("<disponibilita>Esaurito</disponibilita>"));
    }

    @Test
    void writesCategoriesXml() {
        Category category = new Category();
        category.setId(2L);
        category.setName("libri");
        category.setDescription("Libri & romanzi");

        String xml = service.categoriesXml(List.of(category));

        assertTrue(xml.contains("<categorie>"));
        assertTrue(xml.contains("<id>2</id>"));
        assertTrue(xml.contains("<nome>libri</nome>"));
        assertTrue(xml.contains("<descrizione>Libri &amp; romanzi</descrizione>"));
        assertFalse(xml.contains("<prodotti"));
    }

    private static Product product(long id, String name, BigDecimal price, boolean active, int stock) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setDescription("Descrizione");
        product.setExtendedDescription("Descrizione estesa");
        product.setPrice(price);
        product.setBrand("Marca");
        product.setImage("immagini/prodotto.jpg");
        product.setActive(active);
        product.setStockQuantity(stock);
        return product;
    }
}

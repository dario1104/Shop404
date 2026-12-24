package com.shop404.catalog.xml;

import com.shop404.catalog.model.Category;
import com.shop404.catalog.model.Product;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class CatalogXml {
    private CatalogXml() { }

    @XmlRootElement(name = "prodotti")
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = "products")
    public static class Products {
        @XmlAttribute(name = "categoria")
        private String category;
        @XmlElement(name = "prodotto")
        private List<ProductData> products = new ArrayList<>();

        public Products() { }

        public Products(String category) { this.category = text(category); }

        public void add(ProductData product) { products.add(product); }
    }

    @XmlRootElement(name = "prodotto")
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"id", "name", "description", "extendedDescription", "price", "brand", "image", "availability", "stockQuantity"})
    public static class ProductData {
        private String id;
        @XmlElement(name = "nome")
        private String name;
        @XmlElement(name = "descrizione")
        private String description;
        @XmlElement(name = "descrizioneEstesa")
        private String extendedDescription;
        @XmlElement(name = "prezzo")
        private String price;
        @XmlElement(name = "marca")
        private String brand;
        @XmlElement(name = "immagine")
        private String image;
        @XmlElement(name = "disponibilita")
        private String availability;
        @XmlElement(name = "stockQuantity")
        private int stockQuantity;

        public ProductData() { }

        public ProductData(Product product) {
            id = Long.toString(product.getId());
            name = text(product.getName());
            description = text(product.getDescription());
            extendedDescription = text(product.getExtendedDescription());
            BigDecimal productPrice = product.getPrice();
            price = productPrice == null ? "0.00" : productPrice.toPlainString();
            brand = text(product.getBrand());
            image = text(productImageUrl(product.getImage()));
            stockQuantity = product.getStockQuantity();
            availability = product.isActive() && product.getStockQuantity() > 0 ? "Disponibile" : "Esaurito";
        }
    }

    @XmlRootElement(name = "categorie")
    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = "categories")
    public static class Categories {
        @XmlElement(name = "categoria")
        private List<CategoryData> categories = new ArrayList<>();

        public Categories() { }

        public void add(CategoryData category) { categories.add(category); }
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"id", "name", "description"})
    public static class CategoryData {
        private String id;
        @XmlElement(name = "nome")
        private String name;
        @XmlElement(name = "descrizione")
        private String description;

        public CategoryData() { }

        public CategoryData(Category category) {
            id = Long.toString(category.getId());
            name = text(category.getName());
            description = text(category.getDescription());
        }
    }

    private static String productImageUrl(String image) {
        if (image == null) return "";
        String filename = null;
        if (image.startsWith("immagini/")) filename = image.substring("immagini/".length());
        else if (image.startsWith("/api/catalog/images/")) filename = image.substring("/api/catalog/images/".length());
        else if (image.startsWith("/images/")) filename = image.substring("/images/".length());
        else return image;
        return filename.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,100}\\.(png|jpg|gif)")
                ? "/images/" + filename : "";
    }

    private static String text(String value) { return value == null ? "" : value; }
}

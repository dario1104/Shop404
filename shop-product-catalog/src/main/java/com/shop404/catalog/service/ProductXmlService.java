package com.shop404.catalog.service;

import com.shop404.catalog.model.Category;
import com.shop404.catalog.model.Product;
import java.util.List;

/** XML serialization contract for the public catalog API. */
public interface ProductXmlService {
    String productsXml(String category, List<Product> products);
    String productXml(Product product);
    String categoriesXml(List<Category> categories);
}

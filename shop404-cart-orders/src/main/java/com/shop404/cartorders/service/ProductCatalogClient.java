package com.shop404.cartorders.service;

/** Contract for HTTP calls from Spring to the Jakarta catalog service. */
public interface ProductCatalogClient {
    String getRandomProductsXml(String category, int limit);
    String getProductXml(long productId);
    String getCategoriesXml();
}

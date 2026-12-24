package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.request.StockReservation;
import java.util.List;

/** Contract for HTTP calls from Spring to the Jakarta catalog service. */
public interface ProductCatalogClient {
    String getRandomProductsXml(String category, int limit);
    String getProductXml(long productId);
    String getCategoriesXml();
    void reserveStock(List<StockReservation> reservations);
}

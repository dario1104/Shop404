package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.request.StockReservation;
import com.shop404.cartorders.dto.response.CatalogImage;
import java.util.List;

public interface ProductCatalogClient {
    String getRandomProductsXml(String category, int limit);
    String getProductXml(long productId);
    String getCategoriesXml();
    CatalogImage getImage(String imageName);
    void reserveStock(List<StockReservation> reservations);
    void releaseStock(List<StockReservation> reservations);
}

package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.response.CatalogImage;
import com.shop404.cartorders.service.ProductCatalogClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}")
public class CatalogImageProxyController {
    private final ProductCatalogClient productCatalogClient;

    public CatalogImageProxyController(ProductCatalogClient productCatalogClient) {
        this.productCatalogClient = productCatalogClient;
    }

    @GetMapping("/api/catalog/images/{imageName}")
    public ResponseEntity<byte[]> apiImage(@PathVariable String imageName) {
        return serve(imageName);
    }

    @GetMapping("/images/{imageName}")
    public ResponseEntity<byte[]> catalogImage(@PathVariable String imageName) {
        return serve(imageName);
    }

    private ResponseEntity<byte[]> serve(String imageName) {
        CatalogImage image = productCatalogClient.getImage(imageName);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .header("X-Content-Type-Options", "nosniff")
                .body(image.content());
    }
}

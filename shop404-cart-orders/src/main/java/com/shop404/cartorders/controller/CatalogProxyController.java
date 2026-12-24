package com.shop404.cartorders.controller;

import com.shop404.cartorders.service.ProductCatalogClient;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/catalog")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}")
public class CatalogProxyController {
    private final ProductCatalogClient productCatalogClient;

    public CatalogProxyController(ProductCatalogClient productCatalogClient) {
        this.productCatalogClient = productCatalogClient;
    }

    @GetMapping(value = "/products/random", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> products(@RequestParam String category,
                                           @RequestParam(defaultValue = "0") int limit) {
        if (limit < 0) throw new IllegalArgumentException("limit non può essere negativo");
        return XmlResponses.ok(productCatalogClient.getRandomProductsXml(category, limit));
    }

    @GetMapping(value = "/products/{productId}", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> product(@PathVariable long productId) {
        return XmlResponses.ok(productCatalogClient.getProductXml(productId));
    }

    @GetMapping(value = "/categories", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> categories() {
        return XmlResponses.ok(productCatalogClient.getCategoriesXml());
    }
}

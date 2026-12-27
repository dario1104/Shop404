package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.request.AddCartItemRequest;
import com.shop404.cartorders.dto.request.UpdateCartItemRequest;
import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.service.CartService;
import com.shop404.cartorders.service.CartXmlService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}", allowCredentials = "false")
public class CartController {
    private final CartService cartService;
    private final CartXmlService cartXmlService;

    public CartController(CartService cartService, CartXmlService cartXmlService) {
        this.cartService = cartService;
        this.cartXmlService = cartXmlService;
    }

    @GetMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> get() {
        CartResponse cart = cartService.getActiveCart();
        return XmlResponses.ok(cartXmlService.toXml(cart));
    }

    @PostMapping(value = "/items", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> add(@RequestBody AddCartItemRequest body) {
        CartResponse cart = cartService.addItem(body);
        return XmlResponses.ok(cartXmlService.toXml(cart));
    }

    @PutMapping(value = "/items/{productId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> update(@PathVariable long productId, @RequestBody UpdateCartItemRequest body) {
        CartResponse cart = cartService.updateItem(productId, body);
        return XmlResponses.ok(cartXmlService.toXml(cart));
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<Void> remove(@PathVariable long productId) {
        cartService.removeItem(productId);
        return ResponseEntity.noContent().build();
    }
}

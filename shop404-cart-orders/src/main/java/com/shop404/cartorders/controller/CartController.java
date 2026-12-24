package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.request.AddCartItemRequest;
import com.shop404.cartorders.dto.request.UpdateCartItemRequest;
import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.service.CartService;
import com.shop404.cartorders.service.CartXmlService;
import com.shop404.cartorders.xml.JaxbXmlCodec;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}")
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
        return xml(cartXmlService.toXml(cart));
    }

    @PostMapping(value = "/items", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> add(@RequestBody AddCartItemRequest body) {
        CartResponse cart = cartService.addItem(body);
        return xml(cartXmlService.toXml(cart));
    }

    @PutMapping(value = "/items/{productId}", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> update(@PathVariable long productId,
                                         @RequestBody UpdateCartItemRequest body) {
        CartResponse cart = cartService.updateItem(productId, body);
        return xml(cartXmlService.toXml(cart));
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<Void> remove(@PathVariable long productId) {
        cartService.removeItem(productId);
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<String> xml(String body) {
        return ResponseEntity.ok()
                .contentType(JaxbXmlCodec.APPLICATION_XML_UTF8)
                .body(body);
    }
}

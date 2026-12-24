package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.request.AddCartItemRequest;
import com.shop404.cartorders.dto.request.UpdateCartItemRequest;
import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.service.CartService;
import com.shop404.cartorders.service.CartXmlService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}", allowCredentials = "false")
public class CartController {
    private static final String CART_HEADER = "X-Cart-Id";
    private final CartService cartService;
    private final CartXmlService cartXmlService;

    public CartController(CartService cartService, CartXmlService cartXmlService) {
        this.cartService = cartService;
        this.cartXmlService = cartXmlService;
    }

    @GetMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> get(@RequestHeader(value = CART_HEADER, required = false) String cartId,
                                      HttpServletRequest request) {
        CartResponse cart = cartService.getActiveCart(readKey(cartId));
        return XmlResponses.ok(cartXmlService.toXml(cart));
    }

    @PostMapping(value = "/items", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> add(@RequestHeader(value = CART_HEADER, required = false) String cartId,
                                      @RequestBody AddCartItemRequest body) {
        CartResponse cart = cartService.addItem(readKey(cartId), body);
        return XmlResponses.ok(cartXmlService.toXml(cart));
    }

    @PutMapping(value = "/items/{productId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> update(@RequestHeader(value = CART_HEADER, required = false) String cartId,
                                         @PathVariable long productId, @RequestBody UpdateCartItemRequest body) {
        CartResponse cart = cartService.updateItem(readKey(cartId), productId, body);
        return XmlResponses.ok(cartXmlService.toXml(cart));
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<Void> remove(@RequestHeader(value = CART_HEADER, required = false) String cartId,
                                       @PathVariable long productId) {
        cartService.removeItem(readKey(cartId), productId);
        return ResponseEntity.noContent().build();
    }

    private UUID readKey(String value) {
        if (value == null || value.isBlank()) return UUID.randomUUID();
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Header X-Cart-Id non valido");
        }
    }
}

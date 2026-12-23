package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.request.AddCartItemRequest;
import com.shop404.cartorders.dto.request.UpdateCartItemRequest;
import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.service.CartService;
import com.shop404.cartorders.service.CartXmlService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.CookieValue;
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
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}", allowCredentials = "true")
public class CartController {
    private final CartService cartService;
    private final CartXmlService cartXmlService;

    public CartController(CartService cartService, CartXmlService cartXmlService) {
        this.cartService = cartService;
        this.cartXmlService = cartXmlService;
    }

    @GetMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> get(@CookieValue(value = "anonCartId", required = false) String cookie,
                                      HttpServletRequest request) {
        CartResponse cart = cartService.getActiveCart(readKey(cookie));
        return xml(cartXmlService.toXml(cart), cart.anonymousKey(), request);
    }

    @PostMapping(value = "/items", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> add(@CookieValue(value = "anonCartId", required = false) String cookie,
                                      @RequestBody AddCartItemRequest body, HttpServletRequest request) {
        CartResponse cart = cartService.addItem(readKey(cookie), body);
        return xml(cartXmlService.toXml(cart), cart.anonymousKey(), request);
    }

    @PutMapping(value = "/items/{productId}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> update(@CookieValue(value = "anonCartId", required = false) String cookie,
                                         @PathVariable long productId, @RequestBody UpdateCartItemRequest body,
                                         HttpServletRequest request) {
        CartResponse cart = cartService.updateItem(readKey(cookie), productId, body);
        return xml(cartXmlService.toXml(cart), cart.anonymousKey(), request);
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<Void> remove(@CookieValue(value = "anonCartId", required = false) String cookie,
                                       @PathVariable long productId, HttpServletRequest request) {
        UUID key = cartService.removeItem(readKey(cookie), productId);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie(key, request).toString()).build();
    }

    private UUID readKey(String value) {
        if (value == null || value.isBlank()) return UUID.randomUUID();
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Cookie anonCartId non valido");
        }
    }

    private ResponseCookie cookie(UUID key, HttpServletRequest request) {
        return ResponseCookie.from("anonCartId", key.toString())
                .httpOnly(true).sameSite("Lax").path("/").secure(request.isSecure()).build();
    }

    private ResponseEntity<String> xml(String body, UUID key, HttpServletRequest request) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML)
                .header(HttpHeaders.SET_COOKIE, cookie(key, request).toString()).body(body);
    }
}

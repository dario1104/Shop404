package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.response.OrderResponse;
import com.shop404.cartorders.service.CheckoutService;
import com.shop404.cartorders.xml.OrderXmlWriter;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/checkout")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}", allowCredentials = "false")
public class CheckoutController {
    private static final String CART_HEADER = "X-Cart-Id";
    private final CheckoutService checkoutService;
    private final OrderXmlWriter writer;

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
        this.writer = new OrderXmlWriter();
    }

    @PostMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> checkout(@RequestHeader(value = CART_HEADER, required = false) String cartId) {
        UUID oldKey = parse(cartId);
        UUID next = UUID.randomUUID();
        OrderResponse order = checkoutService.checkout(oldKey, next);
        return ResponseEntity.ok()
                .contentType(com.shop404.cartorders.xml.JaxbXmlCodec.APPLICATION_XML_UTF8)
                .header("X-Cart-Id", next.toString())
                .body(writer.toXml(order));
    }

    private UUID parse(String key) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("Header X-Cart-Id mancante");
        try {
            return UUID.fromString(key);
        } catch (Exception e) {
            throw new IllegalArgumentException("Header X-Cart-Id non valido");
        }
    }
}

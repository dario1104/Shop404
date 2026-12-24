package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.response.OrderResponse;
import com.shop404.cartorders.service.CheckoutService;
import com.shop404.cartorders.xml.OrderXmlWriter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/checkout")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}")
public class CheckoutController {
    private final CheckoutService checkoutService;
    private final OrderXmlWriter writer = new OrderXmlWriter();

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PostMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> checkout() {
        OrderResponse order = checkoutService.checkout();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_XML)
                .body(writer.toXml(order));
    }
}

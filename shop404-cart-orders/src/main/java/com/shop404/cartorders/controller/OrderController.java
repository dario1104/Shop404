package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.response.OrderResponse;
import com.shop404.cartorders.service.OrderService;
import com.shop404.cartorders.xml.OrderXmlWriter;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/orders")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}")
public class OrderController {
    private final OrderService orderService;
    private final OrderXmlWriter writer = new OrderXmlWriter();

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> all() {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML)
                .body(writer.toHistoryXml(orderService.findAll()));
    }

    @GetMapping(value = "/{orderId}", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> byId(@PathVariable long orderId) {
        OrderResponse order = orderService.findById(orderId)
                .orElseThrow(() -> new com.shop404.cartorders.exception.NotFoundException("Ordine non trovato"));
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML).body(writer.toXml(order));
    }
}

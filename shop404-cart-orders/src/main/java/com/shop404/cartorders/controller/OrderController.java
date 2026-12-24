package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.response.OrderResponse;
import com.shop404.cartorders.exception.NotFoundException;
import com.shop404.cartorders.service.OrderService;
import com.shop404.cartorders.xml.JaxbXmlCodec;
import com.shop404.cartorders.xml.OrderXmlWriter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}", allowCredentials = "false")
public class OrderController {
    private final OrderService orderService;
    private final OrderXmlWriter writer = new OrderXmlWriter();

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> all() {
        return ResponseEntity.ok().contentType(JaxbXmlCodec.APPLICATION_XML_UTF8)
                .body(writer.toHistoryXml(orderService.findAll()));
    }

    @GetMapping(value = "/{orderId}", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> byId(@PathVariable long orderId) {
        OrderResponse order = orderService.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Ordine non trovato"));
        return ResponseEntity.ok().contentType(JaxbXmlCodec.APPLICATION_XML_UTF8)
                .body(writer.toXml(order));
    }
}

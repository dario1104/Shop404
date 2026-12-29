package com.shop404.cartorders.controller;

import com.shop404.cartorders.dto.response.OrderResponse;
import com.shop404.cartorders.service.CheckoutService;
import com.shop404.cartorders.xml.OrderXmlWriter;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/checkout")
@CrossOrigin(origins = "${shop404.frontend.origin:http://localhost:8080}", allowCredentials = "false")
public class CheckoutController {
    private final CheckoutService checkoutService;
    private final OrderXmlWriter writer;

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
        this.writer = new OrderXmlWriter();
    }

    @PostMapping(produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> checkout(
            @RequestParam(name = "accettaModifichePrezzo", defaultValue = "false") boolean accettaModifichePrezzo) {
        OrderResponse order = checkoutService.checkout(accettaModifichePrezzo);
        return XmlResponses.ok(writer.toXml(order));
    }
}

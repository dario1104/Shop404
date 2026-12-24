package com.shop404.cartorders.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shop404.cartorders.dto.response.CartItemResponse;
import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.xml.CartXml;
import com.shop404.cartorders.xml.JaxbXmlCodec;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CartXmlServiceImplTest {
    private final CartXmlServiceImpl service = new CartXmlServiceImpl();

    @Test
    void writesEmptyCartXml() throws Exception {
        String xml = service.toXml(new CartResponse(UUID.randomUUID(), List.of(), BigDecimal.ZERO));

        assertTrue(xml.startsWith("<?xml version="));
        assertTrue(xml.contains("encoding=\"UTF-8\""));
        assertTrue(JaxbXmlCodec.unmarshal(xml, CartXml.class).getItems().isEmpty());
    }

    @Test
    void writesItemsWithAvailabilityAndEscaping() throws Exception {
        CartItemResponse available = new CartItemResponse(1L, "Tè & Caffè <bio>", new BigDecimal("4.90"),
                "immagini/te.jpg", 2, new BigDecimal("9.80"), true);
        CartItemResponse unavailable = new CartItemResponse(2L, "Lampada", new BigDecimal("18.00"),
                "immagini/lampada.jpg", 1, new BigDecimal("18.00"), false);
        CartResponse cart = new CartResponse(UUID.randomUUID(), List.of(available, unavailable), new BigDecimal("27.80"));

        String xml = service.toXml(cart);

        CartXml parsed = JaxbXmlCodec.unmarshal(xml, CartXml.class);
        assertEquals(2, parsed.getItems().size());
        assertEquals("Tè & Caffè <bio>", parsed.getItems().get(0).getName());
        assertEquals("4.90", parsed.getItems().get(0).getUnitPrice());
        assertTrue(parsed.getItems().get(0).isAvailable());
        assertFalse(parsed.getItems().get(1).isAvailable());
    }
}

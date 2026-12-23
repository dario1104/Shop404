package com.shop404.cartorders.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.shop404.cartorders.dto.response.OrderItemResponse;
import com.shop404.cartorders.dto.response.OrderResponse;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderXmlWriterTest {
    private final OrderXmlWriter writer = new OrderXmlWriter();

    @Test
    void writesEscapedOrderDetailXml() throws Exception {
        OrderItemResponse item = new OrderItemResponse(7L, "Tazza <Speciale> & \"Co\"", new BigDecimal("12.50"),
                "immagini/tazza.jpg", 2, new BigDecimal("25.00"));
        OrderResponse order = new OrderResponse(42L, UUID.randomUUID(), LocalDateTime.of(2026, 12, 23, 10, 15, 0),
                "CONFIRMED", new BigDecimal("25.00"), List.of(item));

        String xml = writer.toXml(order);

        OrderXml parsed = JaxbXmlCodec.unmarshal(xml, OrderXml.class);
        assertEquals(42L, parsed.getId());
        assertEquals("2026-12-23T10:15:00", parsed.getDate());
        assertEquals("Tazza <Speciale> & \"Co\"", parsed.getItems().get(0).getName());
        assertEquals(2, parsed.getItems().get(0).getQuantity());
        assertEquals("25.00", parsed.getItems().get(0).getSubtotal());
    }

    @Test
    void writesHistoryRootWithMultipleOrders() throws Exception {
        OrderResponse first = new OrderResponse(1L, UUID.randomUUID(), LocalDateTime.of(2026, 1, 1, 9, 0),
                "CONFIRMED", new BigDecimal("10.00"), List.of());
        OrderResponse second = new OrderResponse(2L, UUID.randomUUID(), LocalDateTime.of(2026, 1, 2, 9, 0),
                "CONFIRMED", new BigDecimal("20.00"), List.of());

        String xml = writer.toHistoryXml(List.of(first, second));

        OrderHistoryXml parsed = JaxbXmlCodec.unmarshal(xml, OrderHistoryXml.class);
        assertEquals(List.of(1L, 2L), parsed.getOrders().stream().map(OrderXml::getId).toList());
        assertFalse(xml.contains("null"));
    }
}

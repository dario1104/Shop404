package com.shop404.cartorders.xml;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shop404.cartorders.dto.request.StockReservation;
import java.util.List;
import org.junit.jupiter.api.Test;

class InventoryReservationXmlTest {
    @Test
    void serializesProductIdsAndQuantitiesForCatalogReservation() {
        String xml = JaxbXmlCodec.marshal(new InventoryReservationXml(
                List.of(new StockReservation(12, 3), new StockReservation(19, 1))));

        assertTrue(xml.contains("<prenotazione>"));
        assertTrue(xml.contains("<idProdotto>12</idProdotto>"));
        assertTrue(xml.contains("<quantita>3</quantita>"));
        assertTrue(xml.contains("<idProdotto>19</idProdotto>"));
        assertTrue(xml.contains("<quantita>1</quantita>"));
    }
}

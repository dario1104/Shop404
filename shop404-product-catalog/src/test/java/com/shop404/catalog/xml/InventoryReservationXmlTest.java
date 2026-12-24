package com.shop404.catalog.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.shop404.catalog.model.StockReservation;
import java.util.List;
import org.junit.jupiter.api.Test;

class InventoryReservationXmlTest {
    @Test
    void parsesProductIdsAndQuantitiesFromReservationXml() throws Exception {
        String xml = """
                <prenotazione>
                  <elemento><idProdotto>12</idProdotto><quantita>3</quantita></elemento>
                  <elemento><idProdotto>19</idProdotto><quantita>1</quantita></elemento>
                </prenotazione>
                """;

        InventoryReservationXml reservation = JaxbXmlCodec.unmarshal(xml, InventoryReservationXml.class);

        assertEquals(List.of(new StockReservation(12, 3), new StockReservation(19, 1)),
                reservation.toReservations());
    }
}

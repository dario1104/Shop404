package com.shop404.cartorders.xml;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shop404.cartorders.exception.PriceChangedException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class PriceChangeErrorXmlTest {
    @Test
    void marshalsPriceChangeDetailsForFrontendConfirmation() {
        var exception = new PriceChangedException(
                List.of(new PriceChangedException.Variazione(42L, "Lampada",
                        new BigDecimal("10.00"), new BigDecimal("12.00"), 3)),
                new BigDecimal("30.00"), new BigDecimal("36.00"));

        String xml = JaxbXmlCodec.marshal(new PriceChangeErrorXml(exception));

        assertTrue(xml.contains("<codice>PREZZI_MODIFICATI</codice>"));
        assertTrue(xml.contains("<totalePrecedente>30.00</totalePrecedente>"));
        assertTrue(xml.contains("<totaleAttuale>36.00</totaleAttuale>"));
        assertTrue(xml.contains("<prezzoPrecedente>10.00</prezzoPrecedente>"));
        assertTrue(xml.contains("<prezzoAttuale>12.00</prezzoAttuale>"));
        assertTrue(xml.contains("<nome>Lampada</nome>"));
    }
}

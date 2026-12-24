package com.shop404.cartorders.xml;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import jakarta.xml.bind.JAXBException;
import org.junit.jupiter.api.Test;

class CatalogProductXmlReaderTest {
    @Test
    void readsSingleProductDocument() throws JAXBException {
        CatalogProductXml product = CatalogProductXmlReader.findProduct(productXml(17), 17);

        assertNotNull(product);
        assertEquals("17", product.getId());
        assertEquals("Prodotto 17", product.getName());
    }

    @Test
    void readsProductFromCatalogList() throws JAXBException {
        String xml = "<?xml version=\"1.0\"?><prodotti categoria=\"casa\">"
                + productXmlContent(16) + productXmlContent(17) + "</prodotti>";

        CatalogProductXml product = CatalogProductXmlReader.findProduct(xml, 17);

        assertNotNull(product);
        assertEquals("Prodotto 17", product.getName());
    }

    @Test
    void rejectsDocumentsWithDoctype() {
        String xml = "<!DOCTYPE prodotto [<!ENTITY xxe SYSTEM \"file:///C:/Windows/win.ini\">]>"
                + "<prodotto>" + productXmlContent(17).replace("Prodotto 17", "&xxe;") + "</prodotto>";

        assertThrows(JAXBException.class, () -> JaxbXmlCodec.unmarshal(xml, CatalogProductXml.class));
    }

    private static String productXml(long id) {
        return "<prodotto>" + productXmlContent(id) + "</prodotto>";
    }

    private static String productXmlContent(long id) {
        return "<id>" + id + "</id><nome>Prodotto " + id + "</nome>"
                + "<descrizione>Descrizione</descrizione><descrizioneEstesa>Dettaglio</descrizioneEstesa>"
                + "<prezzo>12.50</prezzo><marca>Marca</marca><immagine>/images/prodotto.jpg</immagine>"
                + "<disponibilita>Disponibile</disponibilita>";
    }
}

package com.shop404.cartorders.xml;

import com.shop404.cartorders.exception.CatalogUnavailableException;
import com.shop404.cartorders.exception.NotFoundException;
import jakarta.xml.bind.JAXBException;
import java.math.BigDecimal;

/** Legge e valida il dettaglio prodotto in XML restituito dal catalogo. */
public final class CatalogProductReader {
    private CatalogProductReader() { }

    public static CatalogProduct read(String xml, long expectedId) {
        try {
            CatalogProductXml product = CatalogProductXmlReader.findProduct(xml, expectedId);
            if (product == null) throw new NotFoundException("Prodotto non trovato");
            long id = Long.parseLong(required(product.getId()));
            if (id != expectedId) throw new IllegalArgumentException("ID prodotto non coerente");
            String availability = required(product.getAvailability());
            return new CatalogProduct(id, required(product.getName()),
                    new BigDecimal(required(product.getPrice())), required(product.getImage()),
                    "Disponibile".equalsIgnoreCase(availability), product.getStockQuantity());
        } catch (NotFoundException e) {
            throw e;
        } catch (JAXBException | IllegalArgumentException | NullPointerException e) {
            throw new CatalogUnavailableException("Risposta XML del catalogo non valida", e);
        }
    }

    private static String required(String value) {
        if (value == null) throw new IllegalArgumentException("Campo XML obbligatorio mancante");
        return value;
    }

    public record CatalogProduct(long id, String name, BigDecimal price, String image,
                                 boolean available, int stockQuantity) { }
}

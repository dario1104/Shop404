package com.shop404.cartorders.xml;

import jakarta.xml.bind.JAXBException;
import java.util.List;

public final class CatalogProductXmlReader {
    private CatalogProductXmlReader() { }

    public static CatalogProductXml findProduct(String xml, long expectedId) throws JAXBException {
        for (CatalogProductXml product : readProducts(xml)) {
            if (Long.parseLong(product.getId()) == expectedId) return product;
        }
        return null;
    }

    private static List<CatalogProductXml> readProducts(String xml) throws JAXBException {
        try {
            return List.of(JaxbXmlCodec.unmarshal(xml, CatalogProductXml.class));
        } catch (JAXBException singleProductError) {
            try {
                return JaxbXmlCodec.unmarshal(xml, CatalogProductsXml.class).getProducts();
            } catch (JAXBException productsError) {
                productsError.addSuppressed(singleProductError);
                throw productsError;
            }
        }
    }
}

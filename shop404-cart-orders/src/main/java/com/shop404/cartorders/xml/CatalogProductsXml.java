package com.shop404.cartorders.xml;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;

@XmlRootElement(name = "prodotti")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = "products")
public class CatalogProductsXml {
    @XmlAttribute(name = "categoria")
    private String category;
    @XmlElement(name = "prodotto")
    private List<CatalogProductXml> products = new ArrayList<>();

    public CatalogProductsXml() { }

    public List<CatalogProductXml> getProducts() { return products; }
}

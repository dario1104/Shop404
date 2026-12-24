package com.shop404.cartorders.xml;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;

@XmlRootElement(name = "prodotto")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = {"id", "name", "description", "extendedDescription", "price", "brand", "image", "availability", "stockQuantity"})
public class CatalogProductXml {
    private String id;
    @XmlElement(name = "nome")
    private String name;
    @XmlElement(name = "descrizione")
    private String description;
    @XmlElement(name = "descrizioneEstesa")
    private String extendedDescription;
    @XmlElement(name = "prezzo")
    private String price;
    @XmlElement(name = "marca")
    private String brand;
    @XmlElement(name = "immagine")
    private String image;
    @XmlElement(name = "disponibilita")
    private String availability;
    @XmlElement(name = "stockQuantity")
    private int stockQuantity;

    public CatalogProductXml() { }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getPrice() { return price; }
    public String getImage() { return image; }
    public String getAvailability() { return availability; }
    public int getStockQuantity() { return stockQuantity; }
}

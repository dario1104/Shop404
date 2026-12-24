package com.shop404.catalog.xml;

import com.shop404.catalog.model.StockReservation;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;

@XmlRootElement(name = "prenotazione")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = "items")
public class InventoryReservationXml {
    @XmlElement(name = "elemento")
    private List<Item> items = new ArrayList<>();

    public InventoryReservationXml() { }

    public List<Item> getItems() { return items; }

    public List<StockReservation> toReservations() {
        return items.stream().map(item -> new StockReservation(item.productId, item.quantity)).toList();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"productId", "quantity"})
    public static class Item {
        @XmlElement(name = "idProdotto")
        private long productId;
        @XmlElement(name = "quantita")
        private int quantity;

        public Item() { }

        public long getProductId() { return productId; }
        public int getQuantity() { return quantity; }
    }
}

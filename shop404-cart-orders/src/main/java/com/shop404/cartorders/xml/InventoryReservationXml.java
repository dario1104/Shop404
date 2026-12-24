package com.shop404.cartorders.xml;

import com.shop404.cartorders.dto.request.StockReservation;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.List;

@XmlRootElement(name = "prenotazione")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = "items")
public class InventoryReservationXml {
    @XmlElement(name = "elemento")
    private List<Item> items;

    public InventoryReservationXml() { }

    public InventoryReservationXml(List<StockReservation> reservations) {
        items = reservations.stream().map(Item::new).toList();
    }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"productId", "quantity"})
    public static class Item {
        @XmlElement(name = "idProdotto")
        private long productId;
        @XmlElement(name = "quantita")
        private int quantity;

        public Item() { }

        private Item(StockReservation reservation) {
            productId = reservation.productId();
            quantity = reservation.quantity();
        }
    }
}

package com.shop404.cartorders.xml;

import com.shop404.cartorders.dto.response.CartItemResponse;
import com.shop404.cartorders.dto.response.CartResponse;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.ArrayList;
import java.util.List;

@XmlRootElement(name = "carrello")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = "items")
public class CartXml {
    @XmlElement(name = "elemento")
    private List<Item> items = new ArrayList<>();

    public CartXml() { }

    public CartXml(CartResponse response) {
        items = response.items().stream().map(Item::new).toList();
    }

    public List<Item> getItems() { return items; }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"productId", "name", "unitPrice", "quantity", "image", "available"})
    public static class Item {
        @XmlElement(name = "idProdotto")
        private long productId;
        @XmlElement(name = "nome")
        private String name;
        @XmlElement(name = "prezzoUnitario")
        private String unitPrice;
        @XmlElement(name = "quantita")
        private int quantity;
        @XmlElement(name = "immagine")
        private String image;
        @XmlElement(name = "disponibile")
        private boolean available;

        public Item() { }

        private Item(CartItemResponse item) {
            productId = item.productId();
            name = item.productName();
            unitPrice = item.unitPrice().toPlainString();
            quantity = item.quantity();
            image = item.image() == null ? "" : item.image();
            available = item.available();
        }

        public String getName() { return name; }
        public String getUnitPrice() { return unitPrice; }
        public int getQuantity() { return quantity; }
        public String getImage() { return image; }
        public boolean isAvailable() { return available; }
    }
}

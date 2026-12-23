package com.shop404.cartorders.xml;

import com.shop404.cartorders.dto.response.OrderItemResponse;
import com.shop404.cartorders.dto.response.OrderResponse;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElementWrapper;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@XmlRootElement(name = "ordine")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = {"date", "status", "total", "items"})
public class OrderXml {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @XmlAttribute(name = "id")
    private long id;
    @XmlElement(name = "data")
    private String date;
    @XmlElement(name = "stato")
    private String status;
    @XmlElement(name = "totale")
    private String total;
    @XmlElementWrapper(name = "elementi")
    @XmlElement(name = "elemento")
    private List<Item> items = new ArrayList<>();

    public OrderXml() { }

    public OrderXml(OrderResponse order) {
        id = order.id();
        date = order.createdAt() == null ? "" : DATE_FORMAT.format(order.createdAt());
        status = text(order.status());
        total = order.total().toPlainString();
        items = order.items().stream().map(Item::new).toList();
    }

    public long getId() { return id; }
    public String getDate() { return date; }
    public String getStatus() { return status; }
    public String getTotal() { return total; }
    public List<Item> getItems() { return items; }

    @XmlAccessorType(XmlAccessType.FIELD)
    @XmlType(propOrder = {"productId", "name", "unitPrice", "quantity", "image", "subtotal"})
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
        @XmlElement(name = "subtotale")
        private String subtotal;

        public Item() { }

        private Item(OrderItemResponse item) {
            productId = item.productId();
            name = text(item.productName());
            unitPrice = item.unitPrice().toPlainString();
            quantity = item.quantity();
            image = item.image() == null ? "" : item.image();
            subtotal = item.lineTotal().toPlainString();
        }

        public String getName() { return name; }
        public int getQuantity() { return quantity; }
        public String getSubtotal() { return subtotal; }
    }

    private static String text(String value) { return value == null ? "" : value; }
}

package com.shop404.cartorders.xml;

import com.shop404.cartorders.dto.response.OrderResponse;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.List;

@XmlRootElement(name = "ordini")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlType(propOrder = "orders")
public class OrderHistoryXml {
    @XmlElement(name = "ordine")
    private List<OrderXml> orders;

    public OrderHistoryXml() { }

    public OrderHistoryXml(List<OrderResponse> orders) {
        this.orders = orders.stream().map(OrderXml::new).toList();
    }

    public List<OrderXml> getOrders() { return orders; }
}

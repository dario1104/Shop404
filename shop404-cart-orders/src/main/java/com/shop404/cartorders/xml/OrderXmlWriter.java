package com.shop404.cartorders.xml;

import com.shop404.cartorders.dto.response.OrderResponse;
import java.util.List;

public class OrderXmlWriter {
    public String toXml(OrderResponse order) {
        return JaxbXmlCodec.marshal(new OrderXml(order));
    }

    public String toHistoryXml(List<OrderResponse> orders) {
        return JaxbXmlCodec.marshal(new OrderHistoryXml(orders));
    }
}

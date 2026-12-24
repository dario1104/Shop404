package com.shop404.cartorders.service.impl;

import com.shop404.cartorders.dto.response.OrderResponse;
import com.shop404.cartorders.service.OrderService;
import org.springframework.stereotype.Service;
import com.shop404.cartorders.repository.OrderRepository;
import com.shop404.cartorders.entity.Order;
import com.shop404.cartorders.dto.response.OrderItemResponse;
import java.util.List;
import java.util.Optional;

@Service
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orders;

    public OrderServiceImpl(OrderRepository orders) {
        this.orders = orders;
    }

    @Override
    public List<OrderResponse> findAll() {
        return orders.findAllByOrderByCreatedAtDesc().stream().map(this::map).toList();
    }

    @Override
    public Optional<OrderResponse> findById(long id) {
        return orders.findById(id).map(this::map);
    }

    private OrderResponse map(Order order) {
        var items = order.getItems().stream().map(item -> new OrderItemResponse(item.getProductId(),
                item.getProductName(), item.getUnitPrice(), item.getImage(), item.getQuantity(), item.getLineTotal())).toList();
        return new OrderResponse(order.getId(), order.getCreatedAt(), order.getStatus(), order.getTotal(), items);
    }
}

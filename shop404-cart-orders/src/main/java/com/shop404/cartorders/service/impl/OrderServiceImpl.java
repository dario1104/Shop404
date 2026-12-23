package com.shop404.cartorders.service.impl;

import com.shop404.cartorders.dto.response.OrderResponse;
import com.shop404.cartorders.service.OrderService;
import org.springframework.stereotype.Service;
import com.shop404.cartorders.repository.OrderRepository; import com.shop404.cartorders.entity.Order; import com.shop404.cartorders.dto.response.OrderItemResponse;
import java.util.List;
import java.util.Optional;

@Service
public class OrderServiceImpl implements OrderService {
    private final OrderRepository orders; public OrderServiceImpl(OrderRepository orders){this.orders=orders;}
    @Override public List<OrderResponse> findAll(){return orders.findAllByOrderByCreatedAtDesc().stream().map(this::map).toList();}
    @Override public Optional<OrderResponse> findById(long id){return orders.findById(id).map(this::map);}
    private OrderResponse map(Order o){var items=o.getItems().stream().map(i->new OrderItemResponse(i.getProductId(),i.getProductName(),i.getUnitPrice(),i.getImage(),i.getQuantity(),i.getLineTotal())).toList();return new OrderResponse(o.getId(),o.getAnonymousKey(),o.getCreatedAt(),o.getStatus(),o.getTotal(),items);}
}

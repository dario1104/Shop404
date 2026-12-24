package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.response.OrderResponse;
import java.util.List;
import java.util.Optional;

/** Order history use-case contract. */
public interface OrderService {
    List<OrderResponse> findAll();
    Optional<OrderResponse> findById(long orderId);
}

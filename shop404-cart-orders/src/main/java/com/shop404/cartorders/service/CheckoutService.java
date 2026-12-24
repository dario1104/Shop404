package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.response.OrderResponse;
import java.util.UUID;

/** Checkout use-case contract. */
public interface CheckoutService {
    OrderResponse checkout(UUID anonymousKey, UUID nextAnonymousKey);
}

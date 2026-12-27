package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.response.OrderResponse;

/** Checkout use-case contract. */
public interface CheckoutService {
    OrderResponse checkout();
}

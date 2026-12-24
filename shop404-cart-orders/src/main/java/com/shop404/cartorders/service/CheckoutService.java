package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.response.OrderResponse;

/** Checkout use-case contract for the single shared Shop404 cart. */
public interface CheckoutService {
    OrderResponse checkout();
}

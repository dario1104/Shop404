package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.dto.request.AddCartItemRequest;
import com.shop404.cartorders.dto.request.UpdateCartItemRequest;

/** Cart use-case contract for the single shared Shop404 cart. */
public interface CartService {
    CartResponse getActiveCart();
    CartResponse addItem(AddCartItemRequest request);
    CartResponse updateItem(long productId, UpdateCartItemRequest request);
    void removeItem(long productId);
}

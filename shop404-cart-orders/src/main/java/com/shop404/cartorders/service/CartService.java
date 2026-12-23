package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.response.CartResponse;
import com.shop404.cartorders.dto.request.AddCartItemRequest;
import com.shop404.cartorders.dto.request.UpdateCartItemRequest;
import java.util.UUID;

/** Cart use-case contract. */
public interface CartService {
    CartResponse getActiveCart(UUID anonymousKey);
    CartResponse addItem(UUID anonymousKey, AddCartItemRequest request);
    CartResponse updateItem(UUID anonymousKey, long productId, UpdateCartItemRequest request);
    UUID removeItem(UUID anonymousKey, long productId);
}

package com.shop404.cartorders.service;

import com.shop404.cartorders.dto.response.CartResponse;

/** XML serialization contract for carts. */
public interface CartXmlService {
    String toXml(CartResponse cart);
}

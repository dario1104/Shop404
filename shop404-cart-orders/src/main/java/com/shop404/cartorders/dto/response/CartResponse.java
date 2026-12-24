package com.shop404.cartorders.dto.response;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record CartResponse(UUID anonymousKey, List<CartItemResponse> items, BigDecimal total) { }

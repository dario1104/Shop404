package com.shop404.cartorders.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record OrderResponse(long id, UUID anonymousKey, LocalDateTime createdAt, String status,
                            BigDecimal total, List<OrderItemResponse> items) { }

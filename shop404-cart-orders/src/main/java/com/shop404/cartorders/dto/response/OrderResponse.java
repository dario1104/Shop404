package com.shop404.cartorders.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(long id, LocalDateTime createdAt, String status,
                            BigDecimal total, List<OrderItemResponse> items) { }

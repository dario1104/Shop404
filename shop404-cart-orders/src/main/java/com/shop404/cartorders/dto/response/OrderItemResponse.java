package com.shop404.cartorders.dto.response;

import java.math.BigDecimal;

public record OrderItemResponse(long productId, String productName, BigDecimal unitPrice, String image,
                                int quantity, BigDecimal lineTotal) { }

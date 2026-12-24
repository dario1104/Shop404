package com.shop404.cartorders.dto.response;

import java.math.BigDecimal;

public record CartItemResponse(long productId, String productName, BigDecimal unitPrice, String image,
                               int quantity, BigDecimal lineTotal, boolean available) { }

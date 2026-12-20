package com.laioffer.onlineorder.model;

import com.laioffer.onlineorder.entity.OrderEntity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record OrderDto(
        Long orderId,
        BigDecimal totalPrice,
        String status,
        OffsetDateTime createdAt
) {

    public OrderDto(OrderEntity order) {
        this(
                order.id(),
                order.totalPrice(),
                order.status(),
                order.createdAt()
        );
    }
}

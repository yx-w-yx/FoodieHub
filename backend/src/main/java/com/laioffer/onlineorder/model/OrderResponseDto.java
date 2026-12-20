package com.laioffer.onlineorder.model;

import com.laioffer.onlineorder.entity.OrderEntity;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record OrderResponseDto(
        Long orderId,
        BigDecimal totalPrice,
        String status,
        OffsetDateTime createdAt,
        List<OrderDetailDto> items
) {

    public OrderResponseDto(OrderEntity order, List<OrderDetailDto> items) {
        this(
                order.id(),
                order.totalPrice(),
                order.status(),
                order.createdAt(),
                items
        );
    }
}

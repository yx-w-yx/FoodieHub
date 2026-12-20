package com.laioffer.onlineorder.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import java.math.BigDecimal;

@Table("order_details")
public record OrderDetailEntity(
        @Id Long id,
        Long orderId,
        Integer menuItemId,
        String itemName,
        BigDecimal unitPrice,
        Integer quantity
) {
}

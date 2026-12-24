package com.laioffer.onlineorder.model;

import com.laioffer.onlineorder.entity.OrderDetailEntity;

import java.math.BigDecimal;

public record OrderDetailDto(
        Integer menuItemId,
        String itemName,
        BigDecimal unitPrice,
        Integer quantity
) {

    public OrderDetailDto(OrderDetailEntity detail) {
        this(
                detail.menuItemId(),
                detail.itemName(),
                detail.unitPrice(),
                detail.quantity()
        );
    }
}

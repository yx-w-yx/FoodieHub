package com.laioffer.onlineorder.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.data.relational.core.sql.In;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Table("orders")
public record OrderEntity(
        @Id Long id,
        Integer customerId,
        BigDecimal totalPrice,
        String status,
        OffsetDateTime createdAt
) {
}

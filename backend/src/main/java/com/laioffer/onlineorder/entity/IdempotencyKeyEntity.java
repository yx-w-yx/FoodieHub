package com.laioffer.onlineorder.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.data.relational.core.sql.In;

import java.time.OffsetDateTime;
import java.util.UUID;

@Table("idempotency_keys")
public record IdempotencyKeyEntity(
        @Id Long id,
        Integer customerId,
        UUID idempotencyKey,
        Long orderId,
        OffsetDateTime createdAt
) {
}

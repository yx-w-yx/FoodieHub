package com.laioffer.onlineorder.repository;

import com.laioffer.onlineorder.entity.IdempotencyKeyEntity;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.CrudRepository;

import java.util.Optional;
import java.util.UUID;

public interface IdempotencyKeyRepository extends CrudRepository<IdempotencyKeyEntity, Long>{

    // Attempt to claim an idempotency key
    @Modifying
    @Query("""
            INSERT INTO idempotency_keys(customer_id, idempotency_key)
            VALUES (:customerId, :key)
            ON CONFLICT (customer_id, idempotency_key)
            DO NOTHING
            """)
    int tryInsert(
            @Param("customerId") Integer customerId,
            @Param("key") UUID key
    );

    // Find an existing idempotency record
    Optional<IdempotencyKeyEntity> findByCustomerIdAndIdempotencyKey(
            Integer customerId, UUID idempotencyKey);

    //Associate the key with the created order
    @Modifying
    @Query("""
            UPDATE idempotency_keys
            SET order_id = :orderId
            WHERE customer_id = :customerId 
              AND idempotency_key = :key 
              AND order_id IS NULL 
            """)
    int updateOrderId(
            @Param("customerId") Integer customerId,
            @Param("key") UUID key,
            @Param("orderId") Long orderId
    );
}

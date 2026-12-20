package com.laioffer.onlineorder.repository;

import com.laioffer.onlineorder.entity.OrderEntity;
import org.springframework.data.repository.CrudRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends CrudRepository<OrderEntity, Long> {

    List<OrderEntity> findAllByCustomerIdOrderByCreatedAtDesc(
            Integer customerId
    );

    Optional<OrderEntity> findByIdAndCustomerId(
            Long id,
            Integer customerId
    );
}

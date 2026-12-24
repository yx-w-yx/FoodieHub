package com.laioffer.onlineorder.repository;

import com.laioffer.onlineorder.entity.OrderDetailEntity;
import com.laioffer.onlineorder.entity.OrderEntity;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface OrderDetailRepository extends CrudRepository<OrderDetailEntity, Long> {

    List<OrderDetailEntity> findAllByOrderId(Long orderId);
}

package com.laioffer.onlineorder.repository;


import com.laioffer.onlineorder.entity.OrderItemEntity;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;

import java.util.List;


public interface OrderItemRepository extends ListCrudRepository<OrderItemEntity, Long> {


    List<OrderItemEntity> getAllByCartId(Long cartId);


    OrderItemEntity findByCartIdAndMenuItemId(Long cartId, Long menuItemId);


    @Modifying
    @Query("DELETE FROM order_items WHERE cart_id = :cartId")
    void deleteByCartId(Long cartId);

    @Modifying
    @Query("""
            UPDATE order_items
            SET quantity = :quantity
            WHERE id = :itemId AND cart_id = :cartId AND :quantity > 0
            """)
    int updateQuantity(
            @Param("itemId") Long itemId,
            @Param("cartId") Long cartId,
            @Param("quantity") Integer quantity
    );

    @Modifying
    @Query("""
            DELETE FROM order_items
            WHERE id = :itemId AND cart_id = :cartId
            """)
    int deleteCartItem(
            @Param("itemId") Long itemId,
            @Param("cartId") Long cartId
    );
}

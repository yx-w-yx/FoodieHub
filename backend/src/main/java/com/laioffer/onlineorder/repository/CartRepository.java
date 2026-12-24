package com.laioffer.onlineorder.repository;


import com.laioffer.onlineorder.entity.CartEntity;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;

public interface CartRepository extends ListCrudRepository<CartEntity, Long> {


    CartEntity getByCustomerId(Long customerId);


    @Modifying
    @Query("UPDATE carts SET total_price = :totalPrice WHERE id = :cartId")
    void updateTotalPrice(Long cartId, Double totalPrice);

    @Modifying
    @Query("""
            UPDATE carts
            SET total_price = (
                SELECT COALESCE(SUM(price * quantity), 0)
                FROM order_items
                WHERE cart_id = :cartId
            )
            WHERE id = :cartId
            """)
    int recalculateTotalPrice(@Param("cartId") Long cartId);

    @Query("""
            SELECT * FROM carts
            WHERE customer_id = :customerId
            FOR UPDATE 
            """)
    CartEntity getByCustomerIdForUpdate(
            @Param("customerId") Long customerId
    );
}

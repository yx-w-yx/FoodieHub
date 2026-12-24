package com.laioffer.onlineorder.repository;

import com.laioffer.onlineorder.entity.MenuItemEntity;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MenuItemRepository extends ListCrudRepository<MenuItemEntity, Long> {


    List<MenuItemEntity> getByRestaurantId(Long restaurantId);

    @Modifying
    @Query("""
            UPDATE menu_items
            SET stock = stock - :quantity
            WHERE id = :menuItemId 
              AND :quantity > 0 
              AND stock >= :quantity
            """)
    int deductStock(
              @Param("menuItemId") Long menuItemId,
              @Param("quantity") Integer quantity
    );
}

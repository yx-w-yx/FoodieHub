package com.laioffer.onlineorder.service;

import com.laioffer.onlineorder.entity.MenuItemEntity;
import com.laioffer.onlineorder.model.MenuItemDto;
import com.laioffer.onlineorder.repository.MenuItemRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MenuItemService {

    private final MenuItemRepository menuItemRepository;

    public MenuItemService(
            MenuItemRepository menuItemRepository) {

        this.menuItemRepository = menuItemRepository;
    }

    // Cache menu items by restaurant ID
    @Cacheable(
            cacheNames = "menus",
            key = "#restaurantId",
            sync = true
    )
    public List<MenuItemDto> getMenuItemsByRestaurantId(
            long restaurantId) {


        // Load menu items from the database
        List<MenuItemEntity> menuItems =
                menuItemRepository.getByRestaurantId(restaurantId);

        // Convert entities to DTOs without real-time inventory
        return menuItems.stream()
                .map(MenuItemDto::new)
                .toList();
    }

    // Always retrieve the latest menu item from the database
    public MenuItemEntity getMenuItemById(long id) {
        return menuItemRepository.findById(id).get();
    }
}
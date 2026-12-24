package com.laioffer.onlineorder.service;


import com.laioffer.onlineorder.entity.CartEntity;
import com.laioffer.onlineorder.entity.MenuItemEntity;
import com.laioffer.onlineorder.entity.OrderItemEntity;
import com.laioffer.onlineorder.model.CartDto;
import com.laioffer.onlineorder.model.OrderItemDto;
import com.laioffer.onlineorder.repository.CartRepository;
import com.laioffer.onlineorder.repository.MenuItemRepository;
import com.laioffer.onlineorder.repository.OrderItemRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;


import java.util.ArrayList;
import java.util.List;


@Service
public class CartService {


    private final CartRepository cartRepository;
    private final MenuItemRepository menuItemRepository;
    private final OrderItemRepository orderItemRepository;


    public CartService(
            CartRepository cartRepository,
            MenuItemRepository menuItemRepository,
            OrderItemRepository orderItemRepository) {
        this.cartRepository = cartRepository;
        this.menuItemRepository = menuItemRepository;
        this.orderItemRepository = orderItemRepository;
    }


    @CacheEvict(cacheNames = "cart", key = "#customerId")
    @Transactional
    public void addMenuItemToCart(long customerId, long menuItemId) {

        // 1. Lock the customer's cart
        CartEntity cart = cartRepository.getByCustomerIdForUpdate(customerId);

        // 2. Find the menu item
        MenuItemEntity menuItem = menuItemRepository.findById(menuItemId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Menu item not found"));

        //3.Find the existing cart item
        OrderItemEntity orderItem = orderItemRepository
                .findByCartIdAndMenuItemId(cart.id(), menuItem.id());

        Long orderItemId;
        int quantity;

        // 4. Determine the new quantity
        if (orderItem == null) {
            orderItemId = null;
            quantity = 1;
        } else {
            orderItemId = orderItem.id();
            quantity = orderItem.quantity() + 1;
        }

        // 5. Create or update the cart item
        OrderItemEntity newOrderItem = new OrderItemEntity(
                orderItemId, menuItemId, cart.id(), menuItem.price(), quantity);

        orderItemRepository.save(newOrderItem);

        // 6. Recalculate the cart total
        cartRepository.recalculateTotalPrice(cart.id());
    }

    @CacheEvict(cacheNames =  "cart", key = "#customerId")
    @Transactional
    public void updateCartItemQuantity(Long customerId, Long itemId, Integer quantity) {

        // 1. Validate quantity
        if(quantity == null || quantity <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Quantity must be greater than zero");
        }

        //2.Lock the customer's cart
        CartEntity cart = cartRepository.getByCustomerIdForUpdate(customerId);

        // 3. Update the item quantity
        int updatedRows = orderItemRepository.updateQuantity(
                itemId, cart.id(), quantity);

        // 4. Check whether the item exists in this cart
        if (updatedRows == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found");
        }

        // 5. Recalculate the cart total
        cartRepository.recalculateTotalPrice(cart.id());
    }

    @CacheEvict(cacheNames = "cart", key = "#customerId")
    @Transactional
    public void removeCartItem(Long customerId, Long itemId) {

        // 1.Lock the customer's cart
        CartEntity cart = cartRepository.getByCustomerIdForUpdate(customerId);

        // 2.Delete the item from this cart
        int deletedRows = orderItemRepository.deleteCartItem(itemId, cart.id());

        // 3.check whether the item exists
        if(deletedRows == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart item not found");
        }

        // 4. Recalculate the cart total
        cartRepository.recalculateTotalPrice(cart.id());
    }

    @Cacheable("cart")
    public CartDto getCart(Long customerId) {
        CartEntity cart = cartRepository.getByCustomerId(customerId);
        List<OrderItemEntity> orderItems = orderItemRepository.getAllByCartId(cart.id());
        List<OrderItemDto> orderItemDtos = getOrderItemDtos(orderItems);
        return new CartDto(cart, orderItemDtos);
    }


    @CacheEvict(cacheNames = "cart", key = "#customerId")
    @Transactional
    public void clearCart(Long customerId) {
        CartEntity cart= cartRepository.getByCustomerIdForUpdate(customerId);

        orderItemRepository.deleteByCartId(cart.id());

        cartRepository.recalculateTotalPrice(cart.id());

    }


    private List<OrderItemDto> getOrderItemDtos(List<OrderItemEntity> orderItems) {
        List<OrderItemDto> orderItemDtos = new ArrayList<>();
        for (OrderItemEntity orderItem : orderItems) {
            MenuItemEntity menuItem = menuItemRepository.findById(orderItem.menuItemId()).get();
            OrderItemDto orderItemDto = new OrderItemDto(orderItem, menuItem);
            orderItemDtos.add(orderItemDto);
        }
        return orderItemDtos;
    }
}

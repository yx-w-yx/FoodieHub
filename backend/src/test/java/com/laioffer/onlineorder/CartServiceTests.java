package com.laioffer.onlineorder;

import com.laioffer.onlineorder.entity.CartEntity;
import com.laioffer.onlineorder.entity.MenuItemEntity;
import com.laioffer.onlineorder.entity.OrderItemEntity;
import com.laioffer.onlineorder.model.CartDto;
import com.laioffer.onlineorder.repository.CartRepository;
import com.laioffer.onlineorder.repository.MenuItemRepository;
import com.laioffer.onlineorder.repository.OrderItemRepository;
import com.laioffer.onlineorder.service.CartService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class CartServiceTests {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private MenuItemRepository menuItemRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    private CartService cartService;

    @BeforeEach
    void setup() {
        cartService = new CartService(
                cartRepository,
                menuItemRepository,
                orderItemRepository
        );
    }

    // 1. Add a new menu item to the cart
    @Test
    void addMenuItemToCart_whenItemDoesNotExist_shouldCreateOrderItem() {

        // Arrange
        long customerId = 1L;
        long menuItemId = 2L;
        long cartId = 3L;

        CartEntity cart = new CartEntity(cartId, customerId, 0.0);

        MenuItemEntity menuItem = new MenuItemEntity(
                menuItemId, 1L, "Burger", "", 10.0, "", 100
        );

        Mockito.when(cartRepository.getByCustomerIdForUpdate(customerId))
                .thenReturn(cart);

        Mockito.when(menuItemRepository.findById(menuItemId))
                .thenReturn(Optional.of(menuItem));

        Mockito.when(orderItemRepository
                        .findByCartIdAndMenuItemId(cartId, menuItemId))
                .thenReturn(null);

        // Act
        cartService.addMenuItemToCart(customerId, menuItemId);

        // Assert
        OrderItemEntity newOrderItem = new OrderItemEntity(
                null, menuItemId, cartId, 10.0, 1
        );

        Mockito.verify(orderItemRepository).save(newOrderItem);
        Mockito.verify(cartRepository).recalculateTotalPrice(cartId);
    }

    // 2. Increase the quantity of an existing item
    @Test
    void addMenuItemToCart_whenItemExists_shouldIncreaseQuantity() {

        // Arrange
        long customerId = 1L;
        long menuItemId = 2L;
        long cartId = 3L;
        long orderItemId = 4L;

        CartEntity cart = new CartEntity(cartId, customerId, 10.0);

        MenuItemEntity menuItem = new MenuItemEntity(
                menuItemId, 1L, "Burger", "", 10.0, "", 100
        );

        OrderItemEntity existingItem = new OrderItemEntity(
                orderItemId, menuItemId, cartId, 10.0, 1
        );

        Mockito.when(cartRepository.getByCustomerIdForUpdate(customerId))
                .thenReturn(cart);

        Mockito.when(menuItemRepository.findById(menuItemId))
                .thenReturn(Optional.of(menuItem));

        Mockito.when(orderItemRepository
                        .findByCartIdAndMenuItemId(cartId, menuItemId))
                .thenReturn(existingItem);

        // Act
        cartService.addMenuItemToCart(customerId, menuItemId);

        // Assert
        OrderItemEntity updatedItem = new OrderItemEntity(
                orderItemId, menuItemId, cartId, 10.0, 2
        );

        Mockito.verify(orderItemRepository).save(updatedItem);
        Mockito.verify(cartRepository).recalculateTotalPrice(cartId);
    }

    // 3. Retrieve the shopping cart
    @Test
    void getCart_shouldReturnCartDto() {

        // Arrange
        long customerId = 1L;
        long cartId = 3L;

        CartEntity cart = new CartEntity(cartId, customerId, 21.0);

        List<OrderItemEntity> orderItems = List.of(
                new OrderItemEntity(1L, 1L, cartId, 1.0, 1),
                new OrderItemEntity(2L, 2L, cartId, 10.0, 2)
        );

        List<MenuItemEntity> menuItems = List.of(
                new MenuItemEntity(
                        1L, 1L, "Fries", "", 1.0, "", 100
                ),
                new MenuItemEntity(
                        2L, 1L, "Burger", "", 10.0, "", 100
                )
        );

        Mockito.when(cartRepository.getByCustomerId(customerId))
                .thenReturn(cart);

        Mockito.when(orderItemRepository.getAllByCartId(cartId))
                .thenReturn(orderItems);

        Mockito.when(menuItemRepository.findById(1L))
                .thenReturn(Optional.of(menuItems.get(0)));

        Mockito.when(menuItemRepository.findById(2L))
                .thenReturn(Optional.of(menuItems.get(1)));

        // Act
        CartDto cartDto = cartService.getCart(customerId);

        // Assert
        Assertions.assertNotNull(cartDto);
        Assertions.assertEquals(cartId, cartDto.id());
        Assertions.assertEquals(cart.totalPrice(), cartDto.totalPrice());
        Assertions.assertEquals(2, cartDto.orderItems().size());
    }

    // 4. Clear the shopping cart
    @Test
    void clearCart_shouldRemoveAllItemsAndRecalculateTotalPrice() {

        // Arrange
        long customerId = 1L;
        long cartId = 2L;

        CartEntity cart = new CartEntity(cartId, customerId, 21.0);

        Mockito.when(cartRepository.getByCustomerIdForUpdate(customerId))
                .thenReturn(cart);

        // Act
        cartService.clearCart(customerId);

        // Assert
        Mockito.verify(orderItemRepository).deleteByCartId(cartId);
        Mockito.verify(cartRepository).recalculateTotalPrice(cartId);
    }

    // 5. Update item quantity successfully
    @Test
    void updateCartItemQuantity_whenValid_shouldUpdateQuantity() {

        // Arrange
        long customerId = 1L;
        long cartId = 2L;
        long itemId = 3L;
        int quantity = 5;

        CartEntity cart = new CartEntity(cartId, customerId, 10.0);

        Mockito.when(cartRepository.getByCustomerIdForUpdate(customerId))
                .thenReturn(cart);

        Mockito.when(orderItemRepository.updateQuantity(
                        itemId, cartId, quantity))
                .thenReturn(1);

        // Act
        cartService.updateCartItemQuantity(
                customerId, itemId, quantity
        );

        // Assert
        Mockito.verify(orderItemRepository)
                .updateQuantity(itemId, cartId, quantity);

        Mockito.verify(cartRepository)
                .recalculateTotalPrice(cartId);
    }

    // 6. Reject zero quantity
    @Test
    void updateCartItemQuantity_whenQuantityIsZero_shouldThrowBadRequest() {

        // Act
        ResponseStatusException exception = Assertions.assertThrows(
                ResponseStatusException.class,
                () -> cartService.updateCartItemQuantity(1L, 3L, 0)
        );

        // Assert
        Assertions.assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        Mockito.verifyNoInteractions(
                cartRepository,
                orderItemRepository
        );
    }

    // 7. Reject negative quantity
    @Test
    void updateCartItemQuantity_whenQuantityIsNegative_shouldThrowBadRequest() {

        // Act
        ResponseStatusException exception = Assertions.assertThrows(
                ResponseStatusException.class,
                () -> cartService.updateCartItemQuantity(1L, 3L, -1)
        );

        // Assert
        Assertions.assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        Mockito.verifyNoInteractions(
                cartRepository,
                orderItemRepository
        );
    }

    // 8. Reject null quantity
    @Test
    void updateCartItemQuantity_whenQuantityIsNull_shouldThrowBadRequest() {

        // Act
        ResponseStatusException exception = Assertions.assertThrows(
                ResponseStatusException.class,
                () -> cartService.updateCartItemQuantity(1L, 3L, null)
        );

        // Assert
        Assertions.assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        Mockito.verifyNoInteractions(
                cartRepository,
                orderItemRepository
        );
    }

    // 9. Reject updating an item that is not in the cart
    @Test
    void updateCartItemQuantity_whenItemNotFound_shouldThrowNotFound() {

        // Arrange
        long customerId = 1L;
        long cartId = 2L;
        long itemId = 999L;

        CartEntity cart = new CartEntity(cartId, customerId, 10.0);

        Mockito.when(cartRepository.getByCustomerIdForUpdate(customerId))
                .thenReturn(cart);

        Mockito.when(orderItemRepository.updateQuantity(
                        itemId, cartId, 3))
                .thenReturn(0);

        // Act
        ResponseStatusException exception = Assertions.assertThrows(
                ResponseStatusException.class,
                () -> cartService.updateCartItemQuantity(
                        customerId, itemId, 3
                )
        );

        // Assert
        Assertions.assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        Mockito.verify(cartRepository, Mockito.never())
                .recalculateTotalPrice(Mockito.anyLong());
    }

    // 10. Remove an existing cart item
    @Test
    void removeCartItem_whenItemExists_shouldRemoveItem() {

        // Arrange
        long customerId = 1L;
        long cartId = 2L;
        long itemId = 3L;

        CartEntity cart = new CartEntity(cartId, customerId, 10.0);

        Mockito.when(cartRepository.getByCustomerIdForUpdate(customerId))
                .thenReturn(cart);

        Mockito.when(orderItemRepository.deleteCartItem(itemId, cartId))
                .thenReturn(1);

        // Act
        cartService.removeCartItem(customerId, itemId);

        // Assert
        Mockito.verify(orderItemRepository)
                .deleteCartItem(itemId, cartId);

        Mockito.verify(cartRepository)
                .recalculateTotalPrice(cartId);
    }

    // 11. Reject removing a nonexistent cart item
    @Test
    void removeCartItem_whenItemNotFound_shouldThrowNotFound() {

        // Arrange
        long customerId = 1L;
        long cartId = 2L;
        long itemId = 999L;

        CartEntity cart = new CartEntity(cartId, customerId, 10.0);

        Mockito.when(cartRepository.getByCustomerIdForUpdate(customerId))
                .thenReturn(cart);

        Mockito.when(orderItemRepository.deleteCartItem(itemId, cartId))
                .thenReturn(0);

        // Act
        ResponseStatusException exception = Assertions.assertThrows(
                ResponseStatusException.class,
                () -> cartService.removeCartItem(customerId, itemId)
        );

        // Assert
        Assertions.assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        Mockito.verify(cartRepository, Mockito.never())
                .recalculateTotalPrice(Mockito.anyLong());
    }

    // 12. Reject adding a nonexistent menu item
    @Test
    void addMenuItemToCart_whenMenuItemNotFound_shouldThrowNotFound() {

        // Arrange
        long customerId = 1L;
        long cartId = 2L;
        long menuItemId = 999L;

        CartEntity cart = new CartEntity(cartId, customerId, 0.0);

        Mockito.when(cartRepository.getByCustomerIdForUpdate(customerId))
                .thenReturn(cart);

        Mockito.when(menuItemRepository.findById(menuItemId))
                .thenReturn(Optional.empty());

        // Act
        ResponseStatusException exception = Assertions.assertThrows(
                ResponseStatusException.class,
                () -> cartService.addMenuItemToCart(
                        customerId, menuItemId
                )
        );

        // Assert
        Assertions.assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        Mockito.verifyNoInteractions(orderItemRepository);

        Mockito.verify(cartRepository, Mockito.never())
                .recalculateTotalPrice(Mockito.anyLong());
    }
}
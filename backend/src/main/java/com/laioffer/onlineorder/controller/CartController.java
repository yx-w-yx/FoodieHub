package com.laioffer.onlineorder.controller;

import com.laioffer.onlineorder.entity.CustomerEntity;
import com.laioffer.onlineorder.model.AddToCartBody;
import com.laioffer.onlineorder.model.CartDto;
import com.laioffer.onlineorder.service.CartService;
import com.laioffer.onlineorder.service.CustomerService;
import com.laioffer.onlineorder.service.OrderService;
import com.laioffer.onlineorder.model.OrderDto;
import com.laioffer.onlineorder.model.UpdateCartItemBody;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.http.HttpStatus;

import java.util.UUID;


@RestController
public class CartController {

    private final CartService cartService;
    private final CustomerService customerService;
    private final  OrderService orderService;

    public CartController(
            CartService cartService,
            CustomerService customerService,
            OrderService orderService
    ) {
        this.cartService = cartService;
        this.customerService = customerService;
        this.orderService = orderService;
    }


    @GetMapping("/cart")
    public CartDto getCart(@AuthenticationPrincipal User user) {
        CustomerEntity customer = customerService.getCustomerByEmail(user.getUsername());
        return cartService.getCart(customer.id());
    }

    @PatchMapping("/cart/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateCartItemQuantity(
            @AuthenticationPrincipal User user,
            @PathVariable("itemId") Long itemId,
            @RequestBody UpdateCartItemBody body) {

        // Get the currently authenticated customer
        CustomerEntity customer = customerService.getCustomerByEmail(user.getUsername());

        // Update the item quantity
        cartService.updateCartItemQuantity(customer.id(), itemId, body.quantity());
    }

    @DeleteMapping("/cart/items/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeCartItem(
            @AuthenticationPrincipal User user,
            @PathVariable("itemId") Long itemId){

        //Get the currently authenticated customer
        CustomerEntity customer = customerService.getCustomerByEmail(user.getUsername());

        // Remove the item from the shopping cart
        cartService.removeCartItem(customer.id(), itemId);
    }

    @PostMapping("/cart")
    public void addToCart(@AuthenticationPrincipal User user, @RequestBody AddToCartBody body) {
        CustomerEntity customer = customerService.getCustomerByEmail(user.getUsername());
        cartService.addMenuItemToCart(customer.id(), body.menuId());
    }


    @PostMapping("/cart/checkout")
    public OrderDto checkout(@AuthenticationPrincipal User user,
                             @RequestHeader("Idempotency-Key")UUID idempotencyKey) {

        // 1.根据当前登录用户的邮箱查询用户信息
        CustomerEntity customer = customerService.getCustomerByEmail(user.getUsername());

        //2. 调用订单服务创建订单， 并返回订单信息
        return orderService.placeOrder(customer.id(), idempotencyKey);
    }
}

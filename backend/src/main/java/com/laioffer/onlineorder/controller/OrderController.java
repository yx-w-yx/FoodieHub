package com.laioffer.onlineorder.controller;

import com.laioffer.onlineorder.entity.CustomerEntity;
import com.laioffer.onlineorder.model.OrderDto;
import com.laioffer.onlineorder.model.OrderResponseDto;
import com.laioffer.onlineorder.service.CustomerService;
import com.laioffer.onlineorder.service.OrderService;
import com.laioffer.onlineorder.model.OrderResponseDto;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final OrderService orderService;
    private final CustomerService customerService;

    public OrderController(OrderService orderService, CustomerService customerService) {
        this.orderService = orderService;
        this.customerService = customerService;
    }

    @GetMapping
    public List<OrderDto> getOrders(@AuthenticationPrincipal User user) {

        CustomerEntity customer = customerService.getCustomerByEmail(user.getUsername());

        return orderService.getOrders(customer.id());
    }

    @GetMapping("/{orderId}")
    public OrderResponseDto getOrderDetails(
            @AuthenticationPrincipal User user,
            @PathVariable("orderId") Long orderId) {

        //获取当前登录用户
        CustomerEntity customer = customerService.getCustomerByEmail(user.getUsername());

        //查询该用户的指定订单详情
        return orderService.getOrderDetails(customer.id(), orderId);
    }
}

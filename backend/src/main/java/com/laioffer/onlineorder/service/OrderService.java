package com.laioffer.onlineorder.service;

import com.laioffer.onlineorder.model.OrderDetailDto;
import com.laioffer.onlineorder.model.OrderResponseDto;
import com.laioffer.onlineorder.repository.CartRepository;
import com.laioffer.onlineorder.repository.OrderItemRepository;
import com.laioffer.onlineorder.repository.MenuItemRepository;
import com.laioffer.onlineorder.repository.OrderRepository;
import com.laioffer.onlineorder.repository.OrderDetailRepository;
import com.laioffer.onlineorder.entity.CartEntity;
import com.laioffer.onlineorder.entity.OrderItemEntity;
import com.laioffer.onlineorder.entity.MenuItemEntity;
import com.laioffer.onlineorder.entity.OrderEntity;
import com.laioffer.onlineorder.entity.OrderDetailEntity;
import com.laioffer.onlineorder.model.OrderDto;
import com.laioffer.onlineorder.model.OrderDetailDto;
import com.laioffer.onlineorder.model.OrderResponseDto;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.time.OffsetDateTime;
import java.util.ArrayList;

@Service
public class OrderService {

    private final CartRepository cartRepository;
    private final OrderItemRepository orderItemRepository;
    private final MenuItemRepository menuItemRepository;
    private final OrderRepository orderRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final CartService cartService;

    public OrderService(
            CartRepository cartRepository,
            OrderItemRepository orderItemRepository,
            MenuItemRepository menuItemRepository,
            OrderRepository orderRepository,
            OrderDetailRepository orderDetailRepository,
            CartService cartService
    ) {
        this.cartRepository = cartRepository;
        this.orderItemRepository = orderItemRepository;
        this.menuItemRepository = menuItemRepository;
        this.orderRepository = orderRepository;
        this.orderDetailRepository = orderDetailRepository;
        this.cartService = cartService;
    }

    @Transactional
    public OrderDto placeOrder(Long customerId) {

        // 1. 根据用户ID查询购物车
        CartEntity cart = cartRepository.getByCustomerId(customerId);

        // 2、检查购物车是否存在
        if (cart == null) {
            throw new IllegalStateException("Cart not found");
        }

        // 3. 根据购物车ID查询所有商品
        List<OrderItemEntity> cartItems = orderItemRepository.getAllByCartId(cart.id());

        // 4.检查购物车是否为空
        if(cartItems.isEmpty()){
            throw new IllegalStateException("Cart is empty");
        }

        // 5. 初始化订单总价
        BigDecimal totalPrice = BigDecimal.ZERO;

        // 6.保存查询到的菜品信息，供后续创建订单明细使用
        Map<Long, MenuItemEntity> menuItemMap = new HashMap<>();

        //7. 遍历购物车中所有商品
        for (OrderItemEntity cartItem : cartItems){

            // 根据菜品ID查询最新的菜品信息
            MenuItemEntity menuItem = menuItemRepository
                    .findById(cartItem.menuItemId())
                    .orElseThrow(() -> new IllegalStateException("Menu item not found"));

            // 保存菜品信息
            menuItemMap.put(menuItem.id(), menuItem);

            //将商品单价转换成BigDecimal
            BigDecimal unitPrice = BigDecimal.valueOf(menuItem.price())
                    .setScale(2, RoundingMode.HALF_UP);

            // 将购买数量转换成BigDecimal
            BigDecimal quantity = BigDecimal.valueOf(cartItem.quantity());

            // 计算当前商品的小计
            BigDecimal subtotal = unitPrice.multiply(quantity);

            // 累加到订单总价中
            totalPrice = totalPrice.add(subtotal);
        }

        // 8. 创建订单对象
        OrderEntity order = new OrderEntity(
                null,
                Math.toIntExact(customerId),
                totalPrice,
                "PLACED",
                OffsetDateTime.now()
        );

        // 9. 将订单保存到数据库
        OrderEntity savedOrder = orderRepository.save(order);

        // 10. 获取数据库自动生成的订单ID
        Long orderId = savedOrder.id();

        // 11. 创建一个List，用来存储订单明细
        List<OrderDetailEntity> orderDetails = new ArrayList<>();

        // 12. 遍历购物车中的所有商品
        for(OrderItemEntity cartItem : cartItems){

            // 从之前创建的Map中获取商品信息
            MenuItemEntity menuItem = menuItemMap.get(cartItem.menuItemId());

            // 将商品单价转换位BigDecimal
            BigDecimal unitPrice = BigDecimal.valueOf(menuItem.price())
                    .setScale(2, RoundingMode.HALF_UP);

            // 创建订单明细对象
            OrderDetailEntity orderDetail = new OrderDetailEntity(
                    null,
                    orderId,
                    Math.toIntExact((menuItem.id())),
                    menuItem.name(),
                    unitPrice,
                    cartItem.quantity()
            );

            // 将当前订单明细加入List
            orderDetails.add(orderDetail);
        }

        // 13.保存所有订单明细
        orderDetailRepository.saveAll(orderDetails);

        // 14. 清空购物车并清除购物车缓存
        cartService.clearCart(customerId);

        // 15. 返回创建成功的订单
        return new OrderDto(savedOrder);
    }

    @Transactional(readOnly = true)
    public List<OrderDto> getOrders(Long customerId) {

        List<OrderEntity> orders = orderRepository
                .findAllByCustomerIdOrderByCreatedAtDesc(Math.toIntExact(customerId));

        return orders.stream().map(OrderDto::new).toList();
    }

    @Transactional(readOnly = true)
    public OrderResponseDto getOrderDetails(Long customerId, Long orderId) {

        // 1.查询订单，并验证顶大你是否属于当前用户
        OrderEntity order = orderRepository
                .findByIdAndCustomerId(orderId, Math.toIntExact(customerId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Order not found"));

        // 2. 查询该订单的所有商品明细
        List<OrderDetailEntity> details = orderDetailRepository.findAllByOrderId(orderId);

        // 3.将Entity转换成DTO
        List<OrderDetailDto> items =details.stream().map(OrderDetailDto::new).toList();

        // 4.组合订单信息和商品明细
        return new OrderResponseDto(order, items);
    }
}

package com.example.orderservice.controller;

import com.example.orderservice.entity.OrderEntity;
import com.example.orderservice.service.OrderService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
@CrossOrigin
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    public OrderEntity create(@RequestBody OrderEntity order) {
        return orderService.create(order);
    }

    @GetMapping("/{id}")
    public OrderEntity getById(@PathVariable Long id) {
        return orderService.findById(id);
    }

    @GetMapping("/user/{userId}")
    public List<OrderEntity> getByUser(@PathVariable Long userId) {
        return orderService.findByUserId(userId);
    }

    @PutMapping("/{id}/status")
    public OrderEntity updateStatus(@PathVariable Long id, @RequestBody Map<String, String> payload) {
        return orderService.updateStatus(id, payload.getOrDefault("status", "PENDING"));
    }
}

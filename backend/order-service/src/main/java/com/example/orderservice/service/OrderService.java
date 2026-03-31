package com.example.orderservice.service;

import com.example.orderservice.client.ProductClient;
import com.example.orderservice.entity.OrderEntity;
import com.example.orderservice.repository.OrderRepository;
import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@Service
public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductClient productClient;

    public OrderService(OrderRepository orderRepository, ProductClient productClient) {
        this.orderRepository = orderRepository;
        this.productClient = productClient;
    }

    public OrderEntity create(OrderEntity order) {
        BigDecimal unitPrice = resolveProductPrice(order.getProductId());
        order.setUnitPrice(unitPrice);
        order.setTotalAmount(unitPrice.multiply(BigDecimal.valueOf(order.getQuantity())));
        order.setStatus("PENDING");
        return orderRepository.save(order);
    }

    private BigDecimal resolveProductPrice(Long productId) {
        try {
            return productClient.getPrice(productId);
        } catch (FeignException.NotFound ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product not found: " + productId, ex);
        } catch (FeignException ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Product service is not available right now. Try again in a few seconds.",
                    ex
            );
        }
    }

    public OrderEntity findById(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found: " + id));
    }

    public List<OrderEntity> findByUserId(Long userId) {
        return orderRepository.findByUserId(userId);
    }

    public OrderEntity updateStatus(Long id, String status) {
        OrderEntity order = findById(id);
        order.setStatus(status);
        return orderRepository.save(order);
    }
}

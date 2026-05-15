package com.example.delivery_gateway.response;

import com.example.delivery_gateway.enums.DeliveryStatus;

import java.time.LocalDateTime;
import java.util.UUID;

public record DeliveryResponse(
        UUID id,
        String trackingNumber,
        String companyName,
        String deliveryAddress,
        DeliveryStatus status,
        LocalDateTime createdAt
) {}


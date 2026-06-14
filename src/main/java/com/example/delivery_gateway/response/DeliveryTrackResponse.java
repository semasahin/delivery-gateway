package com.example.delivery_gateway.response;

import com.example.delivery_gateway.enums.DeliveryStatus;

import java.time.LocalDateTime;

public record DeliveryTrackResponse(
        String trackingNumber,
        DeliveryStatus status,
        LocalDateTime updatedAt
) {
}

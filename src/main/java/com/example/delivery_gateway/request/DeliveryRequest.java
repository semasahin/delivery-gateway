package com.example.delivery_gateway.request;

import jakarta.validation.constraints.NotBlank;

public record DeliveryRequest(
        String requestorInfo,
        String senderWarehouseAddress,
        @NotBlank(message = "{validation.address.required}") String deliveryAddress,
        @NotBlank(message = "{validation.tracking_number.required}") String trackingNumber
) {}

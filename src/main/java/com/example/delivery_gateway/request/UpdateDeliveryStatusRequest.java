package com.example.delivery_gateway.request;

import com.example.delivery_gateway.enums.DeliveryStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateDeliveryStatusRequest(
        @NotNull(message = "{validation.status.required}") DeliveryStatus status
) {}
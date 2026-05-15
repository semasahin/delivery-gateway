package com.example.delivery_gateway.event;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.request.DeliveryRequest;

import java.util.UUID;

public record DeliveryTaskCreatedEvent(
        UUID taskId,
        DeliveryRequest request,
        Company company
) {}
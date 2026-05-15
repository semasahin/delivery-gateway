package com.example.delivery_gateway.response;

import java.util.UUID;

public record CompanyCreatedResponse(
        UUID id,
        String name,
        String apiKey
) {
}
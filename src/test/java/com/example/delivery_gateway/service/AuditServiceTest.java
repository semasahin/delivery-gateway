package com.example.delivery_gateway.service;

import com.example.delivery_gateway.domain.AuditLog;
import com.example.delivery_gateway.repository.AuditLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @InjectMocks
    private AuditService auditService;

    @Test
    void it_should_save_full_audit_log_successfully() {
        // Given
        AuditLog logEntry = AuditLog.builder()
                .id(UUID.randomUUID())
                .method("POST")
                .uri("/deliveries")
                .statusCode(202)
                .requestPayload("{\"name\": \"Test Delivery\"}")
                .responsePayload("")
                .remoteAddress("192.168.1.1")
                .companyName("Trendyol")
                .build();

        // When
        auditService.log(logEntry);

        // Then
        verify(auditLogRepository, times(1)).save(logEntry);
    }
}
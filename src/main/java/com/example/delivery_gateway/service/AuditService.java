package com.example.delivery_gateway.service;

import com.example.delivery_gateway.domain.AuditLog;
import com.example.delivery_gateway.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    @Async
    @Transactional
    public void log(AuditLog log) {
        auditLogRepository.save(log);
    }
}
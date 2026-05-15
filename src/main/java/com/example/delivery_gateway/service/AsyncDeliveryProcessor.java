package com.example.delivery_gateway.service;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.domain.Delivery;
import com.example.delivery_gateway.domain.DeliveryTask;
import com.example.delivery_gateway.enums.TaskStatus;
import com.example.delivery_gateway.repository.DeliveryRepository;
import com.example.delivery_gateway.repository.DeliveryTaskRepository;
import com.example.delivery_gateway.request.DeliveryRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AsyncDeliveryProcessor {

    private final DeliveryRepository deliveryRepository;
    private final DeliveryTaskRepository taskRepository;

    @Transactional
    public void processTask(UUID taskId, DeliveryRequest request, Company company) {
        DeliveryTask task = taskRepository.findById(taskId).orElse(null);
        if (task == null) {
            log.warn("Task not found for async processing: {}", taskId);
            return;
        }

        task.setStatus(TaskStatus.PROCESSING);
        taskRepository.save(task);

        try {
            if (deliveryRepository.existsByTrackingNumber(request.trackingNumber())) {
                log.warn("Duplicate tracking number detected during async processing: {}", request.trackingNumber());
                task.setStatus(TaskStatus.FAILED);
                taskRepository.save(task);
                return;
            }

            Delivery delivery = Delivery.builder()
                    .trackingNumber(request.trackingNumber())
                    .company(company)
                    .requestorInfo(request.requestorInfo())
                    .senderWarehouseAddress(request.senderWarehouseAddress())
                    .deliveryAddress(request.deliveryAddress())
                    .build();

            deliveryRepository.save(delivery);

            task.setStatus(TaskStatus.COMPLETED);
            taskRepository.save(task);

            log.info("Delivery task completed. TaskId: {}, TrackingNumber: {}, Company: {}",
                    taskId, request.trackingNumber(), company.getName());

        } catch (Exception e) {
            log.error("Failed to process delivery task: {}, error: {}", taskId, e.getMessage(), e);
            task.setStatus(TaskStatus.FAILED);
            task.setRetryCount(task.getRetryCount() + 1);
            taskRepository.save(task);
        }
    }
}

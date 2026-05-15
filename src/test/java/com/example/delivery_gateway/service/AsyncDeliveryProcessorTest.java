package com.example.delivery_gateway.service;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.domain.Delivery;
import com.example.delivery_gateway.domain.DeliveryTask;
import com.example.delivery_gateway.enums.TaskStatus;
import com.example.delivery_gateway.repository.DeliveryRepository;
import com.example.delivery_gateway.repository.DeliveryTaskRepository;
import com.example.delivery_gateway.request.DeliveryRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AsyncDeliveryProcessorTest {

    @Mock
    private DeliveryRepository deliveryRepository;

    @Mock
    private DeliveryTaskRepository taskRepository;

    @InjectMocks
    private AsyncDeliveryProcessor asyncDeliveryProcessor;

    private UUID taskId;
    private DeliveryRequest request;
    private Company company;
    private DeliveryTask task;

    @BeforeEach
    void setUp() {
        taskId = UUID.randomUUID();
        request = new DeliveryRequest("John Doe", "Warehouse A", "Istanbul", "TR-100");
        company = Company.builder().name("Test").build();
        task = DeliveryTask.builder().id(taskId).status(TaskStatus.PENDING).retryCount(0).build();
    }

    @Test
    void it_should_process_task_successfully() {
        // Given
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(deliveryRepository.existsByTrackingNumber(request.trackingNumber())).thenReturn(false);

        // When
        asyncDeliveryProcessor.processTask(taskId, request, company);

        // Then
        verify(deliveryRepository, times(1)).save(any(Delivery.class));
        ArgumentCaptor<DeliveryTask> taskCaptor = ArgumentCaptor.forClass(DeliveryTask.class);
        verify(taskRepository, atLeastOnce()).save(taskCaptor.capture());
        assertEquals(TaskStatus.COMPLETED, taskCaptor.getValue().getStatus());
    }

    @Test
    void it_should_fail_when_tracking_number_already_exists() {
        // Given
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(deliveryRepository.existsByTrackingNumber(request.trackingNumber())).thenReturn(true);

        // When
        asyncDeliveryProcessor.processTask(taskId, request, company);

        // Then
        verify(deliveryRepository, never()).save(any(Delivery.class));
        ArgumentCaptor<DeliveryTask> taskCaptor = ArgumentCaptor.forClass(DeliveryTask.class);
        verify(taskRepository, atLeastOnce()).save(taskCaptor.capture());
        assertEquals(TaskStatus.FAILED, taskCaptor.getValue().getStatus());
    }

    @Test
    void it_should_increase_retry_count_on_exception() {
        // Given
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(task));
        when(deliveryRepository.existsByTrackingNumber(request.trackingNumber()))
                .thenThrow(new RuntimeException("DB Connection Error"));

        // When
        asyncDeliveryProcessor.processTask(taskId, request, company);

        // Then
        ArgumentCaptor<DeliveryTask> taskCaptor = ArgumentCaptor.forClass(DeliveryTask.class);
        verify(taskRepository, atLeastOnce()).save(taskCaptor.capture());
        DeliveryTask savedTask = taskCaptor.getValue();
        assertEquals(TaskStatus.FAILED, savedTask.getStatus());
        assertEquals(1, savedTask.getRetryCount());
    }

    @Test
    void it_should_return_when_task_not_found() {
        // Given
        when(taskRepository.findById(taskId)).thenReturn(Optional.empty());

        // When
        asyncDeliveryProcessor.processTask(taskId, request, company);

        // Then
        verify(deliveryRepository, never()).existsByTrackingNumber(any());
        verify(taskRepository, never()).save(any());
    }
}
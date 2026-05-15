package com.example.delivery_gateway.scheduler;

import com.example.delivery_gateway.domain.DeliveryTask;
import com.example.delivery_gateway.repository.DeliveryTaskRepository;
import com.example.delivery_gateway.service.DeliveryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeliveryTaskReconciliationServiceTest {

    @Mock
    private DeliveryTaskRepository taskRepository;

    @Mock
    private DeliveryService deliveryService;

    @InjectMocks
    private DeliveryTaskReconciliationService reconciliationService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(reconciliationService, "staleThresholdMinutes", 2);
        ReflectionTestUtils.setField(reconciliationService, "batchSize", 50);
        ReflectionTestUtils.setField(reconciliationService, "maxRetryCount", 3);
    }

    @Test
    void it_should_do_nothing_when_no_stuck_tasks_found() {
        // Given
        when(taskRepository.findStuckTasksWithLock(any(LocalDateTime.class), anyInt()))
                .thenReturn(Collections.emptyList());

        // When
        reconciliationService.reconcileTasks();

        // Then
        verify(deliveryService, never()).reprocessTask(any());
        verify(taskRepository, times(1)).findStuckTasksWithLock(any(LocalDateTime.class), eq(50));
    }

    @Test
    void it_should_reprocess_stuck_tasks_successfully() {
        // Given
        DeliveryTask task1 = DeliveryTask.builder().id(UUID.randomUUID()).retryCount(0).build();
        DeliveryTask task2 = DeliveryTask.builder().id(UUID.randomUUID()).retryCount(1).build();

        when(taskRepository.findStuckTasksWithLock(any(LocalDateTime.class), eq(50)))
                .thenReturn(List.of(task1, task2));

        // When
        reconciliationService.reconcileTasks();

        // Then
        verify(deliveryService, times(1)).reprocessTask(task1);
        verify(deliveryService, times(1)).reprocessTask(task2);
    }

    @Test
    void it_should_skip_tasks_exceeding_max_retry_count() {
        // Given
        DeliveryTask exceededTask = DeliveryTask.builder().id(UUID.randomUUID()).retryCount(3).build();
        DeliveryTask normalTask = DeliveryTask.builder().id(UUID.randomUUID()).retryCount(0).build();

        when(taskRepository.findStuckTasksWithLock(any(LocalDateTime.class), eq(50)))
                .thenReturn(List.of(exceededTask, normalTask));

        // When
        reconciliationService.reconcileTasks();

        // Then
        verify(deliveryService, never()).reprocessTask(exceededTask);
        verify(deliveryService, times(1)).reprocessTask(normalTask);
    }

    @Test
    void it_should_continue_processing_when_one_task_fails() {
        // Given
        DeliveryTask failingTask = DeliveryTask.builder().id(UUID.randomUUID()).retryCount(0).build();
        DeliveryTask successTask = DeliveryTask.builder().id(UUID.randomUUID()).retryCount(0).build();

        when(taskRepository.findStuckTasksWithLock(any(LocalDateTime.class), eq(50)))
                .thenReturn(List.of(failingTask, successTask));

        doThrow(new RuntimeException("Service Error")).when(deliveryService).reprocessTask(failingTask);

        // When
        reconciliationService.reconcileTasks();

        // Then
        verify(deliveryService, times(1)).reprocessTask(failingTask);
        verify(deliveryService, times(1)).reprocessTask(successTask);
    }
}
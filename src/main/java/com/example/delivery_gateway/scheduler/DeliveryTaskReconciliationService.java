package com.example.delivery_gateway.scheduler;

import com.example.delivery_gateway.domain.DeliveryTask;
import com.example.delivery_gateway.repository.DeliveryTaskRepository;
import com.example.delivery_gateway.service.DeliveryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class DeliveryTaskReconciliationService {

    private final DeliveryTaskRepository taskRepository;
    private final DeliveryService deliveryService;

    @Value("${delivery.reconciliation.stale-threshold-minutes:2}")
    private int staleThresholdMinutes;

    @Value("${delivery.reconciliation.batch-size:50}")
    private int batchSize;

    @Value("${delivery.reconciliation.max-retry-count:3}")
    private int maxRetryCount;

    @Scheduled(fixedDelayString = "${delivery.reconciliation.interval-ms:300000}")
    @Transactional
    public void reconcileTasks() {
        LocalDateTime cutoffTime = LocalDateTime.now().minusMinutes(staleThresholdMinutes);
        List<DeliveryTask> stuckTasks = taskRepository.findStuckTasksWithLock(cutoffTime, batchSize);

        if (stuckTasks.isEmpty()) {
            log.debug("Reconciliation: no stuck tasks found.");
            return;
        }

        log.info("Reconciliation: found {} stuck tasks older than {} minutes.", stuckTasks.size(),
                staleThresholdMinutes);

        for (DeliveryTask task : stuckTasks) {
            if (task.getRetryCount() >= maxRetryCount) {
                log.warn("Task {} has exceeded max retry count ({}). Skipping.", task.getId(), maxRetryCount);
                continue;
            }

            try {
                deliveryService.reprocessTask(task);
            } catch (Exception e) {
                log.error("Reconciliation failed for task: {}", task.getId(), e);
            }
        }
    }
}

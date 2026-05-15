package com.example.delivery_gateway.listener;

import com.example.delivery_gateway.event.DeliveryTaskCreatedEvent;
import com.example.delivery_gateway.service.AsyncDeliveryProcessor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class DeliveryEventListener {

    private final AsyncDeliveryProcessor asyncDeliveryProcessor;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleDeliveryTaskCreated(DeliveryTaskCreatedEvent event) {
        log.info("Handling delivery task created event for TaskId: {}", event.taskId());
        asyncDeliveryProcessor.processTask(event.taskId(), event.request(), event.company());
    }
}
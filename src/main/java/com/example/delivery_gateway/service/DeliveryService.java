package com.example.delivery_gateway.service;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.domain.Delivery;
import com.example.delivery_gateway.domain.DeliveryTask;
import com.example.delivery_gateway.dto.DeliverySearchCriteria;
import com.example.delivery_gateway.enums.DeliveryStatus;
import com.example.delivery_gateway.enums.TaskStatus;
import com.example.delivery_gateway.event.DeliveryTaskCreatedEvent;
import com.example.delivery_gateway.exception.BadRequestException;
import com.example.delivery_gateway.exception.ConflictException;
import com.example.delivery_gateway.exception.EntityNotFoundException;
import com.example.delivery_gateway.exception.UnauthorizedException;
import com.example.delivery_gateway.repository.DeliveryRepository;
import com.example.delivery_gateway.repository.DeliveryTaskRepository;
import com.example.delivery_gateway.request.DeliveryRequest;
import com.example.delivery_gateway.response.DeliveryResponse;
import com.example.delivery_gateway.specification.DeliverySpecification;
import com.example.delivery_gateway.util.MessageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class DeliveryService {

    private final DeliveryRepository deliveryRepository;
    private final DeliveryTaskRepository taskRepository;
    private final AsyncDeliveryProcessor asyncDeliveryProcessor;
    private final ApplicationEventPublisher eventPublisher;
    private final MessageService messageService;
    private final ObjectMapper objectMapper;

    @Transactional
    public void createDelivery(DeliveryRequest request, Company currentCompany) {

        if (deliveryRepository.existsByTrackingNumber(request.trackingNumber())) {
            throw new ConflictException(
                    messageService.getMessage("error.conflict.tracking_number_exists", request.trackingNumber()));
        }

        String rawPayload = serializeRequest(request);

        DeliveryTask task = DeliveryTask.builder()
                .trackingNumber(request.trackingNumber())
                .company(currentCompany)
                .rawPayload(rawPayload)
                .status(TaskStatus.PENDING)
                .build();

        taskRepository.save(task);
        log.info("Delivery task persisted. TaskId: {}, Company: {}", task.getId(), currentCompany.getName());

        eventPublisher.publishEvent(new DeliveryTaskCreatedEvent(task.getId(), request, currentCompany));
    }

    @Transactional
    public void reprocessTask(DeliveryTask task) {
        try {
            DeliveryRequest request = objectMapper.readValue(task.getRawPayload(), DeliveryRequest.class);
            asyncDeliveryProcessor.processTask(task.getId(), request, task.getCompany());
        } catch (Exception e) {
            log.error("Failed to deserialize task payload for reprocessing. TaskId: {}", task.getId(), e);
        }
    }

    @Transactional
    public void updateDeliveryStatus(String trackingNumber, DeliveryStatus newStatus, Company currentCompany) {

        Delivery delivery = deliveryRepository.findByTrackingNumber(trackingNumber)
                .orElseThrow(() -> new EntityNotFoundException(
                        messageService.getMessage("error.not_found.tracking_number", trackingNumber)));

        if (!delivery.getCompany().getId().equals(currentCompany.getId())) {
            throw new UnauthorizedException(messageService.getMessage("error.unauthorized.invalid_key"));
        }

        delivery.setStatus(newStatus);
        deliveryRepository.save(delivery);
        log.info("Delivery status updated. TrackingNumber: {}, NewStatus: {}, Company: {}",
                trackingNumber, newStatus, currentCompany.getName());
    }

    public Page<DeliveryResponse> listDeliveries(DeliverySearchCriteria criteria,
                                                 Pageable pageable,
                                                 Company currentCompany) {

        Specification<Delivery> spec = Specification
                .where(DeliverySpecification.belongsToCompany(currentCompany))
                .and(DeliverySpecification.hasTrackingNumber(criteria.getTrackingNumber()))
                .and(DeliverySpecification.hasDeliveryAddress(criteria.getAddress()))
                .and(DeliverySpecification.createdBetween(criteria.getStartDate(), criteria.getEndDate()));

        return deliveryRepository.findAll(spec, pageable).map(this::mapToResponse);
    }

    private String serializeRequest(DeliveryRequest request) {
        try {
            return objectMapper.writeValueAsString(request);
        } catch (Exception e) {
            throw new BadRequestException(messageService.getMessage("error.bad_request.serialization"));
        }
    }

    private DeliveryResponse mapToResponse(Delivery delivery) {
        return new DeliveryResponse(
                delivery.getId(),
                delivery.getTrackingNumber(),
                delivery.getCompany().getName(),
                delivery.getDeliveryAddress(),
                delivery.getStatus(),
                delivery.getCreatedAt()
        );
    }
}

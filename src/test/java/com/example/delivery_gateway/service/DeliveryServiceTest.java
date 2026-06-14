package com.example.delivery_gateway.service;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.domain.Delivery;
import com.example.delivery_gateway.domain.DeliveryTask;
import com.example.delivery_gateway.dto.DeliverySearchCriteria;
import com.example.delivery_gateway.enums.DeliveryStatus;
import com.example.delivery_gateway.exception.BadRequestException;
import com.example.delivery_gateway.exception.ConflictException;
import com.example.delivery_gateway.exception.EntityNotFoundException;
import com.example.delivery_gateway.exception.UnauthorizedException;
import com.example.delivery_gateway.repository.DeliveryRepository;
import com.example.delivery_gateway.repository.DeliveryTaskRepository;
import com.example.delivery_gateway.request.DeliveryRequest;
import com.example.delivery_gateway.response.DeliveryResponse;
import com.example.delivery_gateway.response.DeliveryTrackResponse;
import com.example.delivery_gateway.util.MessageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeliveryServiceTest {

    @Mock private DeliveryRepository deliveryRepository;
    @Mock private DeliveryTaskRepository taskRepository;
    @Mock private AsyncDeliveryProcessor asyncDeliveryProcessor;
    @Mock private MessageService messageService;
    @Mock private ObjectMapper objectMapper;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private DeliveryService deliveryService;

    private Company mockCompany;
    private DeliveryRequest mockRequest;

    @BeforeEach
    void setUp() {
        mockCompany = Company.builder().id(UUID.randomUUID()).name("Trendyol").build();
        mockRequest = new DeliveryRequest("John Doe", "Warehouse A", "Istanbul", "TR-2026-01");
    }

    @Test
    void createDelivery_it_should_throw_conflict_exception_when_tracking_number_exists() {
        //Given
        when(deliveryRepository.existsByTrackingNumber(anyString())).thenReturn(true);
        when(messageService.getMessage(anyString(), any())).thenReturn("Already exists");

        //When & Then
        assertThrows(ConflictException.class, () ->
                deliveryService.createDelivery(mockRequest, mockCompany)
        );
    }

    @Test
    void createDelivery_it_should_persist_task_and_trigger_async_processor() throws Exception {
        //Given
        when(deliveryRepository.existsByTrackingNumber(anyString())).thenReturn(false);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        //When
        deliveryService.createDelivery(mockRequest, mockCompany);

        //Then
        verify(taskRepository).save(any(DeliveryTask.class));
        verify(eventPublisher).publishEvent(any(com.example.delivery_gateway.event.DeliveryTaskCreatedEvent.class));
    }

    @Test
    void createDelivery_it_should_throw_bad_request_when_serialization_fails() throws Exception {
        //Given
        when(deliveryRepository.existsByTrackingNumber(anyString())).thenReturn(false);
        when(objectMapper.writeValueAsString(any())).thenThrow(new RuntimeException());

        //When & Then
        assertThrows(BadRequestException.class, () ->
                deliveryService.createDelivery(mockRequest, mockCompany)
        );
    }

    @Test
    void reprocessTask_it_should_deserialize_and_trigger_async_processor() throws Exception {
        //Given
        DeliveryTask task = DeliveryTask.builder().id(UUID.randomUUID()).rawPayload("{}").company(mockCompany).build();
        when(objectMapper.readValue(anyString(), eq(DeliveryRequest.class))).thenReturn(mockRequest);

        //When
        deliveryService.reprocessTask(task);

        //Then
        verify(asyncDeliveryProcessor).processTask(eq(task.getId()), eq(mockRequest), eq(mockCompany));
    }

    @Test
    void updateDeliveryStatus_it_should_throw_not_found_when_delivery_is_missing() {
        //Given
        when(deliveryRepository.findByTrackingNumber(anyString())).thenReturn(Optional.empty());
        when(messageService.getMessage(anyString(), any())).thenReturn("Not Found");

        //When & Then
        assertThrows(EntityNotFoundException.class, () ->
                deliveryService.updateDeliveryStatus("TR-01", DeliveryStatus.DELIVERED, mockCompany)
        );
    }

    @Test
    void updateDeliveryStatus_it_should_throw_unauthorized_on_company_mismatch() {
        //Given
        Company anotherCompany = Company.builder().id(UUID.randomUUID()).build();
        Delivery delivery = Delivery.builder().company(anotherCompany).build();
        when(deliveryRepository.findByTrackingNumber(anyString())).thenReturn(Optional.of(delivery));

        //When & Then
        assertThrows(UnauthorizedException.class, () ->
                deliveryService.updateDeliveryStatus("TR-01", DeliveryStatus.DELIVERED, mockCompany)
        );
    }

    @Test
    void updateDeliveryStatus_it_should_update_status_successfully() {
        //Given
        Delivery delivery = Delivery.builder().company(mockCompany).status(DeliveryStatus.IN_TRANSIT).build();
        when(deliveryRepository.findByTrackingNumber(anyString())).thenReturn(Optional.of(delivery));

        //When
        deliveryService.updateDeliveryStatus("TR-01", DeliveryStatus.DELIVERED, mockCompany);

        //Then
        assertEquals(DeliveryStatus.DELIVERED, delivery.getStatus());
        verify(deliveryRepository).save(delivery);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listDeliveries_it_should_return_paged_results_for_current_company() {
        //Given
        Delivery delivery = Delivery.builder().trackingNumber("TR-01").company(mockCompany).build();
        Page<Delivery> page = new PageImpl<>(List.of(delivery));
        when(deliveryRepository.findAll(any(Specification.class), any(PageRequest.class))).thenReturn(page);

        //When
        Page<DeliveryResponse> result = deliveryService.listDeliveries(
                new DeliverySearchCriteria(), PageRequest.of(0, 10), mockCompany);

        //Then
        assertNotNull(result);
        assertEquals(1, result.getContent().size());
        verify(deliveryRepository).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void getDeliveryByTrackingNumber_it_should_return_delivery_if_exists() {
        //Given
        Delivery delivery = Delivery.builder().trackingNumber("TR-01").company(mockCompany).status(DeliveryStatus.IN_TRANSIT).build();
        when(deliveryRepository.findByTrackingNumber("TR-01")).thenReturn(Optional.of(delivery));

        //When
        DeliveryTrackResponse response = deliveryService.getDeliveryByTrackingNumber("TR-01", mockCompany);

        //Then
        assertNotNull(response);
        assertEquals("TR-01", response.trackingNumber());
        assertEquals(DeliveryStatus.IN_TRANSIT, response.status());
    }

    @Test
    void getDeliveryByTrackingNumber_it_should_throw_unauthorized_if_company_mismatches() {
        //Given
        Company otherCompany = Company.builder().id(UUID.randomUUID()).build();
        Delivery delivery = Delivery.builder().trackingNumber("TR-01").company(otherCompany).build();
        when(deliveryRepository.findByTrackingNumber("TR-01")).thenReturn(Optional.of(delivery));
        when(messageService.getMessage(anyString())).thenReturn("Unauthorized");

        //When & Then
        assertThrows(UnauthorizedException.class, () ->
                deliveryService.getDeliveryByTrackingNumber("TR-01", mockCompany)
        );
    }

    @Test
    void getDeliveryByTrackingNumber_it_should_return_processing_if_in_task_queue() {
        //Given
        when(deliveryRepository.findByTrackingNumber("TR-01")).thenReturn(Optional.empty());

        DeliveryTask task = DeliveryTask.builder()
                .trackingNumber("TR-01")
                .company(mockCompany)
                .status(com.example.delivery_gateway.enums.TaskStatus.PENDING)
                .rawPayload("{\"deliveryAddress\":\"Istanbul\"}")
                .build();
        when(taskRepository.findTopByTrackingNumberAndCompanyOrderByCreatedAtDesc("TR-01", mockCompany))
                .thenReturn(Optional.of(task));

        //When
        DeliveryTrackResponse response = deliveryService.getDeliveryByTrackingNumber("TR-01", mockCompany);

        //Then
        assertNotNull(response);
        assertEquals("TR-01", response.trackingNumber());
        assertEquals(DeliveryStatus.PROCESSING, response.status());
    }

    @Test
    void getDeliveryByTrackingNumber_it_should_throw_not_found_if_nowhere() {
        //Given
        when(deliveryRepository.findByTrackingNumber("TR-01")).thenReturn(Optional.empty());
        when(taskRepository.findTopByTrackingNumberAndCompanyOrderByCreatedAtDesc("TR-01", mockCompany))
                .thenReturn(Optional.empty());
        when(messageService.getMessage(anyString(), any())).thenReturn("Not Found");

        //When & Then
        assertThrows(EntityNotFoundException.class, () ->
                deliveryService.getDeliveryByTrackingNumber("TR-01", mockCompany)
        );
    }
}
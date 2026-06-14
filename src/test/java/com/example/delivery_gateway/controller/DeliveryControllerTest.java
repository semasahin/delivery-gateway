package com.example.delivery_gateway.controller;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.dto.DeliverySearchCriteria;
import com.example.delivery_gateway.enums.DeliveryStatus;
import com.example.delivery_gateway.repository.CompanyRepository;
import com.example.delivery_gateway.request.DeliveryRequest;
import com.example.delivery_gateway.request.UpdateDeliveryStatusRequest;
import com.example.delivery_gateway.response.DeliveryResponse;
import com.example.delivery_gateway.response.DeliveryTrackResponse;
import com.example.delivery_gateway.service.AuditService;
import com.example.delivery_gateway.service.DeliveryService;
import com.example.delivery_gateway.util.MessageService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DeliveryController.class)
class DeliveryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private DeliveryService deliveryService;

    @MockBean
    private CompanyRepository companyRepository;

    @MockBean
    private AuditService auditService;

    @MockBean
    private MessageService messageService;

    private final String API_KEY = "company-secret-key";
    private Company mockCompany;

    @BeforeEach
    void setUp() {
        mockCompany = Company.builder()
                .id(UUID.randomUUID())
                .name("Test E-Commerce")
                .apiKey(API_KEY)
                .active(true)
                .build();

        when(companyRepository.findByApiKey(API_KEY)).thenReturn(Optional.of(mockCompany));
    }

    @Test
    void it_should_create_delivery() throws Exception {
        //Given
        DeliveryRequest request = new DeliveryRequest("John Doe", "Warehouse 1", "Istanbul", "TR12345");

        //When
        mockMvc.perform(post("/deliveries")
                        .header("X-API-KEY", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isAccepted());

        //Then
        verify(deliveryService).createDelivery(request, mockCompany);
    }

    @Test
    void it_should_update_delivery_status() throws Exception {
        //Given
        String trackingNumber = "TR12345";
        UpdateDeliveryStatusRequest request = new UpdateDeliveryStatusRequest(DeliveryStatus.DELIVERED);

        //When
        mockMvc.perform(patch("/deliveries/{trackingNumber}/status", trackingNumber)
                        .header("X-API-KEY", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNoContent());

        //Then
        verify(deliveryService).updateDeliveryStatus(trackingNumber, request.status(), mockCompany);
    }

    @Test
    void it_should_list_deliveries() throws Exception {
        //Given
        UUID deliveryId = UUID.randomUUID();
        String trackingNo = "TR-2026-001";
        DeliveryResponse response = new DeliveryResponse(
                deliveryId,
                trackingNo,
                "Test E-Commerce",
                "Kadıköy, İstanbul",
                DeliveryStatus.IN_TRANSIT,
                LocalDateTime.now()
        );
        Page<DeliveryResponse> page = new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1);

        when(deliveryService.listDeliveries(any(DeliverySearchCriteria.class), any(), eq(mockCompany)))
                .thenReturn(page);

        //When & Then
        mockMvc.perform(get("/deliveries")
                        .header("X-API-KEY", API_KEY)
                        .param("page", "0")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(deliveryId.toString()))
                .andExpect(jsonPath("$.content[0].trackingNumber").value(trackingNo))
                .andExpect(jsonPath("$.content[0].companyName").value("Test E-Commerce"))
                .andExpect(jsonPath("$.content[0].status").value("IN_TRANSIT"))
                .andExpect(jsonPath("$.content[0].createdAt").exists())
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(deliveryService).listDeliveries(any(DeliverySearchCriteria.class), any(Pageable.class), eq(mockCompany));
    }

    @Test
    void it_should_return_401_when_api_key_is_invalid() throws Exception {
        // Given
        String wrongKey = "wrong-key";
        when(companyRepository.findByApiKey(wrongKey)).thenReturn(Optional.empty());
        when(messageService.getMessage(anyString())).thenReturn("Invalid API Key");

        // When & Then
        mockMvc.perform(get("/deliveries")
                .header("X-API-KEY", wrongKey))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void it_should_get_delivery_by_tracking_number() throws Exception {
        // Given
        String trackingNumber = "TR123";
        DeliveryTrackResponse response = new DeliveryTrackResponse(
                trackingNumber, DeliveryStatus.PROCESSING, LocalDateTime.now()
        );

        when(deliveryService.getDeliveryByTrackingNumber(trackingNumber, mockCompany)).thenReturn(response);

        // When & Then
        mockMvc.perform(get("/deliveries/{trackingNumber}", trackingNumber)
                .header("X-API-KEY", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trackingNumber").value(trackingNumber))
                .andExpect(jsonPath("$.status").value("PROCESSING"))
                .andExpect(jsonPath("$.updatedAt").exists());
    }
}
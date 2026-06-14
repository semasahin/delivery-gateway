package com.example.delivery_gateway.controller;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.dto.DeliverySearchCriteria;
import com.example.delivery_gateway.request.DeliveryRequest;
import com.example.delivery_gateway.request.UpdateDeliveryStatusRequest;
import com.example.delivery_gateway.response.DeliveryResponse;
import com.example.delivery_gateway.response.DeliveryTrackResponse;
import com.example.delivery_gateway.service.DeliveryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/deliveries")
@RequiredArgsConstructor
public class DeliveryController {

    private final DeliveryService deliveryService;

    @PostMapping
    public ResponseEntity<Void> createDelivery(@Valid @RequestBody DeliveryRequest request,
                                               @RequestAttribute("authenticatedCompany") Company company) {
        deliveryService.createDelivery(request, company);
        return ResponseEntity.accepted().build();
    }

    @PatchMapping("/{trackingNumber}/status")
    public ResponseEntity<Void> updateDeliveryStatus(@PathVariable String trackingNumber,
                                                     @Valid @RequestBody UpdateDeliveryStatusRequest request,
                                                     @RequestAttribute("authenticatedCompany") Company company) {
        deliveryService.updateDeliveryStatus(trackingNumber, request.status(), company);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<Page<DeliveryResponse>> listDeliveries(
            @ModelAttribute DeliverySearchCriteria criteria,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestAttribute("authenticatedCompany") Company company
    ) {
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(deliveryService.listDeliveries(criteria, pageable, company));
    }

    @GetMapping("/{trackingNumber}")
    public ResponseEntity<DeliveryTrackResponse> getDelivery(
            @PathVariable String trackingNumber,
            @RequestAttribute("authenticatedCompany") Company company) {
        return ResponseEntity.ok(deliveryService.getDeliveryByTrackingNumber(trackingNumber, company));
    }
}

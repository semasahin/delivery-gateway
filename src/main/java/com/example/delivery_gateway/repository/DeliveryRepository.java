package com.example.delivery_gateway.repository;

import com.example.delivery_gateway.domain.Delivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface DeliveryRepository extends JpaRepository<Delivery, UUID>, JpaSpecificationExecutor<Delivery> {

    boolean existsByTrackingNumber(String trackingNumber);

    Optional<Delivery> findByTrackingNumber(String trackingNumber);
}

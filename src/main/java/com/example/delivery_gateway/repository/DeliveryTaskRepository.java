package com.example.delivery_gateway.repository;

import com.example.delivery_gateway.domain.Company;
import com.example.delivery_gateway.domain.DeliveryTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DeliveryTaskRepository extends JpaRepository<DeliveryTask, UUID> {

    @Query(value = """
            SELECT * FROM delivery_task
            WHERE status IN ('PENDING', 'FAILED', 'PROCESSING')
              AND updated_at < :cutoffTime
            ORDER BY created_at ASC
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<DeliveryTask> findStuckTasksWithLock(@Param("cutoffTime") LocalDateTime cutoffTime,
                                              @Param("batchSize") int batchSize);

    Optional<DeliveryTask> findTopByTrackingNumberAndCompanyOrderByCreatedAtDesc(String trackingNumber,
                                                                                 Company company);
}
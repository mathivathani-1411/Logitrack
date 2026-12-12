package com.logitrack.repository;
import com.logitrack.model.Shipment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface ShipmentRepository extends JpaRepository<Shipment, Long> {
    Optional<Shipment> findByTrackingNumber(String trackingNumber);
    List<Shipment> findByCustomerId(Long customerId);
    List<Shipment> findByAgentId(Long agentId);
    long countByStatus(String status);
}

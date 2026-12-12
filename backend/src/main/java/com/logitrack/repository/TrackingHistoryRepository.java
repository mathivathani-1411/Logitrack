package com.logitrack.repository;
import com.logitrack.model.TrackingHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface TrackingHistoryRepository extends JpaRepository<TrackingHistory, Long> {
    List<TrackingHistory> findByShipmentIdOrderByUpdatedAtAscIdAsc(Long shipmentId);
}

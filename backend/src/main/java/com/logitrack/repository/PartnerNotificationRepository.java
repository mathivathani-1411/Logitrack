package com.logitrack.repository;

import com.logitrack.model.PartnerNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PartnerNotificationRepository extends JpaRepository<PartnerNotification, Long> {
    List<PartnerNotification> findByPartnerIdOrderByCreatedAtDescIdDesc(Long partnerId);
    long countByPartnerIdAndReadAtIsNull(Long partnerId);
    void deleteByShipmentIdAndPartnerId(Long shipmentId, Long partnerId);
    void deleteByShipmentId(Long shipmentId);
}

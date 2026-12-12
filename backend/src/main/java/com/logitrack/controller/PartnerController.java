package com.logitrack.controller;

import com.logitrack.dto.PasswordChangeRequest;
import com.logitrack.dto.ProfileUpdateRequest;
import com.logitrack.model.*;
import com.logitrack.repository.*;
import com.logitrack.service.PrivateImageStorageService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;

@RestController
@RequestMapping("/api/partner")
@PreAuthorize("hasAnyRole('DELIVERY_AGENT','AGENT')")
public class PartnerController {
    private final ShipmentRepository shipments;
    private final TrackingHistoryRepository history;
    private final UserRepository users;
    private final PartnerNotificationRepository notifications;
    private final DeliveryProofRepository deliveryProofs;
    private final PrivateImageStorageService imageStorage;
    private final PasswordEncoder passwordEncoder;

    public PartnerController(ShipmentRepository shipments, TrackingHistoryRepository history, UserRepository users,
                             PartnerNotificationRepository notifications, DeliveryProofRepository deliveryProofs,
                             PrivateImageStorageService imageStorage,
                             PasswordEncoder passwordEncoder) {
        this.shipments = shipments;
        this.history = history;
        this.users = users;
        this.notifications = notifications;
        this.deliveryProofs = deliveryProofs;
        this.imageStorage = imageStorage;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/history")
    public List<Map<String, Object>> deliveryHistory(Authentication authentication) {
        User partner = currentUser(authentication);
        return shipments.findByAgentId(partner.getId()).stream()
            .filter(shipment -> shipment.getStatus() == ShipmentStatus.DELIVERED
                || shipment.getStatus() == ShipmentStatus.FAILED_DELIVERY)
            .sorted(Comparator.comparing(
                (Shipment shipment) -> shipment.getDeliveredAt() == null ? shipment.getDeliveryFailedAt() : shipment.getDeliveredAt(),
                Comparator.nullsLast(Comparator.reverseOrder())))
            .map(shipment -> {
                DeliveryProof proof = deliveryProofs.findByShipmentId(shipment.getId()).orElse(null);
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", shipment.getId());
                row.put("trackingNumber", shipment.getTrackingNumber());
                row.put("productName", shipment.getProductName());
                row.put("deliveryDate", shipment.getDeliveredAt() == null ? shipment.getDeliveryFailedAt() : shipment.getDeliveredAt());
                row.put("status", shipment.getStatus().canonicalStatus());
                row.put("receiverName", proof == null ? shipment.getReceiverName() : proof.getReceiverName());
                row.put("deliveryFailureReason", shipment.getDeliveryFailureReason());
                return row;
            })
            .toList();
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard(Authentication authentication) {
        User partner = currentUser(authentication);
        List<Shipment> assigned = shipments.findByAgentId(partner.getId());
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("totalAssigned", (long) assigned.size());
        counts.put("pendingPickups", countStatuses(assigned, ShipmentStatus.SHIPMENT_CREATED, ShipmentStatus.ORDER_CREATED));
        counts.put("pickedUp", countStatuses(assigned, ShipmentStatus.PICKED_UP));
        counts.put("inTransit", countStatuses(assigned, ShipmentStatus.IN_TRANSIT));
        counts.put("outForDelivery", countStatuses(assigned, ShipmentStatus.OUT_FOR_DELIVERY));
        counts.put("delivered", countStatuses(assigned, ShipmentStatus.DELIVERED));
        counts.put("failedDeliveries", countStatuses(assigned, ShipmentStatus.FAILED_DELIVERY));

        List<Map<String, Object>> activities = assigned.stream()
            .flatMap(shipment -> history.findByShipmentIdOrderByUpdatedAtAscIdAsc(shipment.getId()).stream())
            .sorted(Comparator.comparing(TrackingHistory::getUpdatedAt).reversed())
            .limit(8)
            .map(this::activityView)
            .toList();
        long finished = counts.get("delivered") + counts.get("failedDeliveries");
        long performance = finished == 0 ? 0 : Math.round((double) counts.get("delivered") * 100 / finished);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("statistics", counts);
        result.put("deliveryPerformance", Map.of(
            "completedDeliveries", counts.get("delivered"),
            "failedDeliveries", counts.get("failedDeliveries"),
            "successRatePercent", performance
        ));
        result.put("unreadNotifications", notifications.countByPartnerIdAndReadAtIsNull(partner.getId()));
        result.put("recentActivities", activities);
        return result;
    }

    @GetMapping("/notifications")
    public List<Map<String, Object>> notifications(Authentication authentication) {
        User partner = currentUser(authentication);
        return notifications.findByPartnerIdOrderByCreatedAtDescIdDesc(partner.getId()).stream()
            .filter(notification -> notification.getShipment() == null
                || notification.getShipment().getAgent() != null
                && notification.getShipment().getAgent().getId().equals(partner.getId()))
            .map(this::notificationView)
            .toList();
    }

    @PutMapping("/notifications/{id}/read")
    @Transactional
    public ResponseEntity<?> markNotificationRead(@PathVariable Long id, Authentication authentication) {
        User partner = currentUser(authentication);
        PartnerNotification notification = notifications.findById(id).orElse(null);
        if (notification == null || !notification.getPartner().getId().equals(partner.getId())) {
            return ResponseEntity.notFound().build();
        }
        notification.markRead();
        return ResponseEntity.ok(notificationView(notification));
    }

    @PutMapping("/notifications/read-all")
    @Transactional
    public ResponseEntity<?> markAllNotificationsRead(Authentication authentication) {
        User partner = currentUser(authentication);
        notifications.findByPartnerIdOrderByCreatedAtDescIdDesc(partner.getId()).stream()
            .filter(notification -> notification.getShipment() == null
                || notification.getShipment().getAgent() != null
                && notification.getShipment().getAgent().getId().equals(partner.getId()))
            .forEach(PartnerNotification::markRead);
        return ResponseEntity.ok(Map.of("message", "Notifications marked as read"));
    }

    @GetMapping("/profile")
    public Map<String, Object> profile(Authentication authentication) {
        return profileView(currentUser(authentication));
    }

    @PutMapping("/profile")
    public ResponseEntity<?> updateProfile(@Valid @RequestBody ProfileUpdateRequest request, Authentication authentication) {
        User partner = currentUser(authentication);
        partner.setName(request.getName().trim());
        partner.setPhone(request.getPhone() == null || request.getPhone().isBlank() ? null : request.getPhone().trim());
        return ResponseEntity.ok(profileView(users.save(partner)));
    }

    @PutMapping("/profile/password")
    public ResponseEntity<?> changePassword(@Valid @RequestBody PasswordChangeRequest request, Authentication authentication) {
        User partner = currentUser(authentication);
        if (!passwordEncoder.matches(request.getCurrentPassword(), partner.getPassword())) {
            return ResponseEntity.badRequest().body(Map.of("message", "Current password is incorrect"));
        }
        partner.setPassword(passwordEncoder.encode(request.getNewPassword()));
        users.save(partner);
        return ResponseEntity.ok(Map.of("message", "Password updated"));
    }

    @PostMapping(value = "/profile/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> updateProfilePhoto(@RequestPart("photo") MultipartFile photo, Authentication authentication) throws IOException {
        User partner = currentUser(authentication);
        PrivateImageStorageService.StoredImage stored = imageStorage.store(photo, "profiles", 2 * 1024 * 1024);
        String oldPath = partner.getProfilePhotoPath();
        partner.setProfilePhotoPath(stored.key());
        partner.setProfilePhotoContentType(stored.contentType());
        User saved;
        try {
            saved = users.save(partner);
        } catch (RuntimeException ex) {
            imageStorage.delete(stored.key());
            throw ex;
        }
        if (oldPath != null) imageStorage.delete(oldPath);
        return ResponseEntity.ok(profileView(saved));
    }

    @GetMapping("/profile/photo")
    public ResponseEntity<?> profilePhoto(Authentication authentication) throws IOException {
        User partner = currentUser(authentication);
        if (partner.getProfilePhotoPath() == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(partner.getProfilePhotoContentType()))
            .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
            .body(imageStorage.read(partner.getProfilePhotoPath()));
    }

    private User currentUser(Authentication authentication) {
        return users.findByEmail(authentication.getName()).orElseThrow();
    }

    private long countStatuses(List<Shipment> assigned, ShipmentStatus... statuses) {
        Set<ShipmentStatus> statusSet = Set.of(statuses);
        return assigned.stream().filter(shipment -> statusSet.contains(shipment.getStatus())).count();
    }

    private Map<String, Object> notificationView(PartnerNotification notification) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", notification.getId());
        result.put("type", notification.getType());
        result.put("title", notification.getTitle());
        result.put("message", notification.getMessage());
        result.put("createdAt", notification.getCreatedAt());
        result.put("read", notification.getReadAt() != null);
        result.put("readAt", notification.getReadAt());
        result.put("shipmentId", notification.getShipment() == null ? null : notification.getShipment().getId());
        result.put("trackingNumber", notification.getShipment() == null ? null : notification.getShipment().getTrackingNumber());
        return result;
    }

    private Map<String, Object> activityView(TrackingHistory event) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", event.getId());
        result.put("status", event.getStatus().canonicalStatus());
        result.put("location", event.getLocation());
        result.put("note", event.getNote());
        result.put("updatedAt", event.getUpdatedAt());
        result.put("trackingNumber", event.getShipment().getTrackingNumber());
        result.put("productName", event.getShipment().getProductName());
        return result;
    }

    private Map<String, Object> profileView(User partner) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", partner.getId());
        result.put("partnerId", partner.getId());
        result.put("name", partner.getName());
        result.put("email", partner.getEmail());
        result.put("phone", partner.getPhone());
        result.put("role", partner.getRole());
        result.put("profilePhotoUrl", partner.getProfilePhotoPath() == null ? null : "/api/partner/profile/photo");
        result.put("createdAt", partner.getCreatedAt());
        return result;
    }
}

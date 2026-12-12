package com.logitrack.controller;

import com.logitrack.dto.StatusRequest;
import com.logitrack.model.Role;
import com.logitrack.model.Shipment;
import com.logitrack.model.ShipmentStatus;
import com.logitrack.model.TrackingHistory;
import com.logitrack.model.User;
import com.logitrack.repository.ShipmentRepository;
import com.logitrack.repository.TrackingHistoryRepository;
import com.logitrack.repository.UserRepository;
import com.logitrack.repository.DeliveryProofRepository;
import com.logitrack.repository.PartnerNotificationRepository;
import com.logitrack.service.PrivateImageStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.http.ResponseEntity;

import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ShipmentControllerTest {
    private ShipmentRepository shipments;
    private UserRepository users;
    private TrackingHistoryRepository history;
    private DeliveryProofRepository deliveryProofs;
    private PartnerNotificationRepository notifications;
    private PrivateImageStorageService imageStorage;
    private ShipmentController controller;
    private Shipment shipment;
    private User assignedAgent;

    @BeforeEach
    void setUp() {
        shipments = mock(ShipmentRepository.class);
        users = mock(UserRepository.class);
        history = mock(TrackingHistoryRepository.class);
        deliveryProofs = mock(DeliveryProofRepository.class);
        notifications = mock(PartnerNotificationRepository.class);
        imageStorage = mock(PrivateImageStorageService.class);
        controller = new ShipmentController(shipments, users, history, deliveryProofs, notifications, imageStorage);

        assignedAgent = user(10L, "agent@logitrack.com");
        shipment = new Shipment();
        shipment.setAgent(assignedAgent);
        when(shipments.findById(1L)).thenReturn(Optional.of(shipment));
        when(shipments.save(shipment)).thenReturn(shipment);
    }

    @Test
    void assignedAgentCanAdvanceAndRecordTheNextStatus() {
        when(users.findByEmail(assignedAgent.getEmail())).thenReturn(Optional.of(assignedAgent));

        ResponseEntity<?> response = controller.updateStatus(
            1L, request(ShipmentStatus.PICKED_UP), authentication(assignedAgent));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(ShipmentStatus.PICKED_UP, shipment.getStatus());
        verify(history).save(any(TrackingHistory.class));
    }

    @Test
    void assignedDeliveryPartnerCanAdvanceShipmentStatus() {
        User partner = user(10L, "partner@logitrack.com", Role.DELIVERY_AGENT);
        shipment.setAgent(partner);
        when(users.findByEmail(partner.getEmail())).thenReturn(Optional.of(partner));
        StatusRequest statusRequest = request(ShipmentStatus.PICKED_UP);
        statusRequest.setLocation(" Chennai Hub ");

        ResponseEntity<?> response = controller.updateStatus(
            1L, statusRequest, authentication(partner));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(ShipmentStatus.PICKED_UP, shipment.getStatus());
        ArgumentCaptor<TrackingHistory> historyCaptor = ArgumentCaptor.forClass(TrackingHistory.class);
        verify(history).save(historyCaptor.capture());
        assertEquals("Chennai Hub", historyCaptor.getValue().getLocation());
    }

    @Test
    void blankLocationIsStoredAsNull() {
        when(users.findByEmail(assignedAgent.getEmail())).thenReturn(Optional.of(assignedAgent));
        StatusRequest statusRequest = request(ShipmentStatus.PICKED_UP);
        statusRequest.setLocation("   ");

        controller.updateStatus(1L, statusRequest, authentication(assignedAgent));

        ArgumentCaptor<TrackingHistory> historyCaptor = ArgumentCaptor.forClass(TrackingHistory.class);
        verify(history).save(historyCaptor.capture());
        assertNull(historyCaptor.getValue().getLocation());
    }

    @Test
    void assignedEndpointLoadsShipmentsForTheAuthenticatedPartner() {
        User partner = user(10L, "partner@logitrack.com", Role.DELIVERY_AGENT);
        when(users.findByEmail(partner.getEmail())).thenReturn(Optional.of(partner));
        when(shipments.findByAgentId(partner.getId())).thenReturn(List.of(shipment));

        var result = controller.assigned(authentication(partner));

        assertEquals(1, result.size());
        verify(shipments).findByAgentId(partner.getId());
    }

    @Test
    void adminCanAssignShipmentToDeliveryPartnerRole() {
        User partner = user(12L, "new-partner@logitrack.com", Role.DELIVERY_AGENT);
        when(users.findById(partner.getId())).thenReturn(Optional.of(partner));

        ResponseEntity<?> response = controller.assign(1L, partner.getId());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(partner, shipment.getAgent());
        verify(history).save(any(TrackingHistory.class));
    }

    @Test
    void agentCannotUpdateAnotherAgentsShipment() {
        User otherAgent = user(11L, "other@logitrack.com");
        when(users.findByEmail(otherAgent.getEmail())).thenReturn(Optional.of(otherAgent));

        ResponseEntity<?> response = controller.updateStatus(
            1L, request(ShipmentStatus.PICKED_UP), authentication(otherAgent));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(shipments, never()).save(any(Shipment.class));
        verify(history, never()).save(any(TrackingHistory.class));
    }

    @Test
    void rejectsSkippingAStatusStage() {
        when(users.findByEmail(assignedAgent.getEmail())).thenReturn(Optional.of(assignedAgent));

        ResponseEntity<?> response = controller.updateStatus(
            1L, request(ShipmentStatus.IN_TRANSIT), authentication(assignedAgent));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(shipments, never()).save(any(Shipment.class));
        verify(history, never()).save(any(TrackingHistory.class));
    }

    @Test
    void deliveryPartnerMustProvideProofInsteadOfDirectlyMarkingDelivered() {
        User partner = user(10L, "partner@logitrack.com", Role.DELIVERY_AGENT);
        shipment.setAgent(partner);
        shipment.setStatus(ShipmentStatus.OUT_FOR_DELIVERY);
        when(users.findByEmail(partner.getEmail())).thenReturn(Optional.of(partner));

        ResponseEntity<?> response = controller.updateStatus(
            1L, request(ShipmentStatus.DELIVERED), authentication(partner));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(shipments, never()).save(any(Shipment.class));
    }

    @Test
    void failedDeliveryRequiresReasonAndStoresItForAdminReview() {
        User partner = user(10L, "partner@logitrack.com", Role.DELIVERY_AGENT);
        shipment.setAgent(partner);
        shipment.setStatus(ShipmentStatus.OUT_FOR_DELIVERY);
        when(users.findByEmail(partner.getEmail())).thenReturn(Optional.of(partner));
        StatusRequest request = request(ShipmentStatus.FAILED_DELIVERY);
        request.setFailureReason(" Receiver unavailable ");

        ResponseEntity<?> response = controller.updateStatus(1L, request, authentication(partner));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(ShipmentStatus.FAILED_DELIVERY, shipment.getStatus());
        assertEquals("Receiver unavailable", shipment.getDeliveryFailureReason());
        ArgumentCaptor<TrackingHistory> historyCaptor = ArgumentCaptor.forClass(TrackingHistory.class);
        verify(history).save(historyCaptor.capture());
        assertEquals("Delivery failed: Receiver unavailable", historyCaptor.getValue().getNote());
    }

    @Test
    void failedDeliveryCannotBeRecordedWithoutAReason() {
        User partner = user(10L, "partner@logitrack.com", Role.DELIVERY_AGENT);
        shipment.setAgent(partner);
        shipment.setStatus(ShipmentStatus.OUT_FOR_DELIVERY);
        when(users.findByEmail(partner.getEmail())).thenReturn(Optional.of(partner));

        ResponseEntity<?> response = controller.updateStatus(
            1L, request(ShipmentStatus.FAILED_DELIVERY), authentication(partner));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(shipments, never()).save(any(Shipment.class));
        verify(history, never()).save(any(TrackingHistory.class));
    }

    @Test
    void partnerCannotReadOrSubmitProofForAnotherPartnersShipment() throws Exception {
        User otherPartner = user(11L, "other-partner@logitrack.com", Role.DELIVERY_AGENT);
        when(users.findByEmail(otherPartner.getEmail())).thenReturn(Optional.of(otherPartner));

        ResponseEntity<?> proof = controller.getDeliveryProof(1L, authentication(otherPartner));
        ResponseEntity<?> activity = controller.activity(1L, authentication(otherPartner));
        ResponseEntity<?> submission = controller.submitDeliveryProof(
            1L, "Receiver", null, null, null, authentication(otherPartner));

        assertEquals(HttpStatus.FORBIDDEN, proof.getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, activity.getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, submission.getStatusCode());
        verify(deliveryProofs, never()).findByShipmentId(any());
        verify(shipments, never()).save(any(Shipment.class));
    }

    private static User user(Long id, String email) {
        return user(id, email, Role.AGENT);
    }

    private static User user(Long id, String email, Role role) {
        User user = new User("Delivery Agent", email, "encoded", "5550000", role);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private static StatusRequest request(ShipmentStatus status) {
        StatusRequest request = new StatusRequest();
        request.setStatus(status);
        return request;
    }

    private static Authentication authentication(User user) {
        return new UsernamePasswordAuthenticationToken(user.getEmail(), "authenticated");
    }
}

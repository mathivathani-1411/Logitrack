package com.logitrack.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "partner_notifications")
public class PartnerNotification {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "partner_id", nullable = false)
    private User partner;

    @ManyToOne
    @JoinColumn(name = "shipment_id")
    private Shipment shipment;

    @Column(nullable = false, length = 48)
    private String type;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    private LocalDateTime readAt;

    public PartnerNotification() {}

    public PartnerNotification(User partner, Shipment shipment, String type, String title, String message) {
        this.partner = partner;
        this.shipment = shipment;
        this.type = type;
        this.title = title;
        this.message = message;
    }

    public Long getId() { return id; }
    public User getPartner() { return partner; }
    public Shipment getShipment() { return shipment; }
    public String getType() { return type; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getReadAt() { return readAt; }
    public void markRead() { if (readAt == null) readAt = LocalDateTime.now(); }
}

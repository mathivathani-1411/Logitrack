package com.logitrack.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "tracking_history")
public class TrackingHistory {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    @JoinColumn(name = "shipment_id")
    private Shipment shipment;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32, columnDefinition = "varchar(32)")
    private ShipmentStatus status;
    private String location;
    @Column(length = 500)
    private String note;
    private LocalDateTime updatedAt = LocalDateTime.now();
    @ManyToOne
    @JoinColumn(name = "updated_by")
    private User updatedBy;

    public TrackingHistory() {}
    public TrackingHistory(Shipment shipment, ShipmentStatus status, String location, String note, User updatedBy) {
        this.shipment = shipment; this.status = status; this.location = location; this.note = note; this.updatedBy = updatedBy;
    }
    public Long getId() { return id; }
    public Shipment getShipment() { return shipment; }
    public ShipmentStatus getStatus() { return status; }
    public String getLocation() { return location; }
    public String getNote() { return note; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public User getUpdatedBy() { return updatedBy; }
}

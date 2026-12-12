package com.logitrack.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "delivery_proofs")
public class DeliveryProof {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "shipment_id", nullable = false, unique = true)
    private Shipment shipment;

    @Column(nullable = false)
    private String receiverName;

    @Column(nullable = false)
    private String signaturePath;

    @Column(nullable = false, length = 64)
    private String signatureContentType;

    @Column(nullable = false)
    private String photoPath;

    @Column(nullable = false, length = 64)
    private String photoContentType;

    @Column(length = 500)
    private String remarks;

    @Column(nullable = false)
    private LocalDateTime deliveredAt;

    @ManyToOne(optional = false)
    @JoinColumn(name = "submitted_by", nullable = false)
    private User submittedBy;

    public DeliveryProof() {}

    public DeliveryProof(Shipment shipment, String receiverName, String signaturePath,
                        String signatureContentType, String photoPath, String photoContentType,
                        String remarks, LocalDateTime deliveredAt, User submittedBy) {
        this.shipment = shipment;
        this.receiverName = receiverName;
        this.signaturePath = signaturePath;
        this.signatureContentType = signatureContentType;
        this.photoPath = photoPath;
        this.photoContentType = photoContentType;
        this.remarks = remarks;
        this.deliveredAt = deliveredAt;
        this.submittedBy = submittedBy;
    }

    public Long getId() { return id; }
    public Shipment getShipment() { return shipment; }
    public String getReceiverName() { return receiverName; }
    public String getSignaturePath() { return signaturePath; }
    public String getSignatureContentType() { return signatureContentType; }
    public String getPhotoPath() { return photoPath; }
    public String getPhotoContentType() { return photoContentType; }
    public String getRemarks() { return remarks; }
    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public User getSubmittedBy() { return submittedBy; }
}

package com.logitrack.model;

public enum ShipmentStatus {
    SHIPMENT_CREATED, PICKED_UP, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERED,
    ORDER_CREATED, FAILED_DELIVERY, RETURNED, CANCELLED;

    public ShipmentStatus next() {
        return switch (this) {
            case SHIPMENT_CREATED, ORDER_CREATED -> PICKED_UP;
            case PICKED_UP -> IN_TRANSIT;
            case IN_TRANSIT -> OUT_FOR_DELIVERY;
            case OUT_FOR_DELIVERY -> DELIVERED;
            default -> null;
        };
    }

    public ShipmentStatus canonicalStatus() {
        return this == ORDER_CREATED ? SHIPMENT_CREATED : this;
    }
}

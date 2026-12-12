package com.logitrack.model;

public enum Role {
    ADMIN, AGENT, DELIVERY_AGENT, CUSTOMER;

    public boolean isDeliveryAgent() {
        return this == AGENT || this == DELIVERY_AGENT;
    }
}

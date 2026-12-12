package com.logitrack.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ShipmentStatusTest {
    @Test
    void advancesOnlyThroughTheShipmentWorkflow() {
        assertEquals(ShipmentStatus.PICKED_UP, ShipmentStatus.SHIPMENT_CREATED.next());
        assertEquals(ShipmentStatus.IN_TRANSIT, ShipmentStatus.PICKED_UP.next());
        assertEquals(ShipmentStatus.OUT_FOR_DELIVERY, ShipmentStatus.IN_TRANSIT.next());
        assertEquals(ShipmentStatus.DELIVERED, ShipmentStatus.OUT_FOR_DELIVERY.next());
        assertNull(ShipmentStatus.DELIVERED.next());
    }

    @Test
    void preservesTheLegacyCreatedStatusForExistingShipments() {
        assertEquals(ShipmentStatus.SHIPMENT_CREATED, ShipmentStatus.ORDER_CREATED.canonicalStatus());
        assertEquals(ShipmentStatus.PICKED_UP, ShipmentStatus.ORDER_CREATED.next());
    }
}

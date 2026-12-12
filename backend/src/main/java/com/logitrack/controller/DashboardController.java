package com.logitrack.controller;

import com.logitrack.model.*;
import com.logitrack.repository.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/dashboard")
@PreAuthorize("hasRole('ADMIN')")
public class DashboardController {
    private final ShipmentRepository shipments;
    private final UserRepository users;
    public DashboardController(ShipmentRepository shipments, UserRepository users) { this.shipments=shipments; this.users=users; }
    @GetMapping("/stats")
    public Map<String,Object> stats() {
        List<Shipment> all=shipments.findAll();
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("totalShipments",all.size());
        result.put("delivered",all.stream().filter(s->s.getStatus()==ShipmentStatus.DELIVERED).count());
        result.put("inTransit",all.stream().filter(s->s.getStatus()==ShipmentStatus.IN_TRANSIT || s.getStatus()==ShipmentStatus.OUT_FOR_DELIVERY).count());
        result.put("pending",all.stream().filter(s->s.getStatus()==ShipmentStatus.SHIPMENT_CREATED || s.getStatus()==ShipmentStatus.ORDER_CREATED || s.getStatus()==ShipmentStatus.PICKED_UP).count());
        result.put("totalAgents",users.findByRoleIn(List.of(Role.AGENT,Role.DELIVERY_AGENT)).size());
        result.put("totalCustomers",users.findByRole(Role.CUSTOMER).size());
        return result;
    }
}

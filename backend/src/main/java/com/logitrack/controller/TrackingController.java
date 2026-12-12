package com.logitrack.controller;

import com.logitrack.repository.*;
import org.springframework.http.*;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/tracking")
public class TrackingController {
    private final ShipmentRepository shipments;
    private final TrackingHistoryRepository history;
    public TrackingController(ShipmentRepository shipments, TrackingHistoryRepository history) { this.shipments=shipments; this.history=history; }

    @GetMapping("/{trackingNumber}")
    public ResponseEntity<?> track(@PathVariable String trackingNumber) {
        var shipment=shipments.findByTrackingNumber(trackingNumber.toUpperCase());
        if(shipment.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message","Tracking number not found"));
        var s=shipment.get();
        var events=history.findByShipmentIdOrderByUpdatedAtAscIdAsc(s.getId()).stream().map(h -> {
            Map<String,Object> e=new LinkedHashMap<>();
            String location=StringUtils.hasText(h.getLocation())?h.getLocation().trim():null;
            e.put("status",h.getStatus().canonicalStatus()); e.put("location",location); e.put("note",h.getNote()); e.put("updatedAt",h.getUpdatedAt());
            return e;
        }).toList();
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("trackingNumber",s.getTrackingNumber()); result.put("productName",s.getProductName());
        result.put("originAddress",s.getOriginAddress()); result.put("destinationAddress",s.getDestinationAddress());
        result.put("receiverName",s.getReceiverName()); result.put("status",s.getStatus().canonicalStatus()); result.put("agentName",s.getAgent()==null?"Not assigned":s.getAgent().getName());
        result.put("createdAt",s.getCreatedAt()); result.put("history",events);
        return ResponseEntity.ok(result);
    }
}

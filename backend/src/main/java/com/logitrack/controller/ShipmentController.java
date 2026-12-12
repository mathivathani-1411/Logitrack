package com.logitrack.controller;

import com.logitrack.dto.*;
import com.logitrack.model.*;
import com.logitrack.repository.*;
import com.logitrack.service.PrivateImageStorageService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/shipments")
public class ShipmentController {
    private final ShipmentRepository shipments;
    private final UserRepository users;
    private final TrackingHistoryRepository history;
    private final DeliveryProofRepository deliveryProofs;
    private final PartnerNotificationRepository notifications;
    private final PrivateImageStorageService imageStorage;
    public ShipmentController(ShipmentRepository shipments, UserRepository users, TrackingHistoryRepository history,
                              DeliveryProofRepository deliveryProofs, PartnerNotificationRepository notifications,
                              PrivateImageStorageService imageStorage) {
        this.shipments=shipments; this.users=users; this.history=history;
        this.deliveryProofs=deliveryProofs; this.notifications=notifications; this.imageStorage=imageStorage;
    }

    @GetMapping
    public List<Map<String,Object>> all(Authentication auth) {
        User user = users.findByEmail(auth.getName()).orElseThrow();
        List<Shipment> list = switch(user.getRole()) {
            case ADMIN -> shipments.findAll();
            case AGENT, DELIVERY_AGENT -> shipments.findByAgentId(user.getId());
            case CUSTOMER -> shipments.findByCustomerId(user.getId());
        };
        return list.stream().map(this::view).toList();
    }

    @GetMapping("/assigned")
    @PreAuthorize("hasRole('DELIVERY_AGENT')")
    public List<Map<String,Object>> assigned(Authentication auth) {
        User agent = users.findByEmail(auth.getName()).orElseThrow();
        return shipments.findByAgentId(agent.getId()).stream().map(this::view).toList();
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> get(@PathVariable Long id, Authentication auth) {
        Shipment s = shipments.findById(id).orElseThrow();
        User user = users.findByEmail(auth.getName()).orElseThrow();
        if (user.getRole()==Role.CUSTOMER && (s.getCustomer()==null || !s.getCustomer().getId().equals(user.getId()))) return ResponseEntity.status(403).body(Map.of("message","Forbidden"));
        if (user.getRole().isDeliveryAgent() && (s.getAgent()==null || !s.getAgent().getId().equals(user.getId()))) return ResponseEntity.status(403).body(Map.of("message","Forbidden"));
        return ResponseEntity.ok(view(s));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> create(@Valid @RequestBody ShipmentRequest req) {
        Shipment s = new Shipment();
        copy(req,s);
        s.setTrackingNumber("LT" + UUID.randomUUID().toString().replace("-","").substring(0,10).toUpperCase());
        if(req.getCustomerId()!=null) {
            User customer=users.findById(req.getCustomerId()).orElseThrow();
            if(customer.getRole()!=Role.CUSTOMER) return ResponseEntity.badRequest().body(Map.of("message","Selected user is not a customer"));
            s.setCustomer(customer);
        }
        Shipment saved=shipments.save(s);
        history.save(new TrackingHistory(saved, saved.getStatus(), saved.getOriginAddress(), "Shipment created", null));
        return ResponseEntity.status(HttpStatus.CREATED).body(view(saved));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String,Object> update(@PathVariable Long id, @Valid @RequestBody ShipmentRequest req) {
        Shipment s=shipments.findById(id).orElseThrow(); copy(req,s);
        if(req.getCustomerId()!=null) s.setCustomer(users.findById(req.getCustomerId()).orElseThrow());
        return view(shipments.save(s));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> delete(@PathVariable Long id) throws IOException {
        Shipment s=shipments.findById(id).orElseThrow();
        DeliveryProof proof=deliveryProofs.findByShipmentId(id).orElse(null);
        history.deleteAll(history.findByShipmentIdOrderByUpdatedAtAscIdAsc(id));
        notifications.deleteByShipmentId(id);
        if(proof!=null) {
            deliveryProofs.delete(proof);
            imageStorage.delete(proof.getSignaturePath());
            imageStorage.delete(proof.getPhotoPath());
        }
        shipments.delete(s);
        return ResponseEntity.ok(Map.of("message","Shipment deleted"));
    }

    @PutMapping("/{id}/assign/{agentId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<?> assign(@PathVariable Long id, @PathVariable Long agentId) {
        Shipment s=shipments.findById(id).orElseThrow();
        User agent=users.findById(agentId).orElseThrow();
        if(!agent.getRole().isDeliveryAgent()) return ResponseEntity.badRequest().body(Map.of("message","User is not a delivery agent"));
        User previousAgent=s.getAgent();
        if(previousAgent!=null && !previousAgent.getId().equals(agent.getId())) {
            notifications.deleteByShipmentIdAndPartnerId(s.getId(),previousAgent.getId());
        }
        s.setAgent(agent);
        s.setAssignedAt(LocalDateTime.now());
        Shipment saved=shipments.save(s);
        history.save(new TrackingHistory(saved,saved.getStatus(),saved.getOriginAddress(),"Delivery agent assigned: "+agent.getName(),null));
        notifications.save(new PartnerNotification(agent,saved,"NEW_ASSIGNMENT","New shipment assigned",
            "Shipment "+saved.getTrackingNumber()+" has been assigned to you."));
        if(saved.getStatus()==ShipmentStatus.SHIPMENT_CREATED || saved.getStatus()==ShipmentStatus.ORDER_CREATED) {
            notifications.save(new PartnerNotification(agent,saved,"PICKUP_REQUEST","Pickup requested",
                "Pickup is required for shipment "+saved.getTrackingNumber()+"."));
        } else if(saved.getStatus()==ShipmentStatus.IN_TRANSIT || saved.getStatus()==ShipmentStatus.OUT_FOR_DELIVERY) {
            notifications.save(new PartnerNotification(agent,saved,"DELIVERY_REMINDER","Delivery reminder",
                "Shipment "+saved.getTrackingNumber()+" needs delivery follow-up."));
        }
        return ResponseEntity.ok(view(saved));
    }

    @PutMapping("/{id}/status")
    @Transactional
    public ResponseEntity<?> updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req, Authentication auth) {
        Shipment s=shipments.findById(id).orElseThrow();
        User actor=users.findByEmail(auth.getName()).orElseThrow();
        if(actor.getRole()==Role.CUSTOMER) return ResponseEntity.status(403).body(Map.of("message","Customers cannot update shipment status"));
        if(actor.getRole().isDeliveryAgent() && (s.getAgent()==null || !s.getAgent().getId().equals(actor.getId()))) return ResponseEntity.status(403).body(Map.of("message","This shipment is not assigned to you"));
        ShipmentStatus nextStatus=s.getStatus().next();
        boolean failedTransition=req.getStatus()==ShipmentStatus.FAILED_DELIVERY && s.getStatus()==ShipmentStatus.OUT_FOR_DELIVERY;
        if(actor.getRole().isDeliveryAgent() && req.getStatus()==ShipmentStatus.DELIVERED) {
            return ResponseEntity.badRequest().body(Map.of("message","Submit proof of delivery to complete this shipment"));
        }
        if(req.getStatus()==ShipmentStatus.FAILED_DELIVERY && !StringUtils.hasText(req.getFailureReason())) {
            return ResponseEntity.badRequest().body(Map.of("message","A delivery failure reason is required"));
        }
        if(req.getStatus()!=nextStatus && !failedTransition) {
            String message=nextStatus==null?"No further status updates are available":"The next status must be "+nextStatus;
            return ResponseEntity.badRequest().body(Map.of("message",message));
        }
        LocalDateTime changedAt=LocalDateTime.now();
        s.setStatus(req.getStatus());
        if(req.getStatus()==ShipmentStatus.PICKED_UP) s.setPickedUpAt(changedAt);
        if(req.getStatus()==ShipmentStatus.DELIVERED) s.setDeliveredAt(changedAt);
        if(failedTransition) {
            s.setDeliveryFailedAt(changedAt);
            s.setDeliveryFailureReason(req.getFailureReason().trim());
        }
        Shipment saved=shipments.save(s);
        String location=StringUtils.hasText(req.getLocation())?req.getLocation().trim():null;
        String note=failedTransition?"Delivery failed: "+req.getFailureReason().trim():req.getNote();
        history.save(new TrackingHistory(saved,req.getStatus(),location,note,actor));
        if(req.getStatus()==ShipmentStatus.IN_TRANSIT || req.getStatus()==ShipmentStatus.OUT_FOR_DELIVERY) {
            notifications.save(new PartnerNotification(saved.getAgent(),saved,"DELIVERY_REMINDER","Delivery reminder",
                "Shipment "+saved.getTrackingNumber()+" is now "+req.getStatus().name().replace('_',' ').toLowerCase()+"."));
        }
        return ResponseEntity.ok(view(saved));
    }

    @PostMapping(value="/{id}/delivery-proof",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('DELIVERY_AGENT','AGENT')")
    @Transactional
    public ResponseEntity<?> submitDeliveryProof(@PathVariable Long id, @RequestParam String receiverName,
            @RequestParam(required=false) String remarks, @RequestPart("signature") MultipartFile signature,
            @RequestPart("photo") MultipartFile photo, Authentication auth) throws IOException {
        Shipment shipment=shipments.findById(id).orElseThrow();
        User actor=users.findByEmail(auth.getName()).orElseThrow();
        if(shipment.getAgent()==null || !shipment.getAgent().getId().equals(actor.getId())) {
            return ResponseEntity.status(403).body(Map.of("message","This shipment is not assigned to you"));
        }
        if(shipment.getStatus()!=ShipmentStatus.OUT_FOR_DELIVERY) {
            return ResponseEntity.badRequest().body(Map.of("message","Shipment must be out for delivery before proof can be submitted"));
        }
        if(!StringUtils.hasText(receiverName) || receiverName.trim().length()>120) {
            return ResponseEntity.badRequest().body(Map.of("message","Receiver name is required and must be 120 characters or fewer"));
        }
        if(deliveryProofs.findByShipmentId(id).isPresent()) {
            return ResponseEntity.badRequest().body(Map.of("message","Proof of delivery has already been submitted"));
        }
        PrivateImageStorageService.StoredImage storedSignature=null;
        PrivateImageStorageService.StoredImage storedPhoto=null;
        try {
            storedSignature=imageStorage.store(signature,"delivery-proofs",1024L*1024);
            storedPhoto=imageStorage.store(photo,"delivery-proofs",5L*1024*1024);
            LocalDateTime deliveredAt=LocalDateTime.now();
            DeliveryProof proof=new DeliveryProof(shipment,receiverName.trim(),storedSignature.key(),storedSignature.contentType(),
                storedPhoto.key(),storedPhoto.contentType(),StringUtils.hasText(remarks)?remarks.trim():null,deliveredAt,actor);
            deliveryProofs.save(proof);
            shipment.setStatus(ShipmentStatus.DELIVERED);
            shipment.setDeliveredAt(deliveredAt);
            shipments.save(shipment);
            history.save(new TrackingHistory(shipment,ShipmentStatus.DELIVERED,null,
                "Delivered to "+receiverName.trim()+(StringUtils.hasText(remarks)?": "+remarks.trim():""),actor));
            return ResponseEntity.ok(Map.of("message","Proof of delivery saved","deliveredAt",deliveredAt));
        } catch(IOException | RuntimeException ex) {
            if(storedSignature!=null) imageStorage.delete(storedSignature.key());
            if(storedPhoto!=null) imageStorage.delete(storedPhoto.key());
            throw ex;
        }
    }

    @GetMapping("/{id}/delivery-proof")
    public ResponseEntity<?> getDeliveryProof(@PathVariable Long id, Authentication auth) {
        Shipment shipment=shipments.findById(id).orElseThrow();
        User actor=users.findByEmail(auth.getName()).orElseThrow();
        if(!canAccessShipment(actor,shipment)) return ResponseEntity.status(403).body(Map.of("message","Forbidden"));
        return deliveryProofs.findByShipmentId(id).<ResponseEntity<?>>map(proof -> {
            Map<String,Object> result=new LinkedHashMap<>();
            result.put("receiverName",proof.getReceiverName()); result.put("remarks",proof.getRemarks());
            result.put("deliveredAt",proof.getDeliveredAt()); result.put("signatureUrl","/api/shipments/"+id+"/delivery-proof/signature");
            result.put("photoUrl","/api/shipments/"+id+"/delivery-proof/photo");
            return ResponseEntity.ok(result);
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/delivery-proof/{kind}")
    public ResponseEntity<?> getDeliveryProofImage(@PathVariable Long id,@PathVariable String kind,Authentication auth) throws IOException {
        Shipment shipment=shipments.findById(id).orElseThrow();
        User actor=users.findByEmail(auth.getName()).orElseThrow();
        if(!canAccessShipment(actor,shipment)) return ResponseEntity.status(403).build();
        DeliveryProof proof=deliveryProofs.findByShipmentId(id).orElse(null);
        if(proof==null) return ResponseEntity.notFound().build();
        String key;
        String contentType;
        if("signature".equals(kind)) { key=proof.getSignaturePath(); contentType=proof.getSignatureContentType(); }
        else if("photo".equals(kind)) { key=proof.getPhotoPath(); contentType=proof.getPhotoContentType(); }
        else return ResponseEntity.badRequest().build();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(contentType))
            .header(HttpHeaders.CONTENT_DISPOSITION,"inline")
            .header("X-Content-Type-Options","nosniff")
            .header(HttpHeaders.CACHE_CONTROL,"private, no-store")
            .body(imageStorage.read(key));
    }

    @GetMapping("/{id}/activity")
    public ResponseEntity<?> activity(@PathVariable Long id,Authentication auth) {
        Shipment shipment=shipments.findById(id).orElseThrow();
        User actor=users.findByEmail(auth.getName()).orElseThrow();
        if(!canAccessShipment(actor,shipment)) return ResponseEntity.status(403).body(Map.of("message","Forbidden"));
        return ResponseEntity.ok(history.findByShipmentIdOrderByUpdatedAtAscIdAsc(id).stream().map(event -> {
            Map<String,Object> entry=new LinkedHashMap<>();
            entry.put("status",event.getStatus().canonicalStatus()); entry.put("location",event.getLocation());
            entry.put("note",event.getNote()); entry.put("updatedAt",event.getUpdatedAt());
            entry.put("updatedBy",event.getUpdatedBy()==null?"System":event.getUpdatedBy().getName());
            return entry;
        }).toList());
    }

    private void copy(ShipmentRequest r, Shipment s) {
        s.setProductName(r.getProductName()); s.setSenderName(r.getSenderName()); s.setSenderPhone(r.getSenderPhone());
        s.setReceiverName(r.getReceiverName()); s.setReceiverPhone(r.getReceiverPhone());
        s.setOriginAddress(r.getOriginAddress()); s.setDestinationAddress(r.getDestinationAddress());
    }
    private Map<String,Object> view(Shipment s) {
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("id",s.getId()); m.put("trackingNumber",s.getTrackingNumber()); m.put("productName",s.getProductName());
        m.put("senderName",s.getSenderName()); m.put("senderPhone",s.getSenderPhone()); m.put("receiverName",s.getReceiverName());
        m.put("receiverPhone",s.getReceiverPhone()); m.put("originAddress",s.getOriginAddress()); m.put("destinationAddress",s.getDestinationAddress());
        m.put("status",s.getStatus().canonicalStatus()); m.put("customerId",s.getCustomer()==null?null:s.getCustomer().getId());
        m.put("customerName",s.getCustomer()==null?"":s.getCustomer().getName()); m.put("agentId",s.getAgent()==null?null:s.getAgent().getId());
        m.put("agentName",s.getAgent()==null?"Not assigned":s.getAgent().getName()); m.put("createdAt",s.getCreatedAt());
        m.put("assignedAt",s.getAssignedAt()); m.put("pickedUpAt",s.getPickedUpAt());
        m.put("deliveredAt",s.getDeliveredAt()); m.put("deliveryFailedAt",s.getDeliveryFailedAt());
        m.put("deliveryFailureReason",s.getDeliveryFailureReason());
        return m;
    }

    private boolean canAccessShipment(User user,Shipment shipment) {
        if(user.getRole()==Role.ADMIN) return true;
        return user.getRole().isDeliveryAgent() && shipment.getAgent()!=null && shipment.getAgent().getId().equals(user.getId());
    }
}

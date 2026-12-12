package com.logitrack.controller;

import com.logitrack.dto.RegisterRequest;
import com.logitrack.dto.AnnouncementRequest;
import com.logitrack.model.*;
import com.logitrack.repository.UserRepository;
import com.logitrack.repository.PartnerNotificationRepository;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final PartnerNotificationRepository notifications;
    public AdminController(UserRepository users, PasswordEncoder encoder, PartnerNotificationRepository notifications) {
        this.users=users; this.encoder=encoder; this.notifications=notifications;
    }

    @PostMapping("/agents")
    public ResponseEntity<?> createAgent(@Valid @RequestBody RegisterRequest req) {
        if (users.existsByEmail(req.getEmail())) return ResponseEntity.badRequest().body(Map.of("message","Email already registered"));
        User agent = new User(req.getName(), req.getEmail(), encoder.encode(req.getPassword()), req.getPhone(), Role.DELIVERY_AGENT);
        users.save(agent);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message","Delivery partner created","id",agent.getId()));
    }
    @GetMapping("/agents")
    public Object agents() { return users.findByRoleIn(List.of(Role.AGENT,Role.DELIVERY_AGENT)).stream().map(u -> Map.of("id",u.getId(),"name",u.getName(),"email",u.getEmail(),"phone",u.getPhone()==null?"":u.getPhone(),"role",u.getRole().name())).toList(); }
    @GetMapping("/customers")
    public Object customers() { return users.findByRole(Role.CUSTOMER).stream().map(u -> Map.of("id",u.getId(),"name",u.getName(),"email",u.getEmail())).toList(); }

    @PostMapping("/announcements")
    public ResponseEntity<?> announce(@Valid @RequestBody AnnouncementRequest request) {
        List<User> partners=users.findByRoleIn(List.of(Role.AGENT,Role.DELIVERY_AGENT));
        notifications.saveAll(partners.stream()
            .map(partner -> new PartnerNotification(partner,null,"ADMIN_ANNOUNCEMENT",request.getTitle().trim(),request.getMessage().trim()))
            .toList());
        return ResponseEntity.ok(Map.of("message","Announcement sent","recipients",partners.size()));
    }
}

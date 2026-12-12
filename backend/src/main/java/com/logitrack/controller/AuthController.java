package com.logitrack.controller;

import com.logitrack.dto.*;
import com.logitrack.model.*;
import com.logitrack.repository.UserRepository;
import com.logitrack.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AuthenticationManager authManager;
    private final JwtService jwtService;
    public AuthController(UserRepository users, PasswordEncoder encoder, AuthenticationManager authManager, JwtService jwtService) {
        this.users=users; this.encoder=encoder; this.authManager=authManager; this.jwtService=jwtService;
    }
    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest req) {
        if (users.existsByEmail(req.getEmail())) return ResponseEntity.badRequest().body(Map.of("message","Email already registered"));
        User user = new User(req.getName(), req.getEmail(), encoder.encode(req.getPassword()), req.getPhone(), Role.CUSTOMER);
        users.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message","Registration successful. Please login."));
    }
    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody AuthRequest req) {
        Authentication auth = authManager.authenticate(new UsernamePasswordAuthenticationToken(req.getEmail(), req.getPassword()));
        User user = users.findByEmail(req.getEmail()).orElseThrow();
        return ResponseEntity.ok(Map.of(
            "token", jwtService.generateToken(user.getEmail()),
            "role", user.getRole().name(),
            "user", Map.of("id",user.getId(),"name",user.getName(),"email",user.getEmail(),"role",user.getRole().name())
        ));
    }
    @GetMapping("/me")
    public ResponseEntity<?> me(Authentication authentication) {
        User user = users.findByEmail(authentication.getName()).orElseThrow();
        return ResponseEntity.ok(Map.of("id",user.getId(),"name",user.getName(),"email",user.getEmail(),"role",user.getRole().name()));
    }
}

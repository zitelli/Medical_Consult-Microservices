package com.microservice.user;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/seed")
public class SeedController {

    private final UserService service;

    public SeedController(UserService service) { this.service = service; }

    /** Bulk-create users. Skips duplicates by email. Returns created users. */
    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public List<UserResponse> bulkUsers(@Valid @RequestBody UserBulkRequest req) {
        return req.users().stream()
                .filter(u -> {
                    try {
                        service.create(u);
                        return true;
                    } catch (DuplicateEmailException e) {
                        return false;
                    }
                })
                .map(u -> service.findAll().stream()
                        .filter(x -> x.email().equals(u.email()))
                        .findFirst()
                        .orElseThrow())
                .toList();
    }
}
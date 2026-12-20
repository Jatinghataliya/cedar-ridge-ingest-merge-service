package com.cedarridge.contactoutcome.controller;

import com.cedarridge.contactoutcome.dto.ContactOutcomeRequest;
import com.cedarridge.contactoutcome.service.ContactOutcomeService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/outcomes")
public class ContactOutcomeController {
    private final ContactOutcomeService service;
    public ContactOutcomeController(ContactOutcomeService service) { this.service = service; }

    @PostMapping
    public ResponseEntity<?> post(@Valid @RequestBody ContactOutcomeRequest request) {
        String status = service.record(request);
        return ResponseEntity.status("DUPLICATE".equals(status) ? HttpStatus.OK : HttpStatus.CREATED)
            .body(java.util.Map.of("status", status));
    }
}

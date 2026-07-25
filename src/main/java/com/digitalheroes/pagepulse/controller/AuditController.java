package com.digitalheroes.pagepulse.controller;

import com.digitalheroes.pagepulse.dto.AuditReport;
import com.digitalheroes.pagepulse.dto.AuditRequest;
import com.digitalheroes.pagepulse.service.AuditService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*") // demo tool - fine to keep open; note this in README as a decision to revisit for prod
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @PostMapping("/audit")
    public ResponseEntity<AuditReport> audit(@Valid @RequestBody AuditRequest request) {
        AuditReport report = auditService.audit(request.url());
        return ResponseEntity.ok(report);
    }

    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("OK");
    }
}

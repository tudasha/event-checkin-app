package com.event.backend;

import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

/**
 * Cookie-consent log for the public website (see ConsentRecord).
 *
 * POST /api/consent              — public (exempted in AdminAuthInterceptor), stores one decision.
 * GET  /api/consent/{consentId}  — admin token required; returns that visitor's consent history,
 *                                  e.g. when someone quotes their consent ID from the cookie policy page.
 */
@RestController
@RequestMapping("/api/consent")
public class ConsentController {

    @Autowired
    private ConsentRecordRepository repository;

    @PostMapping
    public ResponseEntity<Void> log(@Valid @RequestBody ConsentLogRequest request) {
        ConsentRecord record = new ConsentRecord();
        record.setConsentId(request.getConsentId().toLowerCase());
        record.setReceivedAt(Instant.now());
        record.setConsentTimestamp(request.getConsentTimestamp());
        record.setLastConsentTimestamp(request.getLastConsentTimestamp());
        record.setRevision(request.getRevision());
        record.setPolicyVersion(request.getPolicyVersion());
        record.setAcceptType(request.getAcceptType());
        record.setCategories(String.join(",", request.getCategories()));
        record.setServices(request.getServices() == null ? "" : String.join(",", request.getServices()));
        record.setLanguage(request.getLanguage());
        repository.save(record);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{consentId}")
    public List<ConsentRecord> history(@PathVariable String consentId) {
        return repository.findByConsentIdOrderByReceivedAtAsc(consentId.toLowerCase());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<String> handleValidation(MethodArgumentNotValidException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid consent record");
    }
}

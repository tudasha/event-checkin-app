package com.event.backend;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/**
 * Server-side proof of a cookie-consent decision made on the public website (GDPR art. 7(1):
 * the controller must be able to demonstrate consent). Append-only: every choice or change is
 * a new row, so the history of one visitor's consent (same consentId) can be reconstructed.
 *
 * Deliberately holds NO personal data: consentId is a random UUID generated in the visitor's
 * browser, and no IP address, user agent or name is stored. Rows older than the retention
 * period are deleted by {@link ConsentRetentionJob}.
 */
@Entity
@Table(name = "consent_records", indexes = @Index(name = "idx_consent_records_consent_id", columnList = "consentId"))
@Data
@NoArgsConstructor
public class ConsentRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Random identifier of this browser's consent (from the oml_consent cookie). */
    @Column(nullable = false, length = 36)
    private String consentId;

    /** When the server received this record. */
    @Column(nullable = false)
    private Instant receivedAt;

    /** First consent on this device, as reported by the browser. */
    private Instant consentTimestamp;

    /** This choice (first consent or later change), as reported by the browser. */
    private Instant lastConsentTimestamp;

    /** Version of the cookie list the visitor answered (CONSENT_REVISION on the site). */
    private Integer revision;

    /** Date of the cookie policy text shown, e.g. 2026-12-09. */
    @Column(length = 10)
    private String policyVersion;

    /** all | necessary | custom */
    @Column(length = 10)
    private String acceptType;

    /** Accepted categories, comma-separated, e.g. "necessary,analytics". */
    @Column(length = 100)
    private String categories;

    /** Accepted services, comma-separated, e.g. "youtube,spotify". */
    @Column(length = 200)
    private String services;

    /** Language the banner was shown in (ro | en). */
    @Column(length = 5)
    private String language;
}

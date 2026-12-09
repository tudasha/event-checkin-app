package com.event.backend;

import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/**
 * Body of POST /api/consent, sent by the website's cookie banner. The endpoint is public (no
 * admin token — visitors are anonymous), so every field is strictly validated: only the known
 * category/service names, short lengths, a UUID-shaped id. Anything else is rejected with 400.
 */
@Data
public class ConsentLogRequest {

    @NotBlank
    @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
    private String consentId;

    private Instant consentTimestamp;

    private Instant lastConsentTimestamp;

    @NotNull
    @Min(0)
    @Max(10000)
    private Integer revision;

    @Pattern(regexp = "^\\d{4}-\\d{2}-\\d{2}$")
    private String policyVersion;

    @Pattern(regexp = "^(all|necessary|custom)$")
    private String acceptType;

    @NotNull
    @Size(max = 3)
    private List<@Pattern(regexp = "^(necessary|analytics|marketing)$") String> categories;

    @Size(max = 10)
    private List<@Pattern(regexp = "^(google_ads|youtube|instagram|spotify)$") String> services;

    @Pattern(regexp = "^(ro|en)$")
    private String language;
}

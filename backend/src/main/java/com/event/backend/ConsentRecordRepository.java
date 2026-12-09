package com.event.backend;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface ConsentRecordRepository extends JpaRepository<ConsentRecord, UUID> {

    List<ConsentRecord> findByConsentIdOrderByReceivedAtAsc(String consentId);

    @Modifying
    @Transactional
    @Query("delete from ConsentRecord c where c.receivedAt < :cutoff")
    int deleteOlderThan(Instant cutoff);
}

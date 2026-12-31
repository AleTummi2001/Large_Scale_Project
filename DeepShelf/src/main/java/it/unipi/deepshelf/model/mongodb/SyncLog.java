package it.unipi.deepshelf.model.mongodb;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;

@Document(collection = "sync_log")
@CompoundIndex(name = "idx_pending_coalesce", def = "{'target': 1, 'entityId': 1, 'operation': 1, 'status': 1}")
@CompoundIndex(name = "idx_worker_claim", def = "{'status': 1, 'lockedUntil': 1, 'createdAt': 1}")
public class SyncLog {

    @Id
    private String id;

    private SyncTarget target;
    private String entityId;   // es. username o bookId
    private String operation;  // es. "ADD_TO_SHELF", "UPDATE_RATING", "SHARE_BOOK"

    private SyncStatus status = SyncStatus.PENDING;

    // Dati minimi idempotenti o delta numerici
    private Map<String, Object> payload;

    private int attempts = 0;
    private int maxAttempts = 5;
    private String lastError;

    // Lock per il worker (claim atomico)
    private String lockedBy;
    private Instant lockedUntil;

    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();

    // TTL: 7 giorni (604800 secondi). Finché è null (non completato) il documento non scade.
    @Indexed(name = "idx_processed_ttl", expireAfter = "7d")
    private Instant processedAt;

    public SyncLog() {}

    // Getters & Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public SyncTarget getTarget() { return target; }
    public void setTarget(SyncTarget target) { this.target = target; }

    public String getEntityId() { return entityId; }
    public void setEntityId(String entityId) { this.entityId = entityId; }

    public String getOperation() { return operation; }
    public void setOperation(String operation) { this.operation = operation; }

    public SyncStatus getStatus() { return status; }
    public void setStatus(SyncStatus status) { this.status = status; }

    public Map<String, Object> getPayload() { return payload; }
    public void setPayload(Map<String, Object> payload) { this.payload = payload; }

    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }

    public int getMaxAttempts() { return maxAttempts; }
    public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }

    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }

    public String getLockedBy() { return lockedBy; }
    public void setLockedBy(String lockedBy) { this.lockedBy = lockedBy; }

    public Instant getLockedUntil() { return lockedUntil; }
    public void setLockedUntil(Instant lockedUntil) { this.lockedUntil = lockedUntil; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }

    public Instant getProcessedAt() { return processedAt; }
    public void setProcessedAt(Instant processedAt) { this.processedAt = processedAt; }
}
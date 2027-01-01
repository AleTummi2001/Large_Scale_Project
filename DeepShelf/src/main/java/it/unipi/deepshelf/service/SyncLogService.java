package it.unipi.deepshelf.service;

import it.unipi.deepshelf.model.mongodb.SyncLog;
import it.unipi.deepshelf.model.mongodb.SyncTarget;
import it.unipi.deepshelf.repository.mongodb.SyncLogAtomicRepository;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;

@Service
public class SyncLogService {

    private static final Duration DEFAULT_LOCK_DURATION = Duration.ofMinutes(2);

    private final SyncLogAtomicRepository atomicRepository;

    public SyncLogService(SyncLogAtomicRepository atomicRepository) {
        this.atomicRepository = atomicRepository;
    }

    public SyncLog enqueue(SyncTarget target, String entityId, String operation, Map<String, Object> payload) {
        return atomicRepository.enqueueOrReplacePayload(target, entityId, operation, payload);
    }

    public SyncLog enqueueDelta(SyncTarget target, String entityId, String operation, String deltaField, long delta) {
        return atomicRepository.enqueueDelta(target, entityId, operation, deltaField, delta);
    }

    /** L'evento descrive un passaggio da before ad after: se è ancora in attesa, before resta quello iniziale. */
    public SyncLog enqueueChange(SyncTarget target, String entityId, String operation,
                                 Map<String, Object> before, Map<String, Object> after) {
        return atomicRepository.enqueueChange(target, entityId, operation, before, after);
    }

    public Optional<SyncLog> claimNext(String workerId) {
        return atomicRepository.claimNext(workerId, DEFAULT_LOCK_DURATION);
    }

    public void complete(String logId) {
        atomicRepository.markCompleted(logId);
    }

    public void fail(SyncLog log, Throwable error) {
        String message = error != null && error.getMessage() != null ? error.getMessage() : "Errore sconosciuto";
        atomicRepository.markFailure(log.getId(), message, log.getAttempts(), log.getMaxAttempts());
    }
}
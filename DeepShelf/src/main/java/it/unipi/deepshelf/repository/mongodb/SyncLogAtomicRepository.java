package it.unipi.deepshelf.repository.mongodb;

import it.unipi.deepshelf.model.mongodb.SyncLog;
import it.unipi.deepshelf.model.mongodb.SyncStatus;
import it.unipi.deepshelf.model.mongodb.SyncTarget;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

@Repository
public class SyncLogAtomicRepository {

    private final MongoTemplate mongoTemplate;

    public SyncLogAtomicRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * Accorpa su un documento PENDING esistente (stesso target, entityId, operation)
     * oppure ne crea uno nuovo se è già PROCESSING o assente.
     */
    public SyncLog enqueueOrReplacePayload(SyncTarget target, String entityId, String operation, Map<String, Object> payload) {
        Instant now = Instant.now();
        Query query = new Query(Criteria.where("target").is(target)
                .and("entityId").is(entityId)
                .and("operation").is(operation)
                .and("status").is(SyncStatus.PENDING));

        Update update = new Update()
                .set("payload", payload)
                .set("updatedAt", now)
                .setOnInsert("target", target)
                .setOnInsert("entityId", entityId)
                .setOnInsert("operation", operation)
                .setOnInsert("status", SyncStatus.PENDING)
                .setOnInsert("attempts", 0)
                .setOnInsert("maxAttempts", 5)
                .setOnInsert("createdAt", now);

        return mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().upsert(true).returnNew(true),
                SyncLog.class
        );
    }

    /**
     * Accorpa sommando un delta numerico (es. +1 / -1 per shelfInstance) su un PENDING esistente.
     */
    public SyncLog enqueueDelta(SyncTarget target, String entityId, String operation, String deltaField, long delta) {
        Instant now = Instant.now();
        Query query = new Query(Criteria.where("target").is(target)
                .and("entityId").is(entityId)
                .and("operation").is(operation)
                .and("status").is(SyncStatus.PENDING));

        Update update = new Update()
                .inc("payload." + deltaField, delta)
                .set("updatedAt", now)
                .setOnInsert("target", target)
                .setOnInsert("entityId", entityId)
                .setOnInsert("operation", operation)
                .setOnInsert("status", SyncStatus.PENDING)
                .setOnInsert("attempts", 0)
                .setOnInsert("maxAttempts", 5)
                .setOnInsert("createdAt", now);

        return mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().upsert(true).returnNew(true),
                SyncLog.class
        );
    }

    /**
     * Accorpa due modifiche di seguito: A -> B e poi B -> C diventano A -> C sullo stesso PENDING.
     */
    public SyncLog enqueueChange(SyncTarget target, String entityId, String operation,
                                 Map<String, Object> before, Map<String, Object> after) {
        Instant now = Instant.now();
        Query query = new Query(Criteria.where("target").is(target)
                .and("entityId").is(entityId)
                .and("operation").is(operation)
                .and("status").is(SyncStatus.PENDING));

        Update update = new Update()
                .set("payload.after", after)
                .set("updatedAt", now)
                .setOnInsert("payload.before", before)
                .setOnInsert("target", target)
                .setOnInsert("entityId", entityId)
                .setOnInsert("operation", operation)
                .setOnInsert("status", SyncStatus.PENDING)
                .setOnInsert("attempts", 0)
                .setOnInsert("maxAttempts", 5)
                .setOnInsert("createdAt", now);

        return mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().upsert(true).returnNew(true),
                SyncLog.class
        );
    }

    /**
     * Claim atomico di un task PENDING (o di un PROCESSING con lock scaduto).
     */
    public Optional<SyncLog> claimNext(String workerId, Duration lockDuration) {
        Instant now = Instant.now();
        Instant lockUntil = now.plus(lockDuration);

        Criteria readyPending = Criteria.where("status").is(SyncStatus.PENDING);
        Criteria expiredLock = Criteria.where("status").is(SyncStatus.PROCESSING)
                .and("lockedUntil").lt(now);

        Query query = new Query(new Criteria().orOperator(readyPending, expiredLock))
                .with(Sort.by(Sort.Direction.ASC, "createdAt"));

        Update update = new Update()
                .set("status", SyncStatus.PROCESSING)
                .set("lockedBy", workerId)
                .set("lockedUntil", lockUntil)
                .set("updatedAt", now)
                .inc("attempts", 1);

        SyncLog claimed = mongoTemplate.findAndModify(
                query,
                update,
                FindAndModifyOptions.options().returnNew(true),
                SyncLog.class
        );
        return Optional.ofNullable(claimed);
    }

    public void markCompleted(String id) {
        Instant now = Instant.now();
        Query query = new Query(Criteria.where("_id").is(id));
        Update update = new Update()
                .set("status", SyncStatus.COMPLETED)
                .set("processedAt", now)
                .set("updatedAt", now)
                .unset("lockedBy")
                .unset("lockedUntil")
                .unset("lastError");
        mongoTemplate.updateFirst(query, update, SyncLog.class);
    }

    public void markFailure(String id, String errorMessage, int attempts, int maxAttempts) {
        Instant now = Instant.now();
        SyncStatus nextStatus = attempts >= maxAttempts ? SyncStatus.FAILED : SyncStatus.PENDING;

        Query query = new Query(Criteria.where("_id").is(id));
        Update update = new Update()
                .set("status", nextStatus)
                .set("lastError", errorMessage)
                .set("updatedAt", now)
                .unset("lockedBy")
                .unset("lockedUntil");
        mongoTemplate.updateFirst(query, update, SyncLog.class);
    }
}
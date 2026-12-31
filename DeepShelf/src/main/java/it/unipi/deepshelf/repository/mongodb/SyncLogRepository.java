package it.unipi.deepshelf.repository.mongodb;

import it.unipi.deepshelf.model.mongodb.SyncLog;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface SyncLogRepository extends MongoRepository<SyncLog, String> {
}
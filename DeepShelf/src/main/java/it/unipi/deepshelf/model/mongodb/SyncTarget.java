package it.unipi.deepshelf.model.mongodb;

public enum SyncTarget {
    NEO4J_USER,
    NEO4J_BOOK,
    MONGO_BOOK_RATING,
    MONGO_BOOK_AUTHOR,
    MONGO_USER_VOTES,
    MONGO_SHELF_COUNTERS,
    MONGO_SHELF_COPIES, // es. lastShared su users
    MONGO_ANALYTICS
}

# Infrastruttura `sync_log` e Gestione Errori Comune

> **Stato:** Priorità 1 completata (`BUILD SUCCESS` — 120/120 test passati).  
> **Branch:** `Nicola`

---

## 1. Obiettivo di `sync_log`

La collection MongoDB `sync_log` gestisce la **consistenza eventuale** tra target diversi (MongoDB e Neo4j) senza bloccare le richieste HTTP dell'utente né creare dipendenze circolari tra i service dei membri del team.

Ogni operazione di scrittura che deve propagare un aggiornamento su un secondo target o collezione accoda una voce in `sync_log` tramite `SyncLogService`.

---

## 2. Struttura e Target Supportati (`SyncTarget`)

L'infrastruttura è isolata nei package standard di DeepShelf:

* `it.unipi.deepshelf.model.mongodb` (`SyncLog`, `SyncTarget`, `SyncStatus`)
* `it.unipi.deepshelf.repository.mongodb` (`SyncLogRepository`, `SyncLogAtomicRepository`)
* `it.unipi.deepshelf.service` (`SyncLogService`)

### Target previsti
| Target                 | Chi lo usa     | Scopo                                                          |
|:-----------------------|:---------------|:---------------------------------------------------------------|
| `NEO4J_BOOK`           | Alessandro     | Allineamento modifiche a libri e autori su Neo4j               |
| `MONGO_BOOK_RATING`    | Alessandro     | Aggiornamento rating medio libro su MongoDB                    |
| `MONGO_USER_VOTES`     | Alessandro     | Allineamento voti utente su MongoDB                            |
| `NEO4J_USER`           | Ginevra        | Allineamento dati utente su Neo4j                              |
| `MONGO_SHELF_COPIES`   | Ginevra        | Allineamento campo `lastShared` sul profilo utente             |
| `MONGO_SHELF_COUNTERS` | Nicola / Tutti | Incremento/decremento atomico di `shelfInstance` (`+1` / `-1`) |
| `MONGO_ANALYTICS`      | Nicola / Tutti | Aggiornamento statistiche e aggregazioni periodiche            |

---

## 3. Operazioni principali di `SyncLogService`

* `enqueue(...)`: accoda un nuovo evento generico di sincronizzazione.
* `enqueueDelta(...)`: accoda un delta numerico (es. `+1` / `-1` per `shelfInstance` su `books`, `authors`, `genres`).
* `claimNext(...)`: prende in carico in modo atomico il prossimo task in attesa per il worker asincrono.
* `complete(...)`: marca il task come completato.
* `fail(...)`: registra l'errore per permettere eventuali retry.

---

## 4. Gestione Errori Comune (`ProblemDetail`)

In accordo con il resto del team (Alessandro e Ginevra), **non** è stato introdotto un DTO `ErrorResponse` custom: tutte le API REST restituiscono il formato standard **`org.springframework.http.ProblemDetail`** (`application/problem+json`, RFC 7807), già documentato in Swagger.

### Struttura degli `@RestControllerAdvice`
* **`ApiExceptionHandler`** (errori comuni): gestisce `400`, `404`, `503` e il nuovo `409 Conflict` tramite `ConflictException`.
* **`UserExceptionHandler`** (errori specifici utenti, invariato): gestisce `UsernameTakenException` (`409`) e `InvalidCredentialsException` (`401`).

### Nuova eccezione condivisa: `ConflictException`
File: `src/main/java/it/unipi/deepshelf/service/ConflictException.java`

```code
package it.unipi.deepshelf.service;

public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
```

### Integrazione in `ApiExceptionHandler`
Aggiunto senza modificare nessun handler esistente:

```code
import it.unipi.deepshelf.service.ConflictException;

// ...

@ExceptionHandler(ConflictException.class)
public ProblemDetail handleConflict(ConflictException exception) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
}
```

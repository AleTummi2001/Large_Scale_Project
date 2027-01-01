# Votare un libro (Q24)

1 gennaio 2027. Solo MongoDB: collezioni `users`, `books` e, in caso di errore, `sync_log`.

## Che cosa fa

| Operazione | Indirizzo | Corpo | Risposta |
|---|---|---|---|
| Vota | `POST /api/v1/users/{username}/ratings` | `bookId`, `rating` | 201 |
| Modifica | `PUT /api/v1/users/{username}/ratings/{bookId}` | `rating` | 200 |
| Cancella | `DELETE /api/v1/users/{username}/ratings/{bookId}` | nessuno | 200 |

La risposta contiene il voto dell'utente e i nuovi `rating` (media) e `numRating` del libro. Il voto è un intero da 1 a 10 (scala scelta da Ginevra, vedi `voti-utente.md`).

Errori: 400 per voto non valido, libro già votato o id non valido; 404 per utente, libro o voto non trovato.

## Come funziona

1. Solo per un voto nuovo: si leggono dal libro, per `_id`, titolo e copertina da copiare nel voto.
2. Si scrive nell'array `ratings` dell'utente (`UserRatingService` di Ginevra). Modifica e cancellazione restituiscono il vecchio voto.
3. Si aggiornano `rating` e `numRating` del libro con una sola scrittura, una pipeline di aggregazione.

I voti non si rileggono mai tutti (M3). Non ci sono join né `$lookup`.

Le tre formule del documento di progetto sono scritte come una sola, con due variazioni:

`nuova media = (media · n + variazione somma) / (n + variazione conteggio)`

| Operazione | Variazione somma | Variazione conteggio | Formula del documento |
|---|---|---|---|
| Nuovo voto | nuovo | +1 | `(media · n + nuovo) / (n + 1)` |
| Modifica | nuovo - vecchio | 0 | `media + (nuovo - vecchio) / n` |
| Cancellazione | -vecchio | -1 | `(media · n - vecchio) / (n - 1)` |

- Se il conteggio arriva a 0, media e conteggio tornano a 0.
- `media · n` si arrotonda all'intero: è una somma di voti interi, e così gli errori dei decimali non si accumulano.

## Se la scrittura sul libro non riesce

Il voto resta nell'utente e si registra un evento in `sync_log`: target `MONGO_BOOK_RATING`, operazione `UPDATE_RATING`, `entityId` = id del libro, payload con `sumDelta` e `countDelta`. La risposta non contiene la media.

- Si usa `enqueueDelta`, che somma, e non `enqueue`, che sostituisce: con due voti falliti sullo stesso libro `enqueue` ne perderebbe uno.
- `enqueueDelta` accetta un campo per volta, quindi servono due chiamate. Il conteggio va per primo: se chi esegue gli eventi prende il primo prima che arrivi il secondo, i due applicati in ordine danno lo stesso risultato.
- Chi eseguirà l'evento può chiamare `BookRepository.updateRating(bookId, sumDelta, countDelta)`, mettendo 0 se un campo manca.

## Titolo e copertina copiati nel voto (Q20)

Quando un utente apre un libro (`GET /api/v1/books/{bookId}?username=anna`), titolo e copertina copiati nel suo voto si allineano a quelli del libro. È la modalità «su richiesta» della sezione 6.1: si usa la lettura del libro che si farebbe comunque.

- Una sola scrittura sull'utente, trovato per `username` (indicizzato). La condizione chiede che il voto ci sia e che la copia sia diversa: se è già giusta, non si scrive niente.
- Se il libro non ha più la copertina, il campo si toglie anche dalla copia.
- Cambiano solo le copie di chi apre il libro. Gli altri utenti vedono il titolo vecchio finché non lo aprono.
- Se la scrittura fallisce, la scheda si apre lo stesso e si riprova alla prossima apertura.
- Senza `username` non si aggiorna niente.

Restano fuori la shelf, che non è ancora scritta, e il nodo Book in Neo4j.

## Differenze dal documento di progetto

- **Atomicità (M3, sezione 3).** Ciascuna delle due scritture è atomica, ma non le due insieme: in MongoDB la pipeline vale per un solo documento. Se l'applicazione si spegne tra le due, quel voto non entra nella media.
- **Partenza dal log (6.3).** Si segue Q24, con due scritture dirette, e il log si usa solo se la seconda fallisce.
- **Scala del voto.** Il documento non la indica.

## Limiti

- `sync_log` è nello stesso MongoDB dei libri. Se MongoDB è del tutto irraggiungibile, non si registra neanche l'evento: resta solo l'errore in console con le variazioni da recuperare. Il log aiuta quando fallisce la sola scrittura sul libro.
- Il programma che esegue gli eventi non c'è ancora. Le variazioni non si possono ripetere due volte senza danni, quindi dovrà evitare di applicare due volte lo stesso evento (6.3, «operazioni ripetibili»).
- Con un evento in attesa, cancellare subito l'unico voto di un libro può lasciare una media sbagliata quando l'evento verrà eseguito, perché il conteggio non scende sotto 0.
- Lo username è un parametro: manca il login con token.

## Altra modifica

In `application.properties` un decimale al posto di un intero ora dà errore 400. Prima 7.5 diventava 7 senza avviso. Vale per tutte le API, quindi anche per anno e pagine di un libro.

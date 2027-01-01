# Modificare libri e autori, aggiungere generi (Q31 e Q33)

1 gennaio 2027. MongoDB per i dati, `sync_log` per le copie.

## Che cosa fa

| Query | Indirizzo | Che cosa scrive |
|---|---|---|
| Q31, modifica libro | `PATCH /api/v1/books/{bookId}` | Il libro e, se servono, gli eventi per le copie |
| Q33, modifica autore | `PATCH /api/v1/authors/{authorId}` | L'autore e, se cambia il nome, due eventi |
| Nuovo genere (workload) | `POST /api/v1/genres` | Un documento in `genres` |

- Si indicano solo i campi da cambiare. Per togliere un campo facoltativo: `"remove": ["coverImage"]`. Un campo vuoto dà 400.
- Id e tipo (Books o Comics) non si cambiano. Titolo e nome dell'autore si cambiano ma non si tolgono.
- L'autore del libro si cambia con `authorId` o `unknownAuthor`, come nell'aggiunta. Il nome si legge da `authors`, per `_id`.
- **`genres` è l'elenco completo dopo la modifica**, senza il tipo: così si aggiunge, si toglie o si sostituisce. I generi non indicati si perdono. Cambia solo quel libro.
- Si possono usare solo generi presenti in `genres`. Un genere non si rinomina e non si elimina dall'elenco.
- Se la richiesta non cambia niente, la risposta è 200 e non si scrive niente.
- Si scrivono solo i campi cambiati, con una scrittura atomica: voti, commenti e `shelfInstance` non si toccano. `titleWords` e `authorWords` cambiano insieme a titolo e autore.
- Errori: 400 dati non validi, 404 libro o autore inesistente, 409 genere già presente.

## Gli eventi in sync_log

Un documento per ogni posto da aggiornare (6.2, C3).

| Quando | target | operation | entityId | payload |
|---|---|---|---|---|
| Cambia titolo o copertina | `NEO4J_BOOK` | `UPDATE_BOOK` | libro | vuoto |
| Cambia titolo, copertina, autore o generi | `MONGO_SHELF_COPIES` | `UPDATE_BOOK` | libro | vuoto |
| Cambia autore o generi del libro | `MONGO_SHELF_COUNTERS` | `UPDATE_BOOK` | libro | `before` e `after`, con `authorId` e `genres` |
| Cambia il nome dell'autore | `MONGO_BOOK_AUTHOR` (nuovo) | `UPDATE_AUTHOR` | autore | vuoto |
| Cambia il nome dell'autore | `MONGO_SHELF_COPIES` | `UPDATE_AUTHOR` | autore | vuoto |

Nessun evento per i voti e per la cronologia: si aggiornano quando l'utente apre il libro (6.1).

### Perché quasi sempre basta l'id

Chi esegue l'evento rilegge il dato da MongoDB e copia il valore di quel momento. Se il nome cambia due volte, o se un evento vecchio viene ritentato tardi, la copia riceve comunque il valore più recente. Ripetere l'evento non fa danni.

### Perché l'evento si registra prima e dopo la scrittura

- **Prima** (6.3): se l'applicazione si ferma subito dopo la scrittura del libro, l'evento c'è già.
- **Dopo**: se l'evento è stato eseguito prima che il libro fosse scritto, ha copiato il valore vecchio. La seconda registrazione ne crea uno nuovo. Di solito invece il primo è ancora `PENDING` e si accorpano: resta un solo documento.
- Se la scrittura del libro fallisce, l'evento copia un valore già giusto: nessun danno.

### Perché i contatori hanno before e after

Il vecchio autore o genere perde lo `shelfInstance` del libro, il nuovo lo riceve (sezione 7). Dopo la scrittura autore e generi vecchi non si leggono più, quindi si salvano nell'evento. Se arrivano due modifiche di seguito, `before` resta il primo e `after` diventa l'ultimo: A → B → C diventa A → C. `enqueue` sostituisce tutto il payload e perderebbe A: per questo c'è il metodo `enqueueChange`. Questo evento si registra una volta sola, prima della scrittura, perché non si può ripetere senza danni.

## Indicazioni per chi esegue gli eventi

L'esecutore non c'è ancora: fino ad allora gli eventi restano `PENDING` e le copie vecchie. Il nodo Book si può allineare rilanciando `BookNodesImportApplication`.

- **Evento con payload vuoto:** rileggere il dato dall'`entityId`. Per `NEO4J_BOOK` rileggere anche con `CREATE_BOOK`, ignorando il titolo nel payload: potrebbe essere vecchio.
- **`MONGO_BOOK_AUTHOR`:** leggere il nome da `authors` per `_id`, poi aggiornare `author.fullName` e `authorWords` nei libri con quell'`author.authorId`.
- **Serve un indice su `author.authorId`**, da aggiungere insieme all'esecutore perché oggi nessuna query lo userebbe. Misurato su 98.800 libri con l'autore che ne ha di più (981): senza indice si leggono 98.800 libri (50 ms), con l'indice 981 (1 ms); occupa circa 0,8 MB. L'indice su `author.fullName` non basta: dopo la modifica servirebbero tutti i nomi vecchi.
- **Priorità alta del nome autore (6.1):** `claimNext` prende l'evento più vecchio, senza priorità. Avendo un target tutto suo, l'esecutore può prendere prima `MONGO_BOOK_AUTHOR`, ma serve poter scegliere il target.
- **Contatori:** togliere `shelfInstance` del libro a ciò che è solo in `before`, aggiungerlo a ciò che è solo in `after`. Non applicare due volte lo stesso evento.

## Differenze dal documento di progetto

- **Nodo Book:** in 6.1 è «su richiesta», in Q31 passa dal log. Si segue Q31, come deciso il 1 gennaio.
- **Target nuovo** `MONGO_BOOK_AUTHOR`, non previsto nell'elenco comune.
- **Payload:** in 6.2 contiene le modifiche. Qui contiene solo l'id, tranne che per i contatori (C1: «i soli id e i dati minimi»).

## Limiti

- **Ruolo admin non controllato:** manca il login con token.
- **Maiuscole nei generi:** «solarpunk» e «Solarpunk» sono due generi diversi, e un genere sbagliato non si può togliere dall'applicazione.
- **Scrittura del libro fallita dopo l'evento dei contatori:** l'evento descrive un cambio non avvenuto. L'admin riceve un errore; ripetendo la modifica torna tutto giusto.
- **Due admin sullo stesso libro nello stesso momento:** per ogni campo vale l'ultima scrittura, e i contatori possono restare sbagliati di poco.

## Prove fatte

MongoDB 8.0, Neo4j 2026.11.0 e Redis 7.4, in un ambiente separato dal PC di Alessandro: 149 test automatici passati, e le tre API provate via HTTP sul dataset completo.

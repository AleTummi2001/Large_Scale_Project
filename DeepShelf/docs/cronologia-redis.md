# Cronologia dei libri visti (parte di Q20)

26 dicembre 2026. Redis per la cronologia, MongoDB per la scheda del libro.

## Che cosa fa

| Azione | Indirizzo | Che cosa succede |
|---|---|---|
| Un utente apre un libro | `GET /api/v1/books/{bookId}?username=anna` | Legge la scheda da MongoDB, poi mette il libro in cima alla cronologia in Redis |
| Lettura senza utente | `GET /api/v1/books/{bookId}` | Come prima: solo la scheda, Redis non viene toccato |
| Mostra la cronologia | `GET /api/v1/users/{username}/histbook` | Legge solo Redis: al massimo 20 libri, dall'ultimo aperto |

## Le due chiavi (5.1)

| Chiave | Tipo | Contenuto |
|---|---|---|
| `user:anna:histbook` | ZSET | Id del libro; il punteggio è l'ora della visita in millisecondi |
| `user:anna:histbook:info` | HASH | Per ogni libro, i campi `{bookId}:title` e `{bookId}:cover` |

Se la copertina manca, il campo `cover` non viene scritto. Nessuna delle due chiavi ha una scadenza (R12): il limite è il numero di libri.

## Come si salva una visita

```
WATCH  user:anna:histbook
ZRANGE user:anna:histbook 0 -1          i libri presenti, per sapere quale esce
MULTI
ZADD   user:anna:histbook <ora> <libro>
HSET   user:anna:histbook:info <libro>:title <titolo>
HSET   user:anna:histbook:info <libro>:cover <copertina>
ZREM   user:anna:histbook <libro uscito>            solo se erano già 20
HDEL   user:anna:histbook:info <libro uscito>:title <libro uscito>:cover
EXEC
```

- **`MULTI/EXEC`** esegue i comandi in un solo passo: ZSET e HASH non restano mai con libri diversi.
- **`WATCH`** serve perché bisogna sapere *prima* quale libro esce, per toglierlo anche dall'HASH. Se nel frattempo un'altra visita dello stesso utente cambia la cronologia, `EXEC` non esegue niente e si riprova, fino a 5 volte.
- **Libro già presente:** `ZADD` cambia solo il punteggio, quindi il libro torna in cima senza doppioni.
- **Titolo o copertina modificati dall'admin:** `HSET` li riscrive alla riapertura del libro (R13).

Sono gli strumenti del laboratorio (Redis, parte 1, pagine 15 e 16). Niente Lua (R7).

## Come si legge

`MULTI`, `ZREVRANGE 0 -1`, `HGETALL`, `EXEC`. Titolo e copertina sono già nella cronologia dell'utente, quindi non si cerca nessun libro in MongoDB.

Il documento di progetto parla di «una sola lettura di Redis». Le chiavi sono due, quindi i comandi di lettura sono due, eseguiti in un'unica transazione.

## Scelte non precisate dal documento di progetto

- **`MULTI/EXEC` con `WATCH`**: la sezione 5.5 lasciava aperto il modo di rendere atomica l'operazione.
- **Username come parametro**, finché manca il login. Non si controlla ancora che l'utente esista. Lo username viene portato in minuscolo; vuoto, con spazi, due punti o graffe dà errore 400, perché cambierebbe il nome della chiave.
- **Redis spento:** la scheda del libro si apre lo stesso e quella visita non viene salvata. La lettura della cronologia dà errore 503. Si aspetta Redis al massimo 2 secondi (`application.properties`).
- **Indirizzo per mostrare la cronologia:** la sezione 5.4 la descrive, ma l'elenco delle query non le dà un numero.

## Prove fatte

Redis 7.4.12, in un ambiente separato dal PC di Alessandro.

- 22 libri aperti uno dopo l'altro: restano gli ultimi 20 in entrambe le chiavi.
- Titolo cambiato in MongoDB: la cronologia lo aggiorna alla riapertura.
- Redis spento: scheda aperta normalmente. Redis bloccato: scheda aperta dopo circa 2 secondi.
- 40 aperture nello stesso istante per lo stesso utente: le due chiavi restano allineate, ma 23 visite non sono state salvate, perché hanno esaurito i 5 tentativi. Un utente che clicca un libro per volta non arriva a questo caso.

## Limiti

- **Redis Cluster:** le due chiavi potrebbero finire su nodi diversi, e una transazione lavora su un nodo solo. Con una replica senza cluster il problema non c'è.
- **Eliminazione dell'utente (6.6):** cancellerà le due chiavi. Non è ancora scritta.

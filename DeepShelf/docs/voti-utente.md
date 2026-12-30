# Voti nel documento utente

30 dicembre 2026. Solo la parte che sta nell'utente (array `ratings`). La media del libro (`rating`, `numRating`) e l'endpoint del voto sono del codice di Alessandro:
qui ci sono i metodi che chiamerà.

## Che cosa c'è

`UserRatingService` (service, da chiamare da altri service):

| Metodo | Cosa fa | Cosa restituisce |
|---|---|---|
| `addRating(username, bookId, rating, title, coverImage)` | Aggiunge il voto in fondo all'array `ratings` | niente. 404 se l'utente non esiste, 400 se il libro è già votato |
| `changeRating(username, bookId, newRating)` | Cambia il valore del voto | il **vecchio** voto. 404 se non c'è un voto per quel libro |
| `removeRating(username, bookId)` | Toglie il voto dall'array | il **vecchio** voto. 404 se non c'è un voto per quel libro |

Il vecchio voto serve ad Alessandro per le formule incrementali della media:
- modifica: `media nuova = media + (voto nuovo - vecchio) / n`;
- cancellazione: `media nuova = (media · n - vecchio) / (n - 1)`, e se `n` era 1 media e conteggio tornano a zero.

## Regole

- **Scala: intero da 1 a 10** (decisione di Ginevra, 30/12; il documento di progetto non la definisce). Sta in due costanti, `MIN_RATING` e `MAX_RATING` in `UserRatingService`: se cambia, si cambiano solo quelle.
- Un utente ha al massimo **un voto per libro**. Il controllo è dentro la stessa scrittura (non esiste un «leggi poi scrivi»), quindi due voti dello stesso utente nello stesso momento non si duplicano.
- Il `bookId` deve essere un id valido (24 caratteri esadecimali); si salva come `ObjectId`, come in `books._id`.
- Titolo e copertina sono copie dal libro, per mostrare «i miei voti» e gli «ultimi votati» senza leggere i libri. Li passa chi chiama.
- L'ordine dell'array è l'ordine dei voti nuovi: un voto modificato resta al suo posto, quindi gli «ultimi votati» del profilo seguono l'ordine in cui si è votato per la prima volta.

## Che cosa non c'è (di Alessandro)

- L'aggiornamento della media e di `numRating` nel libro, e la propagazione ad altre copie (per esempio la shelf) tramite `sync_log`.
- L'endpoint che riceve il voto.

I metodi non sono esposti con un indirizzo: si provano con i test (`UserUpdatesTest` su MongoDB vero).

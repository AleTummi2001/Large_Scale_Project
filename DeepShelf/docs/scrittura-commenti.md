# Commentare un libro

1 gennaio 2027. Solo MongoDB: collezioni `users` e `books`.

## Che cosa fa

`POST /api/v1/books/{bookId}/comments` con `username` e `text`. Risponde 201 con il commento creato: `commentId`, `username`, `text`.

Errori: 400 se username o testo mancano o il testo supera i 1000 caratteri; 404 se l'utente o il libro non esiste.

## Come funziona

1. Si controlla che l'utente esista, con l'indice unico su `users.username`.
2. Si aggiunge il commento in fondo all'array `comments` del libro, trovato per `_id`, con un solo `$push`.

- Sono due accessi separati, ciascuno a una sola collezione e con un indice: nessun join né `$lookup`.
- Il `$push` è atomico, perché modifica un solo documento. Due utenti che commentano insieme non si sovrascrivono, e non serve leggere prima il libro.
- Se il `$push` non trova il libro, non scrive nulla e la risposta è 404. Non serve un controllo a parte.
- Il commento va in fondo perché la lettura (Q22) parte dal fondo: il più nuovo appare per primo.
- L'id è un `ObjectId` creato dall'applicazione: è unico in tutto il database, come chiede M8.

## Differenze dal documento di progetto

- **Query in più.** Il documento dice che i lettori commentano i libri, ma tra le query non c'è la scrittura del commento. È stata aggiunta.

## Scelte non precisate dal documento di progetto

- **Massimo 1000 caratteri.** I commenti pesano sul documento del libro, che non può superare 16 MB (G4). Il limite si cambia in `CommentCreateRequest`.
- **Controllo dell'utente.** Senza, si potrebbero salvare commenti di utenti inesistenti.
- **Più commenti dello stesso utente sullo stesso libro.** Sono ammessi, a differenza del voto.
- **Testo e username ripuliti.** Si tolgono gli spazi all'inizio e alla fine; lo username diventa minuscolo, come in `users`.

Non esistono indirizzi per modificare o cancellare un commento: il proprietario non può farlo (M8).

## Limiti

- Lo username è un parametro: manca il login con token, quindi chiunque può scrivere a nome di un altro.
- Se un utente viene eliminato tra il controllo e la scrittura, il suo commento può restare nel libro.

# Aggiungere libri e autori come admin (Q30 e Q32)

28 dicembre 2026. MongoDB per libri e autori, Neo4j per il nodo Book.

## Che cosa fa

| Query | Indirizzo | Obbligatori | Che cosa scrive |
|---|---|---|---|
| Q32, aggiungi autore | `POST /api/v1/authors` | `name` | Un documento in `authors` |
| Q30, aggiungi libro | `POST /api/v1/books` | `title`, `type`, autore | Un documento in `books`, poi il nodo `Book` in Neo4j (id, titolo, copertina) |

La risposta è 201, con il documento creato e l'id assegnato da MongoDB. I dati non validi danno 400 e non viene scritto niente.

## Come si aggiunge un libro

1. Si controlla il tipo: `BOOKS` o `COMICS`. Diventa un'etichetta tra i generi, quindi ogni libro ha almeno un genere (sezione 3).
2. Si legge l'autore da `authors`, per `_id`, e si copiano nel libro solo `authorId` e `fullName` (G9).
3. Si leggono da `genres`, per `_id`, i generi indicati.
4. Si inserisce il libro in MongoDB, con un solo documento e quindi in modo atomico. `titleWords` e `authorWords` sono già compilati: il libro si trova subito con la ricerca.
5. Si crea il nodo in Neo4j con `MERGE`, che si può ripetere senza creare doppioni.

Non ci sono join né `$lookup`. Le letture sono tutte per `_id`. Un dato assente non viene scritto.

## Scelte non precisate dal documento di progetto

- **Neo4j non risponde:** il libro resta in MongoDB, che è la fonte, e la risposta è comunque 201. Il nodo mancante viene segnalato nella console e si registra un evento in `sync_log`: target `NEO4J_BOOK`, operazione `CREATE_BOOK`, `entityId` = id del libro, payload con `bookId`, `title` e, se c'è, `cover` (dal 1 gennaio 2027). Il programma che esegue gli eventi non c'è ancora: fino ad allora il nodo si crea rilanciando `BookNodesImportApplication`. Si aspetta Neo4j al massimo 5 secondi (`application.properties`).
- **Ruolo admin non ancora controllato:** manca il login. Per ora chiunque può chiamare i due indirizzi.
- **Autore indicato con `authorId`**, non con il nome: su `authors` non si fanno ricerche per nome. L'id si trova nella risposta dell'aggiunta dell'autore o nella scheda di un suo libro.
- **Autore non noto:** `"unknownAuthor": true` al posto di `authorId`. Corrisponde al radio button del form (G9). «unknown» non si può aggiungere come autore.
- **Autori con lo stesso nome ammessi:** possono essere due persone diverse, e per accorgersene servirebbe una ricerca per nome. Lo stesso vale per i titoli.
- **Generi solo tra quelli esistenti:** un genere che non c'è in `genres` dà errore 400, così un errore di battitura non crea un genere nuovo e ogni genere ha il suo contatore.
- **`penciler`, `coverArtist`, `editor`, `colourist`, `series`** solo con `COMICS`.
- **Prezzo e pagine a 0:** errore 400. Se il dato manca, il campo non si invia.

## Che cosa manca rispetto al documento di progetto

- **Partenza dal log (6.3).** «Ogni modifica parte dal log»: qui si scrive direttamente, e il log si usa solo se Neo4j non risponde.
- **Controllo del ruolo admin**, che dipende dal login (Q2).

## Prove fatte

MongoDB 8.0 e Neo4j 2026.11.0, in un ambiente separato dal PC di Alessandro.

- 57 test automatici passati.
- Libro aggiunto e trovato subito dalla ricerca per titolo, autore, genere e tipo; nodo presente in Neo4j.
- Neo4j spento: libro salvato subito. Neo4j bloccato: libro salvato, risposta dopo circa 5 secondi.
- Rilancio di `BookNodesImportApplication`: i nodi mancanti vengono creati, senza doppioni.

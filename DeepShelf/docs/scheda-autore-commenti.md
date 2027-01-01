# Scheda del libro, info autore e commenti (Q20-Q22)

26 dicembre 2026. Solo MongoDB.

## Che cosa fa

| Query | Indirizzo | Che cosa legge |
|---|---|---|
| Q20, scheda del libro | `GET /api/v1/books/{bookId}` | Un documento di `books`, per `_id`, senza i commenti |
| Q21, info autore | `GET /api/v1/authors/{authorId}` | Un documento di `authors`, per `_id` |
| Q22, commenti | `GET /api/v1/books/{bookId}/comments?offset=0` | L'array `comments` di un solo libro, per `_id` |

Ogni richiesta interroga una sola collezione, senza join né `$lookup`. La scheda mostra id e nome dell'autore perché sono già dentro il libro. `authors` si legge solo quando l'utente apre la pagina dell'autore.

Ognuna delle tre query legge 1 voce dell'indice `_id` e 1 documento (vedi «Efficienza»). Non servono indici nuovi.

## Efficienza

- **[PC]**: misure di Alessandro sul suo computer, MongoDB 9.0.4. I tempi sono del 1 gennaio 2027.
- **[Prova]**: misure su una copia dello stesso dataset (98.800 libri, 18.307 autori) in un ambiente separato, MongoDB 9.0.4.

Le voci lette e i documenti aperti non dipendono dalla velocità del computer. I tempi sì: vanno confrontati solo all'interno della stessa origine. 1 KB vale qui 1.024 byte.

### Le tre query

«The Hunger Games» con 45 commenti brevi di prova. Il tempo è la media di 200 letture dalla shell, compreso il viaggio della risposta. Il tempo misurato da `explain` sul server è 0 ms, cioè sotto il millisecondo.

| Query | Voci lette | Documenti aperti | Risposta | Tempo [Prova] |
|---|---|---|---|---|
| Q20, scheda | 1 | 1 | 4,3 KB | 1,3 ms |
| Q21, autore | 1 | 1 | 1,8 KB | 1,1 ms |
| Q22, primi 20 commenti | 1 | 1 | 1,5 KB | 1,3 ms |
| Q22, ultimi 5 (`offset` 40) | 1 | 1 | 0,4 KB | 1,2 ms |

L'accesso per `_id` scende lungo l'indice e arriva a un solo documento. Con la formula della lezione, O(log N + K), K vale 1.

### Perché queste scelte convengono

**Commenti separati e presi 20 per volta.** Stesso libro con sempre più commenti da 200 caratteri. Tempo mediano e peso della risposta [Prova]:

| Commenti nel libro | Scheda senza commenti (scelta) | Scheda con tutti i commenti | 20 commenti (scelta) | Tutti i commenti |
|---|---|---|---|---|
| 45 | 0,5 ms, 4,3 KB | 0,6 ms, 16 KB | 0,8 ms, 5,4 KB | 0,5 ms, 12 KB |
| 1.000 | 0,6 ms, 4,3 KB | 2,1 ms, 262 KB | 1,0 ms, 5,4 KB | 2,1 ms, 258 KB |
| 10.000 | 1,3 ms, 4,3 KB | 16 ms, 2.591 KB | 2,4 ms, 5,4 KB | 16 ms, 2.587 KB |

Le stesse letture sul PC [PC]:

| Commenti nel libro | Scheda senza commenti (scelta) | Scheda con tutti i commenti | 20 commenti (scelta) | Ultima pagina | Tutti i commenti |
|---|---|---|---|---|---|
| 45 | 1,0 ms, 4,3 KB | 1,0 ms, 15,8 KB | 0,9 ms, 5,4 KB | 1,0 ms, 1,3 KB | 1,0 ms, 11,5 KB |
| 1.000 | 0,9 ms, 4,3 KB | 2,9 ms, 261,1 KB | 1,1 ms, 5,4 KB | 1,0 ms, 1,3 KB | 2,6 ms, 256,8 KB |
| 10.000 | 3,0 ms, 4,3 KB | 25,6 ms, 2.581,4 KB | 7,5 ms, 5,4 KB | 4,9 ms, 1,3 KB | 23,2 ms, 2.577,1 KB |

Ogni lettura ha usato 1 voce di `_id` e 1 documento. L'autore (Q21) ha richiesto 0,9 ms, con una risposta di 1,8 KB. I tempi [PC] sono mediane di 21 gruppi da 10 letture, dalla shell di Compass: differenze di 0,1 ms non sono significative.

Con pochi commenti i tempi sono quasi uguali. Il vantaggio cresce con i commenti, perché la risposta resta sempre della stessa dimensione: con 10.000 commenti, leggerne 20 sul PC è circa 3 volte più veloce che leggerli tutti, e la risposta è circa 480 volte più piccola.

**Autore letto per `_id`.** Lo stesso autore, cercato per nome, costringerebbe a scorrere tutta la collezione, perché `name` non ha un indice [Prova]:

| Lettura | Documenti aperti | Tempo |
|---|---|---|
| Per `_id` (scelta) | 1 | 0,5 ms |
| Per nome, scartata | 18.307 | 4,4 ms |

**Limite.** Anche per mostrare 20 commenti MongoDB apre l'intero documento del libro: con 10.000 commenti la lettura sale a 2,4 ms [Prova] e 7,5 ms [PC]. Un documento non può superare 16 MB.

### Come rifare la misura dei tempi

Nella shell di Compass o in `mongosh`. Questo script legge soltanto, non modifica nulla.

```js
use deepshelf

function misura(nome, collezione, pipeline) {
  const cursore = (e) => e.stages ? e.stages[0].$cursor : e
  const piano = cursore(db[collezione].explain("executionStats").aggregate(pipeline))
  const stats = piano.executionStats
  const giri = 200
  const inizio = Date.now()
  for (let i = 0; i < giri; i++) db[collezione].aggregate(pipeline).toArray()
  const ms = (Date.now() - inizio) / giri
  const risposta = db[collezione].aggregate(pipeline).toArray()[0]
  print(nome, "| voci", stats.totalKeysExamined, "| documenti", stats.totalDocsExamined,
    "| server", stats.executionTimeMillis, "ms | dalla shell", ms.toFixed(2), "ms | risposta",
    (bsonsize(risposta) / 1024).toFixed(1), "KB", JSON.stringify(piano).includes("COLLSCAN") ? "| COLLSCAN" : "")
}

function misuraTutto(id) {
  const libro = db.books.findOne({ _id: ObjectId(id) })
  const commenti = (salta) => [{ $match: { _id: libro._id } },
    { $project: { comments: { $slice: [{ $reverseArray: "$comments" }, salta, 21] } } }]
  print("MongoDB", db.version(), "|", libro.title, "| commenti:", libro.comments.length)
  misura("Q20 scheda", "books", [{ $match: { _id: libro._id } }, { $project: { comments: 0, titleWords: 0, authorWords: 0 } }])
  misura("Q21 autore", "authors", [{ $match: { _id: libro.author.authorId } }])
  misura("Q22 commenti, offset 0", "books", commenti(0))
  misura("Q22 commenti, offset 40", "books", commenti(40))
}
```

Poi, con l'id di un libro:

```js
misuraTutto("BOOKID")
```

Per la tabella con 45, 1.000 e 10.000 commenti si incolla nella shell `misura-q22.js`, in questa cartella. Lavora su una copia del libro in un database a parte, `deepshelf_misura_q22`, che cancella alla fine.

Le tre query sono scritte come aggregazioni per misurarle allo stesso modo. Nell'applicazione Q20 e Q21 usano `find`, con lo stesso filtro su `_id`.

## Spazio

**Questa fase non occupa spazio in più.** Q20, Q21 e Q22 non aggiungono né campi né indici: usano i documenti dell'importazione e l'indice `_id`, che MongoDB crea comunque.

### Quanto occupa ciò che le query leggono

1 MB vale 1.048.576 byte.

| | `books` [Prova] | `books` [PC] | `authors` [Prova] | `authors` [PC] |
|---|---|---|---|---|
| Documenti | 98.800 | 98.800 | 18.307 | 18.307 |
| Dati non compressi | 107,8 MB | 107,8 MB | 15,4 MB | 15,4 MB |
| Dati sul disco | 52,7 MB | 89,9 MB | 9,4 MB | 9,4 MB |
| Documento medio | 1.144 byte | 1.144 byte | 879 byte | 879 byte |
| Indice `_id`, usato qui | 0,96 MB | 0,96 MB | 0,19 MB | 0,19 MB |
| Tutti gli indici | 12,0 MB | 14,4 MB | 0,30 MB | 0,30 MB |

- I due indici `_id` insieme sono 1,15 MB: stanno facilmente in memoria.
- Il documento più grande è di 16,6 KB in `books` e di 4,4 KB in `authors`, molto sotto il limite di 16 MB.
- Sul PC `books` occupa di più sul disco perché l'aggiornamento di `titleWords` e `authorWords` ha riscritto ogni libro. Lo spazio vecchio resta nel file e MongoDB lo riusa.

### Quanto spazio fanno risparmiare le scelte

- **Autore per `_id`.** Per cercarlo in fretta per nome servirebbe un indice su `authors.name`, che peserebbe 0,35 MB [Prova], più di tutti gli indici attuali di `authors`. Leggendo per `_id` non serve.
- **Risposte più leggere.** La scheda non invia `titleWords` e `authorWords`, che servono solo alla ricerca: in tutto il catalogo sono 11,3 MB [Prova].

### Quanto spazio prenderanno i commenti

Oggi nessun libro del dataset ha commenti. Ognuno aggiunge al documento del libro [Prova]:

| Testo del commento | Byte per commento | Quanti stanno in un libro (16 MB) |
|---|---|---|
| 12 caratteri | circa 76 | circa 221.000 |
| 200 caratteri | circa 264 | circa 63.500 |

I commenti non sono indicizzati, quindi non fanno crescere gli indici. Se si aggiungerà l'indice parziale su `comments.username`, che nel documento di progetto è ancora aperto, questo cambierà.

### Come rifare la misura dello spazio

```js
use deepshelf
db.adminCommand({ fsync: 1 })
for (const c of ["books", "authors"]) {
  const s = db[c].stats()
  const mb = (x) => (x / 1048576).toFixed(2) + " MB"
  print(c, "| documenti", s.count, "| dati", mb(s.size), "| disco", mb(s.storageSize),
    "| medio", s.avgObjSize, "byte | indice _id", mb(s.indexSizes._id_), "| tutti gli indici", mb(s.totalIndexSize))
}
```

## Scelte non precisate dal documento di progetto

- **Commenti separati dalla scheda.** La scheda resta leggera anche se il libro ha molti commenti.
- **20 commenti per volta**, come i libri nella ricerca. `hasMore` dice se mostrare «show more», `offset` quanti commenti saltare.
- **Prima i più recenti.** Il commento non ha una data, ma quelli nuovi si aggiungono in fondo all'array (`$push`). La query gira l'array con `$reverseArray` e ne prende un pezzo con `$slice`, quindi MongoDB invia solo i commenti richiesti.
- **Autore «unknown» senza pagina.** Non ha `authorId`, quindi la scheda mostra solo il nome.
- **Dati assenti.** Non compaiono nella risposta.
- **Id inesistente:** errore 404. **Offset negativo:** errore 400.

Limite noto: se arriva un commento nuovo mentre l'utente scorre, lo «show more» successivo può ripetere un commento già visto.

## Che cosa manca rispetto al documento di progetto

- **Aggiornamento delle copie vecchie all'apertura del libro (Q20, sezione 6.1).** Mancano shelf e nodo Neo4j. Cronologia e voti sono fatti: vedi `cronologia-redis.md` e `voti-libri.md`.

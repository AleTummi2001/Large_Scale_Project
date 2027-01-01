# Ricerca dei libri (Q16): scelte, risultati e peso degli indici

25 dicembre 2026. Descrive il lavoro sulla ricerca, fatto dopo l'importazione del catalogo (98.800 libri, 18.307 autori, 961 generi).

**In sintesi**

- Una ricerca per titolo, autore, `penciler` o `coverArtist` legge ora solo le voci dell'indice che servono. Prima le scorreva tutte: «hunger» è passata da 98.800 voci a 31, e da 250 ms a 1 ms.
- Il prezzo sono due campi e due indici in più, `titleWords` e `authorWords`. L'indice su `title`, che non serviva più, è stato tolto.
- Sul PC di Alessandro gli indici di `books` passano da circa 8,9 a 14,4 MB, e scrivere un libro costa di più, circa 0,06 ms nelle prove.
- Conviene perché il catalogo si legge spesso e si modifica di rado (solo l'admin aggiunge o cambia libri).

**Da dove vengono i numeri**

- **[PC]**: misure fatte da Alessandro sul suo computer, MongoDB 9.0.4.
- **[Prova]**: misure su una copia dello stesso dataset in un ambiente separato, MongoDB 9.0.4 (8.0 dove indicato).

Le voci lette e i documenti aperti non dipendono dalla velocità del computer. I tempi sì: vanno confrontati solo all'interno della stessa origine. 1 MB vale qui 1.048.576 byte.

## 1. Che cosa è stato fatto

`GET /api/v1/books` cerca i libri per titolo, autore, genere, tipo, intervallo di anni, `penciler` e `coverArtist`.

- La query contiene solo i campi compilati, combinati in AND, e legge solo la collezione `books`.
- Serve almeno un campo oltre al tipo, altrimenti la risposta è un errore 400.
- Restituisce 20 libri per volta. `hasMore` dice se c'è ancora «show more», `offset` chiede i successivi.
- L'ordine è per titolo o per voto. A parità decide `_id`, così «show more» non ripete e non salta libri.

| Parte | Classi |
|---|---|
| Richiesta HTTP | `BookController` |
| Regole della ricerca | `BookSearchService`, `InvalidSearchException` |
| Query MongoDB | `BookSearchRepository` |
| Dati in ingresso e in uscita | `BookSearchRequest`, `BookSearchResult`, `BookPreviewDTO`, `BookType`, `BookSort` |
| Parole di titolo e autore | `SearchWords`, campi `titleWords` e `authorWords` in `Book` |
| Aggiornamento dei libri già importati | `SearchWordsUpdateApplication`, `SearchWordsUpdater` |

I 23 test automatici del progetto passano [Prova].

## 2. Prima e dopo

La prima versione cercava un pezzo di testo in qualunque punto del campo, con un'espressione regolare come `/hunger/i`.

| Ricerca | Trovati | Voci lette | Documenti aperti | Tempo | Origine |
|---|---|---|---|---|---|
| Titolo «hunger», **prima** | 30 | 98.800 | 30 | 250 ms | [PC] |
| Titolo «hunger», **ora** | 30 | 31 | 30 | 1 ms | [PC] |
| Autore «collins», **prima** | 126 | 98.800 | 126 | 42 ms | [Prova, 8.0] |
| Autore «collins», **ora** | 126 | 127 | 126 | 1 ms | [PC] |
| `penciler` «Jim Lee», **prima** | 128 | 59.618 | 51.486 | 464 ms | [PC] |
| `penciler` «Jim Lee», **ora** | 120 | 120 | 120 | meno di 1 ms | [PC] |
| `coverArtist` «Jim Lee», **prima** | 75 | 62.635 | 42.564 | 87 ms | [Prova, 8.0] |
| `coverArtist` «Jim Lee», **ora** | 75 | 75 | 75 | meno di 1 ms | [PC] |

Altre ricerche con la versione attuale:

| Ricerca | Trovati | Voci lette | Documenti aperti | Tempo | Origine |
|---|---|---|---|---|---|
| Titolo «hunger games» | 6 | 31 | 30 | 1 ms | [PC] |
| Fumetti del 1940 | 104 | 106 | 106 | 1 ms | [PC] |
| Titolo «the» | 25.333 | 25.526 | 25.333 | circa 40 ms | [Prova, 8.0] |

## 3. Perché le scelte attuali sono migliori

### Titolo e autore: ricerca per parole

Un indice è ordinato, come una rubrica. «The Hunger Games» sta sotto la T: cercando «hunger», MongoDB non sapeva da dove partire e leggeva tutte le voci.

Ora ogni libro contiene anche le singole parole, senza maiuscole, accenti e punteggiatura:

```js
{ title: "The Hunger Games", titleWords: ["the", "hunger", "games"],
  author: { fullName: "Suzanne Collins" }, authorWords: ["suzanne", "collins"] }
```

L'indice su un array crea una voce per ogni elemento (indice multikey, lezione 23). «hunger» ha quindi una voce sua, e la condizione `^hunger` dice a MongoDB da dove partire. Il costo segue la formula della lezione, O(log N + K): K, le voci esaminate, passa da 98.800 a 31.

È la stessa tecnica decisa per la ricerca degli utenti (M7).

### Penciler e cover artist: nome esatto

Sono liste, perché 5.582 fumetti hanno più disegnatori e 12.065 più autori di copertina. Con il testo parziale MongoDB apriva anche quasi tutti i fumetti (51.486 documenti) per controllare i nomi. Con il nome esatto va dritto ai 120 giusti, e nessun disegnatore viene scartato dalla lista.

### Che cosa si perde

- Un pezzo in mezzo alla parola non trova più nulla: «unger» non trova «The Hunger Games».
- `penciler` e `coverArtist` vanno scritti interi e con le maiuscole giuste. Conviene farli scegliere da un elenco.
- Per Jim Lee si trovano 120 fumetti invece di 128. Negli altri 8 il nome nel dataset è sporco, per esempio `Jim Lee (pg. 1-10`. I fumetti con questo difetto sono 166.
- Una parola molto comune costa ancora: «the» è in 25.333 titoli, che vanno letti e ordinati.
- Le parole sono una copia di titolo e nome dell'autore. Chi modificherà un libro o un autore dovrà aggiornarle insieme.

## 4. Quanto pesano gli indici

### Spazio

Dimensioni sul disco nel database di Alessandro [PC], misurate prima di togliere l'indice su `title`: il totale di oggi è quello misurato meno `title`. Il numero di voci viene dalla copia di prova, che ha gli stessi libri.

| Indice | MB | Voci | A che cosa serve |
|---|---|---|---|
| `titleWords` **(nuovo)** | 4,68 | 444.963 | ricerca per titolo |
| `authorWords` **(nuovo)** | 2,78 | 211.943 | ricerca per autore |
| `genres` | 2,33 | 446.292 | ricerca per genere e tipo |
| `_id_` | 0,96 | 98.800 | obbligatorio |
| `author.fullName` | 0,92 | 98.800 | oggi non usato dalla ricerca; servirà alla modifica di un autore |
| `rating` | 0,57 | 98.800 | sostituito il 1 gennaio con `rating_title_id`, vedi `indice-rating.md` |
| `shelfInstance` | 0,57 | 98.800 | libri più aggiunti alle shelf, ancora da scrivere |
| `coverArtist` (parziale) | 0,56 | 62.635 | ricerca per autore di copertina |
| `publishYear` | 0,54 | 98.800 | ricerca per anno |
| `penciler` (parziale) | 0,51 | 59.618 | ricerca per disegnatore |
| **Totale di oggi** | **14,4** | | |
| `title` **(tolto)** | 1,97 | 98.800 | non usato dalla ricerca |
| Totale misurato, con `title` | 16,4 | | |

| | Prima | Ora | Differenza |
|---|---|---|---|
| Tutti gli indici di `books` [PC] | circa 8,9 MB | 14,4 MB | +5,5 MB (+61%) |
| Documenti, non compressi | 96,5 MB [Prova] | 107,8 MB [PC] | +11,3 MB (+12%) |
| Voci di indice per libro, in media (escluso `_id`) | 10,8 | 16,4 | +53% |

Il «prima» degli indici è il totale misurato meno i due nuovi, e comprende `title`. Nella copia di prova, misurato prima dell'aggiornamento, era lo stesso: 8,9 MB.

- I due indici nuovi sono il 52% del totale, perché hanno una voce per ogni parola.
- 14 MB sono comunque pochi: stanno interamente in memoria su qualunque computer attuale.
- `rating` e `shelfInstance` oggi sono piccoli perché valgono 0 in tutti i libri. Con valori diversi salgono a circa 0,75 MB ciascuno [Prova].
- Gli indici parziali funzionano: senza la condizione, `penciler` occuperebbe 0,67 MB invece di 0,52 e `coverArtist` 0,76 invece di 0,57 (indici appena ricostruiti) [Prova].
- **Anche il file dei documenti si è allargato**, perché l'aggiornamento ha riscritto ogni libro. Oggi è di 89,9 MB [PC], mentre importando da zero con i campi nuovi è di circa 52 MB [Prova]. Lo spazio vecchio resta nel file e MongoDB lo riusa.

### Perché lo stesso indice può pesare di più o di meno

`titleWords` e `authorWords` hanno sempre le stesse voci, ma la dimensione cambia con il modo in cui sono stati riempiti:

| Come sono stati riempiti | `titleWords` | `authorWords` | Insieme |
|---|---|---|---|
| Aggiornando i libri esistenti [PC] | 4,68 MB | 2,78 MB | 7,46 MB |
| Aggiornando i libri esistenti [Prova] | 3,60 MB | 2,15 MB | 5,75 MB |
| Come sopra, con un salvataggio su disco al secondo [Prova] | 6,05 MB | 3,57 MB | 9,62 MB |
| Importando da zero con i campi nuovi [Prova] | 3,36 MB | 1,92 MB | 5,28 MB |
| Indice ricostruito a dati già presenti [Prova] | 3,31 MB | 1,84 MB | 5,15 MB |

- **La causa è lo spazio vuoto nel file.** A ogni salvataggio su disco (checkpoint) MongoDB scrive le pagine cambiate in un punto nuovo e lascia libero quello vecchio. Più salvataggi avvengono mentre l'indice si riempie, più spazio resta vuoto. Con un salvataggio al secondo, 2,83 dei 6,05 MB di `titleWords` erano vuoti: il contenuto vero è sempre di circa 3,2 MB.
- Il valore del PC sta tra i due casi provati, quindi la spiegazione è coerente. Quanto spazio sia vuoto proprio lì non è stato misurato: lo dice il comando in fondo alla sezione 5.
- Non è un problema: lo spazio vuoto viene riusato. Eliminando e ricreando i due indici si recupererebbero circa 2,3 MB, ma non serve.
- **La prima stima di 2,3 MB per i due indici era sbagliata.** Era stata letta subito dopo l'aggiornamento, quando una parte era ancora solo in memoria. Ripetendo la lettura in quel modo si ottengono 2,87 MB, che diventano 5,75 dopo il salvataggio su disco.

### Costo sulle scritture

Quando si inserisce un libro vanno aggiornati tutti i suoi indici. Le prove inseriscono gli stessi documenti con insiemi di indici diversi, tre volte ciascuna; i valori sono le mediane [Prova].

| Indici presenti | 98.800 libri a blocchi | Un libro alla volta |
|---|---|---|
| Solo `_id` | 0,72 s | 0,15 ms |
| Gli 8 di prima, più `_id` | 2,61 s | 0,19 ms |
| Gli 8 di prima e i 2 nuovi, più `_id` | 4,19 s | 0,27 ms |
| **I 9 di adesso (senza `title`), più `_id`** | **3,92 s** | **0,25 ms** |

- Rispetto a prima il caricamento completo è più lento del 50%, cioè 1,3 secondi in più. È un'operazione che si fa una volta.
- Togliere `title` ha recuperato circa 0,3 secondi.
- Il tempo per un singolo libro varia un po' da una prova all'altra, quindi le differenze piccole, come quella dovuta a `title`, sono indicative.
- Le scritture più frequenti non toccano gli indici nuovi: un voto aggiorna solo l'indice `rating_title_id`, un'aggiunta alla shelf solo `shelfInstance`, un commento nessuno. MongoDB aggiorna un indice solo se cambia il campo indicizzato.

### Quanto rendono

Stessa ricerca con l'indice e senza, cioè scorrendo tutta la collezione [Prova].

| Ricerca | Indice | Documenti aperti con / senza | Tempo con / senza |
|---|---|---|---|
| Titolo «hunger» | `titleWords` | 30 / 98.800 | meno di 1 / 73 ms |
| Autore «collins» | `authorWords` | 126 / 98.800 | meno di 1 / 61 ms |
| `penciler` «Jim Lee» | `penciler` | 120 / 98.800 | meno di 1 / 55 ms |
| `coverArtist` «Jim Lee» | `coverArtist` | 75 / 98.800 | meno di 1 / 40 ms |
| Fumetti del 1940 | `publishYear` | 106 / 98.800 | meno di 1 / 40 ms |
| Anni 2000-2005 | `publishYear` | 13.835 / 98.800 | 17 / 55 ms |
| Genere «Fantasy» | `genres` | 12.755 / 98.800 | 19 / 46 ms |

L'indice rende di più quando il filtro seleziona pochi libri. Con «Fantasy» o sei anni di pubblicazioni il guadagno è di 2-3 volte, perché i libri trovati sono comunque tanti.

## 5. Conclusione sugli indici

**I due indici nuovi valgono il loro peso.** Costano 7,5 MB, in parte compensati dai 2 MB di `title`. Rispetto a prima il caricamento completo dura 1,3 secondi in più e ogni libro inserito circa 0,06 ms in più. In cambio le ricerche per titolo e autore non scorrono più tutto l'indice.

**L'indice su `title` è stato tolto.** Pesava 1,97 MB (il 12% del totale) e la ricerca non lo usava più: filtra su `titleWords`, e ordina in memoria perché l'ordine comprende anche `_id`. Verifica [Prova]: 8 ricerche, ciascuna ordinata per titolo e per voto, danno gli stessi libri e leggono le stesse voci con e senza l'indice. Il campo `title` resta nel libro. Se in futuro una query cercherà il titolo esatto, per esempio per trovare i titoli doppi quando l'admin aggiunge un libro, dovrà passare da `titleWords` oppure servirà di nuovo l'indice.

**L'indice su `rating` è stato sostituito** il 1 gennaio con il composto `rating, title, _id`, che la ricerca per voto usa. Misure in `indice-rating.md`. Le dimensioni della sezione 4 sono di prima della sostituzione.

**Gli altri restano.**

### Come rifare la misura

In `mongosh`, o nella shell di Compass:

```js
use deepshelf
db.adminCommand({ fsync: 1 })
const s = db.books.stats({ indexDetails: true })
for (const i in s.indexSizes) {
  const vuoti = s.indexDetails[i]["block-manager"]["file bytes available for reuse"]
  print(i, (s.indexSizes[i] / 1048576).toFixed(2), "MB, di cui vuoti", (vuoti / 1048576).toFixed(2))
}
```

`fsync` scrive prima su disco i dati ancora in memoria: senza, subito dopo un caricamento, le dimensioni risultano più basse del vero.

## 6. Differenze dal documento di progetto

Il documento di progetto non è stato modificato. Queste sono le differenze tra ciò che prevede e il codice:

- **Collezione `books` (sezione 3):** ci sono in più `titleWords` e `authorWords`, array con le parole di titolo e autore, ciascuno con un indice singolo.
- **`penciler` e `coverArtist` (sezione 3):** sono liste, non valori singoli.
- **M6:** titolo e autore si cercano per parole (tutte, anche solo l'inizio), `penciler` e `coverArtist` con il nome esatto.
- **Indice su `title`:** è previsto tra gli indici singoli sui campi di ricerca, ma è stato tolto perché la ricerca usa `titleWords`.
- **Indice su `rating`:** M6 prevede indici singoli. È stato sostituito da un indice composto `rating, title, _id`, l'ordine della ricerca per voto.

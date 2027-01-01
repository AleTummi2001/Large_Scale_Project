# L'indice per la ricerca ordinata per voto

1 gennaio 2027. Misure su una copia del catalogo (98.800 libri), MongoDB 9.0.4, in un ambiente separato dal PC di Alessandro. I voti sono inventati, su circa un libro su tre. Lo script è `misura-indice-rating.js`: lavora su un database di prova e lo cancella alla fine.

**In sintesi:** l'indice semplice su `rating` non era usato dalla ricerca. Il 1 gennaio Alessandro ha deciso di sostituirlo con un indice composto, `rating_title_id`, che ha l'ordine esatto della ricerca per voto:

```js
{ rating: -1, title: 1, _id: 1 }
```

I campi sono nello stesso ordine e con le stesse direzioni dell'ordinamento della query, come chiede la lezione 23 di Ducange.

## Ricerca ordinata per voto

Libri letti e tempo per mostrare i primi 20 risultati:

| Ricerca | Senza indice | Indice `rating` (prima) | Indice `rating, title, _id` (ora) |
|---|---|---|---|
| Titolo «hunger» | 30, 1 ms | 30, 1 ms | 30, 1 ms |
| Genere «Fantasy» | 12.755, 12 ms | 12.755, 12 ms | 154, 1 ms |
| «Fiction» e tipo Books | 27.514, 31 ms | 27.514, 29 ms | 73, 1 ms |
| Anni 2000-2005 | 13.835, 13 ms | 13.835, 13 ms | 125, 1 ms |

- **Perché quello di prima non serviva.** La ricerca ordina per voto, poi titolo, poi `_id`, così «show more» non ripete e non salta libri. Un indice sul solo voto non contiene quell'ordine: MongoDB legge tutti i libri trovati e li ordina in memoria.
- **Perché il composto serve.** I libri sono già nell'ordine giusto: MongoDB li scorre dal voto più alto e si ferma appena ne ha trovati 20.
- **Filtri stretti.** Con pochi libri trovati (un genere con 306 libri, i fumetti del 1940) MongoDB sceglie ancora l'indice del filtro. In queste prove il composto non ha peggiorato nessuna ricerca.
- **Con tutti i voti a 0**, come oggi, il composto funziona già: «Fantasy» passa da 12.755 a 99 libri letti.

## Costi

| | Senza | `rating` | `rating, title, _id` |
|---|---|---|---|
| Un voto sul libro | 0,26 ms | 0,25 ms | 0,26 ms |
| Spazio dopo 9.000 voti di prova | 0 | 1,4 MB | 6,2 MB |

- Il costo su un voto è sotto la variabilità della misura.
- Il composto appena creato pesa 3,5 MB con i voti a 0 e 4,2 MB con quelli inventati. Tutti gli indici di `books` pesano 14,4 MB.
- Il composto si aggiorna anche quando cambia il titolo, cosa rara.

## Libri più votati (Q38)

- Il PDF li ricava dalle fotografie di `analytic_trends`, non da `books`.
- «Più votati», letto come numero di voti, ordina per `numRating`: nessuno dei due indici aiuta. Il lavoro periodico che prepara la fotografia leggerebbe tutti i libri, in circa 25-30 ms. Si potrà valutare un indice su `numRating`, come per `shelfInstance`, quando si scriverà Q38.
- Se invece si intende la media più alta, bastano 10 voci con uno qualunque dei due indici. Ma un libro con un solo voto da 10 andrebbe in testa.

## Le scelte considerate

| Scelta | Vantaggio | Differenza dal PDF |
|---|---|---|
| **Sostituirlo con il composto (scelto)** | La ricerca per voto legge circa cento libri invece di migliaia | M6 prevede indici singoli. Lo scopo, l'ordinamento per voto, è quello del PDF |
| Toglierlo | Circa 1 MB in meno, un indice in meno da aggiornare | Manca l'indice su `rating` |
| Lasciarlo | Nessuna modifica | Nessuna, ma nessuna query lo usava |

## Database già esistenti

L'applicazione crea il nuovo indice all'avvio, ma non elimina quello vecchio. Va fatto una volta a mano, in ogni database già creato:

```js
db.getSiblingDB("deepshelf").books.dropIndex("rating")
db.getSiblingDB("deepshelf_test").books.dropIndex("rating")
```

Finché il vecchio indice resta in `deepshelf_test`, il test `CatalogModelsTest` fallisce.

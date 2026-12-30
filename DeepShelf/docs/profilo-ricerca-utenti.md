# Profilo e ricerca utenti

30 dicembre 2026. Tutto da MongoDB (nessuna lettura da Neo4j né da Redis).

## Che cosa fa

| Azione | Indirizzo | Risposta |
|---|---|---|
| Pagina di un utente (Q3) | `GET /api/v1/users/{username}` | nome, libri nella shelf, amici, ultimi 20 votati, ultimi condivisi |
| Altri voti, «show more» (Q4) | `GET /api/v1/users/{username}/ratings?offset=20` | 20 voti per volta, dal più recente, e `hasMore` |
| Ricerca utenti (Q7) | `GET /api/v1/users?search=@luc&username=anna` | fino a 20 utenti, con `friend` vero o falso |

Utente inesistente: 404. Offset negativo, testo di ricerca vuoto o non valido: 400.

## Pagina di un utente

- `shelfCount` e `friendsCount` sono la lunghezza degli array `shelf` e `friends`, calcolata da MongoDB con una pipeline di aggregazione: shelf e voti non vengono scaricati interi. `friendsCount` può essere indietro rispetto a Neo4j, perché `friends` è una copia. Se un utente è stato inserito a mano (per esempio in Compass) senza questi array, i conteggi valgono 0 invece di dare errore (`ifNull`, suggerimento di Alessandro).
- `lastRated`: gli ultimi 20 voti, dal più recente (i voti si aggiungono in fondo all'array e l'array si gira). `hasMoreRated` dice se ce ne sono altri.
- `lastShared`: gli ultimi libri condivisi, **copia in MongoDB** (decisione del team) nel campo `lastShared` dell'utente. Il campo c'è, ma per ora resta vuoto: lo riempirà Nicola con `sync_log`.
- Non ci sono email, data di nascita né password: la pagina è visibile ad altri utenti.

## Ricerca utenti

- Il testo che comincia con `@` cerca per **username**, per inizio: `@luc` trova `luca` e `lucia`. L'indice unico su `username` rende veloce la ricerca.
- Altrimenti cerca per **nome**: il testo si spezza in parole (come per i libri, `SearchWords`) e ogni parola cercata deve essere l'inizio di una parola di `fullNameWords`, in qualunque ordine. `luca ross` trova «Luca Rossi».
- Massimo 20 risultati, ordinati per username.
- Se si indica `username` (chi cerca), i suoi amici hanno `friend = true` (si mostra «Amici» al posto di «Invia richiesta») e lui non compare tra i risultati.

## Scelte non precisate dal documento di progetto

- Limite di 20 per ultimi votati, ultimi condivisi e risultati di ricerca (il progetto lascia «da decidere»).
- Chi cerca non compare nei risultati.
- «Show more» dei voti con lo stesso schema dei commenti di Alessandro (`offset`, 20 per volta).
- L'ordine degli «ultimi votati» è l'ordine di inserimento nell'array: se un voto viene modificato, resta al suo posto.
- `lastShared` è un array di `SharedBook` (id, titolo, copertina), minimo, **dal più recente**: Nicola può completarlo.
- Come per il login, chi cerca si indica con il parametro `username` (non c'è token).

## Che cosa manca

- Gli ultimi condivisi reali (Nicola, tramite `sync_log`) e il loro «show more», che è una query a parte su Neo4j.
- Modifica dei dati personali: vedi `modifica-dati-utente.md`. Metodi sui voti per Alessandro: vedi `voti-utente.md`.

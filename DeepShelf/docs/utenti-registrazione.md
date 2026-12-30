# Registrazione e login degli utenti

30 dicembre 2026. MongoDB per l'utente, Neo4j per il nodo User.

## Che cosa fa

| Azione | Indirizzo | Che cosa scrive |
|---|---|---|
| Registrazione | `POST /api/v1/users` | Un documento in `users`, poi il nodo `User` in Neo4j (username e fullName) |
| Accesso | `POST /api/v1/users/login` | Niente: controlla username e password e restituisce il profilo |

La registrazione risponde 201 con il profilo (mai la password) e l'indirizzo `Location`. L'accesso risponde 200.
Dati non validi: 400. Username già in uso: 409. Credenziali sbagliate: 401.

## Il documento `users` (sezione 3)

`username` (unico, immutabile, minuscolo), `fullName` (immutabile), `fullNameWords` (le parole del nome, per la ricerca utenti),
`birthDate`, `email`, `passwordHash`, `registrationDate`, `role`, `friends`, `shelf`, `ratings`, `removedComments`.

Il documento lo condividono tre persone: `friends` (Ginevra), `shelf` e le analytics della shelf (Nicola), `ratings` (Alessandro).
`ShelfBook` e `UserRating` sono già pronti ma minimi: chi li usa li può completare.

## Come si registra un utente

1. Lo username si porta in minuscolo e si controlla: da 3 a 30 caratteri, solo lettere, numeri, punto, trattino e trattino basso.
2. Se esiste già, errore 409. L'indice unico su `username` protegge anche da due registrazioni nello stesso momento.
3. La password si cifra con PBKDF2 (`PasswordHasher`): in MongoDB c'è solo `pbkdf2_sha256$giri$sale$hash`.
4. Si inserisce il documento, con `role` USER e `friends`, `shelf` e `ratings` vuoti.
5. Si crea il nodo `User` con `MERGE`, che si può ripetere senza doppioni.

## Scelte non precisate dal documento di progetto

- **Login solo di verifica** (opzione 1): non c'è sessione né token. Gli altri indirizzi ricevono lo username, come la cronologia di Alessandro. Il ruolo admin non si controlla ancora. **Da rivedere con il team.**
- **Neo4j non risponde:** l'utente resta in MongoDB, che è la fonte, e la risposta è comunque 201. Il nodo mancante si segnala nella console. Quando ci sarà `sync_log`, qui si registrerà l'evento con target `NEO4J_USER`.
- **Username e password:** i limiti (3-30 caratteri, password da 8 a 100) li ho scelti per poter andare avanti. Da rivedere.
- **Username in minuscolo**, come nella cronologia di Alessandro, perché entra nei nomi delle chiavi di Redis.
- **Email non unica:** il documento di progetto non lo chiede.
- **Admin:** la registrazione crea sempre un utente normale. Un admin si crea modificando `role` nel documento.
- **Vincolo su Neo4j:** all'avvio si crea il vincolo di unicità su `User.username`. Se Neo4j è spento l'applicazione parte lo stesso e lo segnala.
- **Errori:** 409 e 401 sono in `UserExceptionHandler`, a parte, per non toccare `ApiExceptionHandler` di Alessandro.

## Login e token

Oggi il login è di sola verifica: controlla username e password e risponde con il profilo (o 401), ma non crea sessione né token.
Gli altri indirizzi ricevono lo username come parametro, come la cronologia di Alessandro (`GET /users/anna/histbook`).
Quindi **il server si fida dello username che gli arriva**: chiunque può scrivere un altro username e vedere i dati di quell'utente.
Il ruolo admin non viene ancora controllato.

Con un token sarebbe diverso: dopo il login il server consegna un codice che identifica l'utente; il client lo manda a ogni richiesta
in un'intestazione (di solito `Authorization: Bearer ...`) e il server legge da lì chi è, senza più bisogno dello username
nell'indirizzo. In quel caso gli endpoint che oggi ricevono lo username andrebbero rivisti. Non è stato deciso: se ne riparla.

## Che cosa manca

- Partenza dal log (6.3): qui si scrive direttamente, perché `sync_log` non è ancora scritto.
- Controllo del ruolo admin e sessione o token.
- Profilo, ricerca utenti e voti (passo 2).

## Prove fatte

- `./mvnw test`: 74 test al Passo 1, 97 dopo profilo e ricerca utenti (Passo 2), 0 errori (tutti i test del progetto, quelli di Alessandro e i nostri; servono MongoDB, Redis e Neo4j accesi e `NEO4J_PASSWORD`).
- Prova a mano da Swagger (30/12): registrazione 201; stessa registrazione di nuovo 409; login giusto 200; password sbagliata 401.
- Controllo nei database: in MongoDB il documento `users` ha `passwordHash` che comincia con `pbkdf2_sha256$120000$`, `fullNameWords` e liste vuote; in Neo4j c'è un nodo `User` con username e fullName.

# Modifica dei dati personali

30 dicembre 2026. Q5 del documento di progetto. Solo MongoDB: i campi modificabili non sono copiati altrove, quindi non c'è nessun
aggiornamento verso altri database né `sync_log`.

## Che cosa fa

| Azione | Indirizzo | Risposta |
|---|---|---|
| Cambia data di nascita e/o email | `PATCH /api/v1/users/{username}` con `{"birthDate": "2000-01-02", "email": "nuova@example.com"}` | 200 con il profilo |
| Cambia la password | `PUT /api/v1/users/{username}/password` con `{"oldPassword": "...", "newPassword": "..."}` | 204 |

Si indicano solo i campi da cambiare, ma almeno uno. Username e nome non si cambiano mai (sono immutabili).
Errori: 400 (dati non validi, nessun campo indicato, nuova password uguale alla vecchia), 401 (password attuale sbagliata), 404 (utente inesistente).

## Come funziona

- **Data e email:** una sola scrittura sull'utente, solo dei campi indicati. L'email si salva in minuscolo, come alla registrazione. La data deve essere nel passato.
- **Password:** si controlla la password attuale (`PasswordHasher.matches`), poi si scrive il nuovo hash **solo se l'hash è ancora quello letto**. Se nel frattempo è cambiato (due cambi nello stesso momento), la scrittura non avviene e la risposta è 400 «riprova».

## Scelta non precisata dal documento di progetto

Il documento dice «password con conferma via mail, con un form dedicato». Una conferma via mail richiede un servizio di invio che non abbiamo.
Si fa invece così: per cambiare la password si manda la vecchia insieme alla nuova. Il form dedicato c'è (indirizzo a parte). **Da confermare con il team**;
se si preferisce la mail, si aggiunge un passaggio di conferma.

Limite attuale, legato al login senza token (vedi `utenti-registrazione.md`): data di nascita ed email si possono cambiare conoscendo solo lo username, perché il server non sa chi sta chiamando.
La password no: serve quella attuale.

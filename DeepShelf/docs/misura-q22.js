(function () {
  const vero = db.getSiblingDB("deepshelf")
  const prova = db.getSiblingDB("deepshelf_misura_q22")
  if (prova.getCollectionNames().length > 0) { print("Il database deepshelf_misura_q22 esiste già: mi fermo."); return }
  const libro = vero.books.findOne({ _id: ObjectId("6b2cfcce822d17798194d602") })
  if (!libro) { print("Libro non trovato: mi fermo."); return }
  const ora = () => typeof performance !== "undefined" ? performance.now() : Date.now()
  const kb = (x) => (bsonsize(x) / 1024).toFixed(1) + " KB"
  const pagina = (salta) => [{ $match: { _id: libro._id } },
    { $project: { comments: { $slice: [{ $reverseArray: "$comments" }, salta, 21] } } }]
  const scheda = [{ $match: { _id: libro._id } }, { $project: { comments: 0, titleWords: 0, authorWords: 0 } }]
  const intero = [{ $match: { _id: libro._id } }, { $project: { titleWords: 0, authorWords: 0 } }]
  const tutti = [{ $match: { _id: libro._id } }, { $project: { comments: 1 } }]

  function misura(nome, collezione, pipeline) {
    const e = collezione.explain("executionStats").aggregate(pipeline)
    const s = (e.stages ? e.stages[0].$cursor : e).executionStats
    for (let i = 0; i < 20; i++) collezione.aggregate(pipeline).toArray()
    const tempi = []
    for (let g = 0; g < 21; g++) {
      const inizio = ora()
      for (let i = 0; i < 10; i++) collezione.aggregate(pipeline).toArray()
      tempi.push((ora() - inizio) / 10)
    }
    tempi.sort((a, b) => a - b)
    print(nome + " | voci " + s.totalKeysExamined + " | documenti " + s.totalDocsExamined + " | server "
      + s.executionTimeMillis + " ms | mediana " + tempi[10].toFixed(2) + " ms | risposta "
      + kb(collezione.aggregate(pipeline).toArray()[0]))
  }

  try {
    print("MongoDB " + db.version() + " | " + libro.title)
    if (libro.author.authorId) misura("Q21 autore", vero.authors, [{ $match: { _id: libro.author.authorId } }])
    for (const n of [45, 1000, 10000]) {
      const commenti = []
      for (let i = 1; i <= n; i++) commenti.push({ commentId: new ObjectId(), username: "anna", text: "x".repeat(200) })
      libro.comments = commenti
      prova.books.replaceOne({ _id: libro._id }, libro, { upsert: true })
      print("--- " + n + " commenti")
      misura("Scheda senza commenti (Q20)", prova.books, scheda)
      misura("Scheda con tutti i commenti", prova.books, intero)
      misura("20 commenti, offset 0 (Q22)", prova.books, pagina(0))
      misura("20 commenti, ultima pagina (Q22)", prova.books, pagina(n - 5))
      misura("Tutti i commenti", prova.books, tutti)
    }
  } finally {
    prova.dropDatabase()
    print("Database di prova cancellato. Commenti nel libro vero: " + vero.books.findOne({ _id: libro._id }, { comments: 1 }).comments.length)
  }
})()

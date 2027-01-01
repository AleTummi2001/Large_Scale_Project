(function () {
  const vero = db.getSiblingDB("deepshelf")
  const prova = db.getSiblingDB("deepshelf_misura_rating")
  if (prova.getCollectionNames().length > 0) { print("Il database deepshelf_misura_rating esiste già: mi fermo."); return }
  if (vero.books.estimatedDocumentCount() < 90000) { print("Catalogo non trovato in deepshelf: mi fermo."); return }
  const ora = () => typeof performance !== "undefined" ? performance.now() : Date.now()
  const mediana = (t) => t.sort((a, b) => a - b)[Math.floor(t.length / 2)]
  const mb = (n) => (n / 1048576).toFixed(2) + " MB"

  const perVoto = { rating: -1, title: 1, _id: 1 }
  const campi = { title: 1, coverImage: 1, author: 1, publishYear: 1, rating: 1, numRating: 1 }
  const query = [
    ["Titolo hunger, per voto", { titleWords: /^hunger/ }, perVoto, 21],
    ["Genere Fantasy, per voto", { genres: { $all: ["Fantasy"] } }, perVoto, 21],
    ["Genere Fiction + Books, per voto", { genres: { $all: ["Fiction", "Books"] } }, perVoto, 21],
    ["Anni 2000-2005, per voto", { publishYear: { $gte: 2000, $lte: 2005 } }, perVoto, 21],
    ["Primi 10 per media", {}, { rating: -1 }, 10],
    ["Primi 10 per numero di voti (Q38)", {}, { numRating: -1 }, 10]
  ]
  const indiciUsati = (piano) => {
    const nomi = []
    const visita = (x) => {
      if (x && typeof x === "object") {
        if (x.indexName) nomi.push(x.indexName)
        if (x.stage === "COLLSCAN") nomi.push("nessuno, tutta la collezione")
        Object.values(x).forEach(visita)
      }
    }
    visita(piano)
    return [...new Set(nomi)].join("+")
  }

  function letture() {
    for (const [nome, filtro, ordine, limite] of query) {
      const cerca = () => prova.books.find(filtro, campi).sort(ordine).limit(limite)
      const e = cerca().explain("executionStats")
      const tempi = []
      for (let i = 0; i < 9; i++) { const t = ora(); cerca().toArray(); tempi.push(ora() - t) }
      print("  " + nome + " | indice " + indiciUsati(e.queryPlanner.winningPlan) + " | voci "
        + e.executionStats.totalKeysExamined + " | documenti " + e.executionStats.totalDocsExamined
        + " | " + mediana(tempi).toFixed(1) + " ms")
    }
  }

  const ids = vero.books.aggregate([{ $sample: { size: 3000 } }, { $project: { _id: 1 } }]).toArray().map(x => x._id)
  function voti() {
    const giri = []
    for (let g = 0; g < 3; g++) {
      const t = ora()
      for (const id of ids) {
        const voto = 1 + Math.floor(Math.random() * 10)
        prova.books.updateOne({ _id: id }, [{ $set: {
          rating: { $divide: [{ $add: [{ $multiply: ["$rating", "$numRating"] }, voto] }, { $add: ["$numRating", 1] }] },
          numRating: { $add: ["$numRating", 1] } } }])
      }
      giri.push((ora() - t) / ids.length)
    }
    print("  Un voto sul libro: " + mediana(giri).toFixed(3) + " ms (giri: " + giri.map(x => x.toFixed(3)).join(", ") + ")")
  }

  try {
    print("MongoDB " + db.version() + ". Copio il catalogo, con voti inventati su un libro su tre...")
    vero.books.aggregate([
      { $set: { comments: [], numRating: { $cond: [{ $lt: [{ $rand: {} }, 0.33] }, { $ceil: { $multiply: [{ $rand: {} }, 50] } }, 0] } } },
      { $set: { rating: { $cond: ["$numRating", { $add: [1, { $multiply: [{ $rand: {} }, 9] }] }, 0] } } },
      { $out: { db: "deepshelf_misura_rating", coll: "books" } }
    ])
    for (const i of vero.books.getIndexes()) {
      if (i.name === "_id_" || i.key.rating) continue
      const opzioni = { name: i.name }
      if (i.partialFilterExpression) opzioni.partialFilterExpression = i.partialFilterExpression
      prova.books.createIndex(i.key, opzioni)
    }
    const casi = [
      ["SENZA indice su rating", null],
      ["CON indice su rating (prima)", { rating: -1 }],
      ["CON indice rating + title + _id (ora)", perVoto]
    ]
    for (const [nome, indice] of casi) {
      if (indice) prova.books.createIndex(indice, { name: "misura" })
      print(nome)
      letture()
      voti()
      if (indice) {
        db.adminCommand({ fsync: 1 })
        print("  Spazio: " + mb(prova.books.stats().indexSizes.misura))
        prova.books.dropIndex("misura")
      }
    }
  } finally {
    prova.dropDatabase()
    print("Database di prova cancellato. deepshelf non è stato modificato.")
  }
})()

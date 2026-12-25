package it.unipi.deepshelf.util;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

public final class SearchWords {

    private SearchWords() {
    }

    /** Parole senza maiuscole, accenti, punteggiatura e ripetizioni: "Les Misérables" diventa [les, miserables]. */
    public static List<String> of(String text) {
        if (text == null) {
            return List.of();
        }
        String plain = Normalizer.normalize(text, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
        return Stream.of(plain.split("[^\\p{L}\\p{N}]+"))
                .filter(word -> !word.isEmpty())
                .distinct()
                .toList();
    }
}

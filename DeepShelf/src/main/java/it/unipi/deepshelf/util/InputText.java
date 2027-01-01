package it.unipi.deepshelf.util;

import java.util.List;
import java.util.Objects;

/** Un testo o una lista lasciati vuoti diventano null: così il campo non viene scritto nel documento. */
public final class InputText {

    private InputText() {
    }

    public static String clean(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    public static List<String> clean(List<String> values) {
        List<String> cleaned = strip(values);
        return cleaned == null || cleaned.isEmpty() ? null : cleaned;
    }

    /** Come clean, ma un valore vuoto resta vuoto: nelle modifiche è diverso da un campo non indicato. */
    public static String strip(String text) {
        return text == null ? null : text.strip();
    }

    public static List<String> strip(List<String> values) {
        return values == null ? null : values.stream()
                .map(InputText::clean)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }
}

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
        if (values == null) {
            return null;
        }
        List<String> cleaned = values.stream()
                .map(InputText::clean)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        return cleaned.isEmpty() ? null : cleaned;
    }
}

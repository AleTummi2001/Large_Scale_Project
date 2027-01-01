package it.unipi.deepshelf.service;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Le differenze tra un documento e la modifica richiesta: solo queste si scrivono. */
public class FieldChanges {

    private final Set<String> toRemove;
    private final Map<String, Object> newValues = new LinkedHashMap<>();
    private final Set<String> removedFields = new LinkedHashSet<>();

    public FieldChanges(List<String> toRemove) {
        this.toRemove = toRemove == null ? new HashSet<>() : new HashSet<>(toRemove);
    }

    /** Campo facoltativo: si può cambiare o togliere. requested null significa non indicato. */
    public void compare(String field, Object current, Object requested) {
        if (!toRemove.remove(field)) {
            compareRequired(field, current, requested);
            return;
        }
        if (requested != null) {
            throw new InvalidDataException("Il campo " + field + " è sia da cambiare sia da togliere");
        }
        if (current != null) {
            removedFields.add(field);
        }
    }

    /** Campo che si può cambiare ma non togliere. */
    public void compareRequired(String field, Object current, Object requested) {
        if (requested == null) {
            return;
        }
        if (isEmpty(requested)) {
            throw new InvalidDataException("Il campo " + field + " è vuoto: se non va cambiato, non indicarlo");
        }
        if (!requested.equals(current)) {
            newValues.put(field, requested);
        }
    }

    public void set(String field, Object value) {
        newValues.put(field, value);
    }

    /** Da chiamare dopo aver confrontato tutti i campi facoltativi. */
    public void checkRemovedFields() {
        if (!toRemove.isEmpty()) {
            throw new InvalidDataException("Campi che non si possono togliere: "
                    + String.join(", ", toRemove.stream().sorted().toList()));
        }
    }

    public boolean isEmpty() {
        return newValues.isEmpty() && removedFields.isEmpty();
    }

    public boolean touchesAny(String... fields) {
        return List.of(fields).stream()
                .anyMatch(field -> newValues.containsKey(field) || removedFields.contains(field));
    }

    public Map<String, Object> newValues() {
        return newValues;
    }

    public Set<String> removedFields() {
        return removedFields;
    }

    private static boolean isEmpty(Object value) {
        return value instanceof String text && text.isEmpty()
                || value instanceof Collection<?> values && values.isEmpty();
    }
}

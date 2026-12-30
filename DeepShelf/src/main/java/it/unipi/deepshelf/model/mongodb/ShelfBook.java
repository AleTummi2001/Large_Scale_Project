package it.unipi.deepshelf.model.mongodb;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** Un libro nella shelf dell'utente: copia di dati quasi immutabili del libro (id, titolo, copertina, autore, generi). */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ShelfBook {

    @Field(targetType = FieldType.OBJECT_ID)
    private String bookId;

    private String title;
    private String coverImage;
    private BookAuthor author;
    private List<String> genres = new ArrayList<>();
}

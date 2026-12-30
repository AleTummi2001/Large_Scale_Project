package it.unipi.deepshelf.model.mongodb;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/** Un voto dato dall'utente: id del libro, voto, titolo e copertina (per mostrarlo senza leggere i libri). */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserRating {

    @Field(targetType = FieldType.OBJECT_ID)
    private String bookId;

    private int rating;
    private String title;
    private String coverImage;
}

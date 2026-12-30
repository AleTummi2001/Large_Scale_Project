package it.unipi.deepshelf.model.mongodb;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * Copia in MongoDB di un libro condiviso di recente dall'utente: serve a mostrare gli «ultimi condivisi» nel profilo
 * senza interrogare Neo4j. La scrive Nicola tramite sync_log; per ora è minima e può essere completata.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SharedBook {

    @Field(targetType = FieldType.OBJECT_ID)
    private String bookId;

    private String title;
    private String coverImage;
}

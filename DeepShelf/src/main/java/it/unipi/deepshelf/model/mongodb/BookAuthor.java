package it.unipi.deepshelf.model.mongodb;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BookAuthor {

    public static final String UNKNOWN = "unknown";

    @Field(targetType = FieldType.OBJECT_ID)
    private String authorId;

    private String fullName;

    public static BookAuthor unknown() {
        return new BookAuthor(null, UNKNOWN);
    }
}

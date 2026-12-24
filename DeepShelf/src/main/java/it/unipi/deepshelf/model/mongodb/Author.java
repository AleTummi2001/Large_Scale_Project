package it.unipi.deepshelf.model.mongodb;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.IndexDirection;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "authors")
@Getter
@Setter
@NoArgsConstructor
public class Author {
    @Id
    @Setter(AccessLevel.NONE)
    private String authorId;

    private String name;
    private String gender;
    private String about;

    private String born;

    private String died;

    private String website;
    private String country;

    @Indexed(direction = IndexDirection.DESCENDING)
    private long shelfInstance;
}

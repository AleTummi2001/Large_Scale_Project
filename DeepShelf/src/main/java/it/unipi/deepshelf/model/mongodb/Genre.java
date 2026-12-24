package it.unipi.deepshelf.model.mongodb;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.IndexDirection;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "genres")
@Getter
@Setter
@NoArgsConstructor
public class Genre {

    @Id
    @Setter(AccessLevel.NONE)
    private String name;
    @Indexed(direction = IndexDirection.DESCENDING)
    private long shelfInstance;

    public Genre(String name) {
        this.name = name;
    }
}

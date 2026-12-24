package it.unipi.deepshelf.model.mongodb;

import lombok.Getter;
import lombok.NoArgsConstructor;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

@Getter
@NoArgsConstructor
public class Comment {

    @Field(targetType = FieldType.OBJECT_ID)
    private String commentId;

    private String username;

    private String text;

    public Comment(String username, String text) {
        this.commentId = new ObjectId().toHexString();
        this.username = username;
        this.text = text;
    }
}

package it.unipi.deepshelf.dto;

import java.util.List;

import it.unipi.deepshelf.model.mongodb.Comment;

public record CommentsResult(List<Comment> comments, boolean hasMore) {
}

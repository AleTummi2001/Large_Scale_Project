package it.unipi.deepshelf.dto;

import java.util.List;

public record BookSearchResult(List<BookPreviewDTO> books, boolean hasMore) {
}

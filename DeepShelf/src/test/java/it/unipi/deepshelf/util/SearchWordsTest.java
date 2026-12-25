package it.unipi.deepshelf.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SearchWordsTest {

    @Test
    void splitsTheTextIntoSimpleWords() {
        assertThat(SearchWords.of("The Hunger Games")).containsExactly("the", "hunger", "games");
        assertThat(SearchWords.of("Les Misérables")).containsExactly("les", "miserables");
        assertThat(SearchWords.of("Thor (1966) #5: Thor!")).containsExactly("thor", "1966", "5");
        assertThat(SearchWords.of(" ?! ")).isEmpty();
        assertThat(SearchWords.of(null)).isEmpty();
    }
}

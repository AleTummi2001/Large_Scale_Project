package it.unipi.deepshelf.dataimport;

import it.unipi.deepshelf.DeepshelfApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/** Da eseguire una volta sola, se i libri sono stati importati prima della ricerca per parole. */
public class SearchWordsUpdateApplication {

    public static void main(String[] args) {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(DeepshelfApplication.class)
                .profiles("import")
                .run(args)) {
            context.getBean(SearchWordsUpdater.class).addMissingWords();
        }
    }
}

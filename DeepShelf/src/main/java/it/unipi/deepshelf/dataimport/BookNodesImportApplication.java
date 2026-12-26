package it.unipi.deepshelf.dataimport;

import it.unipi.deepshelf.DeepshelfApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/** Crea in Neo4j i nodi dei libri già presenti in MongoDB. Richiede la variabile NEO4J_PASSWORD. */
public class BookNodesImportApplication {

    public static void main(String[] args) {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(DeepshelfApplication.class)
                .web(WebApplicationType.NONE)
                .profiles("book-nodes")
                .run(args)) {
            context.getBean(BookNodesImporter.class).importNodes();
        }
    }
}

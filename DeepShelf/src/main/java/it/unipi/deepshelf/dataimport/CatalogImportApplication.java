package it.unipi.deepshelf.dataimport;

import java.io.IOException;

import it.unipi.deepshelf.DeepshelfApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

public class CatalogImportApplication {

    public static void main(String[] args) throws IOException {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(DeepshelfApplication.class)
                .profiles("import")
                .run(args)) {
            context.getBean(CatalogImporter.class).importCatalog();
        }
    }
}

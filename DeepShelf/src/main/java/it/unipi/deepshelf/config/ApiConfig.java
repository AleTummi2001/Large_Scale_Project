package it.unipi.deepshelf.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ApiConfig implements WebMvcConfigurer {

    public static final String API_PREFIX = "/api/v1";

    /** Aggiunge il prefisso a tutti i controller di DeepShelf: nei controller si scrive solo "/books". */
    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        configurer.addPathPrefix(API_PREFIX,
                HandlerTypePredicate.forBasePackage("it.unipi.deepshelf.controller"));
    }

    @Bean
    public OpenAPI deepShelfApi() {
        return new OpenAPI().info(new Info()
                .title("DeepShelf API")
                .version("v1")
                .description("Ricerca di libri e fumetti e social network per lettori"));
    }
}

package it.unipi.deepshelf.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import it.unipi.deepshelf.dto.RatingsResult;
import it.unipi.deepshelf.dto.UserPageDTO;
import it.unipi.deepshelf.service.UserPageService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users/{username}")
@Tag(name = "Utenti")
public class UserPageController {

    private final UserPageService userPageService;

    public UserPageController(UserPageService userPageService) {
        this.userPageService = userPageService;
    }

    @Operation(summary = "Pagina di un utente",
            description = "Nome, numero di libri nella shelf e di amici, ultimi libri votati (20) e ultimi condivisi.")
    @GetMapping
    public UserPageDTO getPage(@PathVariable String username) {
        return userPageService.getPage(username);
    }

    @Operation(summary = "Altri libri votati (show more)",
            description = "20 voti per volta, dal più recente.")
    @GetMapping("/ratings")
    public RatingsResult getRatings(@PathVariable String username,
            @Parameter(description = "Voti già mostrati: 20 per il primo show more, poi 40, 60...")
            @RequestParam(defaultValue = "0") int offset) {
        return userPageService.getRatings(username, offset);
    }
}

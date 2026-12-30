package it.unipi.deepshelf.config;

import it.unipi.deepshelf.repository.neo4j.UserNodeRepository;
import org.neo4j.driver.exceptions.Neo4jException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

/** All'avvio crea il vincolo di unicità su User.username. Se Neo4j non risponde l'applicazione parte lo stesso. */
@Component
public class UserNodeConstraintInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(UserNodeConstraintInitializer.class);

    private final UserNodeRepository userNodeRepository;

    public UserNodeConstraintInitializer(UserNodeRepository userNodeRepository) {
        this.userNodeRepository = userNodeRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            userNodeRepository.createConstraint();
        } catch (DataAccessException | Neo4jException exception) {
            log.warn("Vincolo di unicità su User.username non creato: {}", exception.getMessage());
        }
    }
}

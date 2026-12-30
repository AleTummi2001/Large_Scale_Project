package it.unipi.deepshelf.repository.neo4j;

import java.util.Map;

import it.unipi.deepshelf.model.neo4j.UserNode;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Repository;

@Repository
public class UserNodeRepository {

    private final Neo4jClient neo4jClient;

    public UserNodeRepository(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    public void createConstraint() {
        neo4jClient.query("""
                CREATE CONSTRAINT user_username IF NOT EXISTS
                FOR (u:User) REQUIRE u.username IS UNIQUE
                """).run();
    }

    /** Crea il nodo se non esiste; username e fullName sono immutabili, quindi un nodo esistente non cambia. */
    public void save(UserNode user) {
        neo4jClient.query("""
                MERGE (u:User {username: $username})
                ON CREATE SET u.fullName = $fullName
                """).bindAll(Map.of("username", user.username(), "fullName", user.fullName())).run();
    }

    public boolean exists(String username) {
        return neo4jClient.query("MATCH (u:User {username: $username}) RETURN count(u) > 0")
                .bind(username).to("username")
                .fetchAs(Boolean.class).one().orElse(false);
    }
}

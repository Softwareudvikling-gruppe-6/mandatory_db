package dk.kea.mandatorydb.neo4j;

import org.springframework.context.annotation.Profile;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

@Component
@Profile("neo4j")
public class Neo4jNumericIdAllocator {

    private final Neo4jClient neo4jClient;

    public Neo4jNumericIdAllocator(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    public int next(String name, String label, String property) {
        String query = """
                MERGE (sequence:IdSequence {name: $name})
                WITH sequence
                OPTIONAL MATCH (entity:%s)
                WITH sequence, coalesce(max(entity.%s), 0) AS importedMaximum
                SET sequence.value = CASE
                    WHEN coalesce(sequence.value, 0) < importedMaximum THEN importedMaximum + 1
                    ELSE coalesce(sequence.value, 0) + 1
                END
                RETURN sequence.value AS generatedId
                """.formatted(label, property);
        return neo4jClient.query(query)
                .bind(name).to("name")
                .fetchAs(Integer.class)
                .mappedBy((typeSystem, record) -> record.get("generatedId").asInt())
                .one()
                .orElseThrow(() -> new IllegalStateException("Could not allocate " + name + " ID"));
    }
}

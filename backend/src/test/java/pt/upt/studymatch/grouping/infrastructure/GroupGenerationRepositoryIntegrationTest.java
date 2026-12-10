package pt.upt.studymatch.grouping.infrastructure;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import pt.upt.studymatch.grouping.domain.AreaSnapshot;
import pt.upt.studymatch.grouping.domain.GroupGeneration;
import pt.upt.studymatch.grouping.domain.GroupMember;
import pt.upt.studymatch.grouping.domain.GroupingContext;
import pt.upt.studymatch.grouping.domain.StudentGroup;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs V11 with the real Flyway migrations on MySQL: a generation is read back with its order and snapshot. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
class GroupGenerationRepositoryIntegrationTest {

    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
        .withDatabaseName("studymatch_test")
        .withUsername("studymatch")
        .withPassword("studymatch-test-password");

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-29T10:00:00Z"), ZoneOffset.UTC);

    @Autowired
    private GroupGenerationRepository repository;

    @Autowired
    private GroupingContextRepository contextRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void registerMySqlProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    private GroupGeneration generation(Long contextId, Instant at) {
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM student ORDER BY id LIMIT 2", Long.class);
        List<AreaSnapshot> areas = List.of(new AreaSnapshot("PROG", "Programming", 80.0, 1.0),
            new AreaSnapshot("DB", "Databases", null, 0.0));
        // Members on purpose in reverse id order: the stored position must keep it.
        List<GroupMember> members = List.of(
            new GroupMember(ids.get(1), "N2", "Second", "Strongest in Programming.", areas),
            new GroupMember(ids.get(0), "N1", "First", "No data yet (cold start).", areas));
        StudentGroup group = new StudentGroup(1, 76.4, "Covers 1 of 2 areas.", areas, members);
        return new GroupGeneration(contextId, at, 42L, 76.4, null, List.of(group));
    }

    @Test
    void generationIsReadBackWithMemberOrderAndNullLevels() {
        Long contextId = contextRepository.save(new GroupingContext("Teams", null, null, 2L, CLOCK)).getId();
        Long id = repository.save(generation(contextId, CLOCK.instant())).getId();
        entityManager.flush();
        entityManager.clear();

        GroupGeneration read = repository.findByIdAndContextId(id, contextId).orElseThrow();

        StudentGroup group = read.getGroups().get(0);
        assertEquals(List.of("N2", "N1"), group.getMembers().stream().map(GroupMember::getStudentNumber).toList());
        assertNull(group.getAreas().get(1).getLevel(), "no data stays null, never 0 (R9)");
        assertNull(group.getMembers().get(0).getAreas().get(1).getLevel());
        assertEquals(42L, read.getSeed());
        assertTrue(repository.findByIdAndContextId(id, contextId + 1).isEmpty());
    }

    @Test
    void historyIsNewestFirst() {
        Long contextId = contextRepository.save(new GroupingContext("Teams", null, null, 2L, CLOCK)).getId();
        Long older = repository.save(generation(contextId, CLOCK.instant())).getId();
        Long newer = repository.save(generation(contextId, CLOCK.instant().plusSeconds(60))).getId();
        entityManager.flush();

        assertEquals(List.of(newer, older), repository.findByContextIdOrderByGeneratedAtDescIdDesc(contextId)
            .stream().map(GroupGeneration::getId).toList());
    }
}

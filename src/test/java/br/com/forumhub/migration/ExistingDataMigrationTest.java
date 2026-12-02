package br.com.forumhub.migration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves that data written with the original schema (migrations V1-V8) survives V9 and V10.
 * Uses its own Testcontainers MySQL and the Flyway API directly, so it never touches the local database
 * and does not depend on the Spring context.
 */
class ExistingDataMigrationTest {

    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0");

    private static final String ENUM_CATEGORY =
            "enum('PROGRAMMING','AI','FRONTEND','DATA','INNOVATION','MARKETING','DESIGN')";

    @BeforeAll
    static void startContainer() {
        MYSQL.start();
    }

    @Test
    void existingData_survivesMigrationToLatestVersion() throws Exception {
        // 1. Build the original schema (V1..V8) with the Flyway API and stop there.
        flyway().target(MigrationVersion.fromVersion("8")).load().migrate();

        // 2. Write rows in the Portuguese schema: every enum value, a user with a role, topics and replies.
        try (Connection connection = connection()) {
            for (String sql : LEGACY_ROWS) {
                execute(connection, sql);
            }
        }

        // 3. Migrate to the latest version (V9 and V10).
        flyway().load().migrate();

        // 4. Assert that the rows, values, relations and counts are all still there.
        try (Connection connection = connection()) {
            assertTablesRenamed(connection);
            assertEnumColumns(connection);
            assertForeignKeys(connection);
            assertCourses(connection);
            assertRolesAndUsers(connection);
            assertTopics(connection);
            assertReplies(connection);
        }
    }

    // ---------- legacy data (Portuguese schema, V1..V8) ----------

    private static final List<String> LEGACY_ROWS = List.of(
            """
            INSERT INTO cursos (nome, categoria) VALUES
                ('Java', 'PROGRAMACAO'),
                ('Machine Learning', 'IA'),
                ('Angular', 'FRONTEND'),
                ('Data Analysis', 'DADOS'),
                ('Innovation Lab', 'INOVACAO'),
                ('Growth', 'MARKETING'),
                ('UI Design', 'DESIGN')
            """,
            """
            INSERT INTO usuarios (email, senha, nome_completo, nome_usuario, mini_biografia, biografia, verificado, ativo) VALUES
                ('ana@example.com', 'hash-ana', 'Ana Silva', 'ana', 'dev', 'long bio', 1, 1),
                ('bob@example.com', 'hash-bob', 'Bob Souza', 'bob', NULL, NULL, 1, 0)
            """,
            """
            INSERT INTO usuarios (email, senha, nome_completo, nome_usuario, verificado, token, expiracao_token, ativo) VALUES
                ('carol@example.com', 'hash-carol', 'Carol Lima', 'carol', 0, 'token-carol', '2030-01-01 10:00:00', 0)
            """,
            """
            INSERT INTO usuarios_perfis (usuario_id, perfil_id) VALUES
                ((SELECT id FROM usuarios WHERE email = 'ana@example.com'), (SELECT id FROM perfis WHERE nome = 'ESTUDANTE')),
                ((SELECT id FROM usuarios WHERE email = 'bob@example.com'), (SELECT id FROM perfis WHERE nome = 'INSTRUTOR'))
            """,
            """
            INSERT INTO topicos (titulo, mensagem, categoria, data_criacao, status, aberto, quantidade_respostas, curso_id, autor_id) VALUES
                ('Java basics', 'How do I start?', 'PROGRAMACAO', '2024-01-01 10:00:00', 'NAO_RESPONDIDO', 1, 0,
                    (SELECT id FROM cursos WHERE nome = 'Java'), (SELECT id FROM usuarios WHERE nome_usuario = 'ana')),
                ('Neural nets', 'Question about layers', 'IA', '2024-01-02 11:00:00', 'RESPONDIDO', 1, 1,
                    (SELECT id FROM cursos WHERE nome = 'Machine Learning'), (SELECT id FROM usuarios WHERE nome_usuario = 'ana')),
                ('Hooks', 'Resolved question', 'FRONTEND', '2024-01-03 12:00:00', 'RESOLVIDO', 0, 1,
                    (SELECT id FROM cursos WHERE nome = 'Angular'), (SELECT id FROM usuarios WHERE nome_usuario = 'ana')),
                ('Pandas', 'Data frames', 'DADOS', '2024-01-04 13:00:00', 'NAO_RESPONDIDO', 1, 0,
                    (SELECT id FROM cursos WHERE nome = 'Data Analysis'), (SELECT id FROM usuarios WHERE nome_usuario = 'bob')),
                ('Roadmap', 'Where to go next', 'INOVACAO', '2024-01-05 14:00:00', 'NAO_RESPONDIDO', 1, 0,
                    (SELECT id FROM cursos WHERE nome = 'Innovation Lab'), (SELECT id FROM usuarios WHERE nome_usuario = 'ana')),
                ('Campaigns', 'Email funnels', 'MARKETING', '2024-01-06 15:00:00', 'NAO_RESPONDIDO', 1, 0,
                    (SELECT id FROM cursos WHERE nome = 'Growth'), (SELECT id FROM usuarios WHERE nome_usuario = 'bob')),
                ('Figma tips', 'Auto layout', 'DESIGN', '2024-01-07 16:00:00', 'NAO_RESPONDIDO', 1, 0,
                    NULL, (SELECT id FROM usuarios WHERE nome_usuario = 'bob'))
            """,
            """
            INSERT INTO respostas (mensagem, autor, data_criacao, solucao, topico_id) VALUES
                ('Try the official docs', 'bob', '2024-01-02 12:00:00', FALSE, (SELECT id FROM topicos WHERE titulo = 'Neural nets')),
                ('Use the accepted fix', 'bob', '2024-01-03 14:00:00', TRUE, (SELECT id FROM topicos WHERE titulo = 'Hooks'))
            """);

    // ---------- assertions ----------

    private static void assertTablesRenamed(Connection connection) throws Exception {
        Set<String> tables = new HashSet<>(strings(connection,
                "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE()"));
        assertThat(tables).contains("courses", "topics", "replies", "users", "roles", "users_roles");
        assertThat(tables).doesNotContain("cursos", "topicos", "respostas", "usuarios", "perfis", "usuarios_perfis");
    }

    private static void assertEnumColumns(Connection connection) throws Exception {
        assertThat(columnType(connection, "courses", "category")).isEqualTo(ENUM_CATEGORY);
        assertThat(columnType(connection, "topics", "category")).isEqualTo(ENUM_CATEGORY);
        assertThat(columnType(connection, "topics", "status")).isEqualTo("enum('UNANSWERED','ANSWERED','SOLVED')");
        // NOT NULL is kept on every enum column that V10 rebuilt.
        assertThat(nullable(connection, "courses", "category")).isEqualTo("NO");
        assertThat(nullable(connection, "topics", "category")).isEqualTo("NO");
        assertThat(nullable(connection, "topics", "status")).isEqualTo("NO");
    }

    private static void assertForeignKeys(Connection connection) throws Exception {
        Set<String> constraints = new HashSet<>(strings(connection,
                "SELECT constraint_name FROM information_schema.table_constraints "
                        + "WHERE constraint_type = 'FOREIGN KEY' AND table_schema = DATABASE()"));
        assertThat(constraints).contains("fk_topic_course", "fk_topic_author", "fk_reply_topic",
                "fk_users_roles_user", "fk_users_roles_role");
    }

    private static void assertCourses(Connection connection) throws Exception {
        Map<String, String> courses = new HashMap<>();
        try (ResultSet rs = query(connection, "SELECT name, category FROM courses")) {
            while (rs.next()) {
                courses.put(rs.getString("name"), rs.getString("category"));
            }
        }
        assertThat(count(connection, "courses")).isEqualTo(7);
        assertThat(courses).isEqualTo(Map.of(
                "Java", "PROGRAMMING",
                "Machine Learning", "AI",
                "Angular", "FRONTEND",
                "Data Analysis", "DATA",
                "Innovation Lab", "INNOVATION",
                "Growth", "MARKETING",
                "UI Design", "DESIGN"));
    }

    private static void assertRolesAndUsers(Connection connection) throws Exception {
        // Role ids were seeded by V8 and must not change; only the names are translated.
        assertThat(strings(connection, "SELECT name FROM roles ORDER BY id"))
                .containsExactly("STUDENT", "INSTRUCTOR", "MODERATOR", "ADMIN");
        assertThat(count(connection, "roles")).isEqualTo(4);

        assertThat(count(connection, "users")).isEqualTo(3);
        try (ResultSet rs = query(connection, """
                SELECT email, password, full_name, nickname, short_biography, biography, verified, active,
                       verification_token, verification_token_expires_at
                FROM users WHERE nickname = 'ana'""")) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getString("email")).isEqualTo("ana@example.com");
            assertThat(rs.getString("password")).isEqualTo("hash-ana");
            assertThat(rs.getString("full_name")).isEqualTo("Ana Silva");
            assertThat(rs.getString("short_biography")).isEqualTo("dev");
            assertThat(rs.getString("biography")).isEqualTo("long bio");
            assertThat(rs.getBoolean("verified")).isTrue();
            assertThat(rs.getBoolean("active")).isTrue();
            assertThat(rs.getString("verification_token")).isNull();
            assertThat(rs.getTimestamp("verification_token_expires_at")).isNull();
        }
        try (ResultSet rs = query(connection, "SELECT active, verified FROM users WHERE nickname = 'bob'")) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getBoolean("active")).isFalse();
            assertThat(rs.getBoolean("verified")).isTrue();
        }
        try (ResultSet rs = query(connection, """
                SELECT verification_token, verification_token_expires_at, verified, active
                FROM users WHERE nickname = 'carol'""")) {
            assertThat(rs.next()).isTrue();
            assertThat(rs.getString("verification_token")).isEqualTo("token-carol");
            assertThat(rs.getTimestamp("verification_token_expires_at")).isEqualTo(Timestamp.valueOf("2030-01-01 10:00:00"));
            assertThat(rs.getBoolean("verified")).isFalse();
            assertThat(rs.getBoolean("active")).isFalse();
        }

        // Relations: user -> role.
        Map<String, String> userRoles = new HashMap<>();
        try (ResultSet rs = query(connection, """
                SELECT u.nickname, r.name FROM users_roles ur
                JOIN users u ON u.id = ur.user_id
                JOIN roles r ON r.id = ur.role_id""")) {
            while (rs.next()) {
                userRoles.put(rs.getString("nickname"), rs.getString("name"));
            }
        }
        assertThat(count(connection, "users_roles")).isEqualTo(2);
        assertThat(userRoles).isEqualTo(Map.of("ana", "STUDENT", "bob", "INSTRUCTOR"));
    }

    private static void assertTopics(Connection connection) throws Exception {
        assertThat(count(connection, "topics")).isEqualTo(7);

        // title -> {category, status, open, reply_count, course, author, created_at}
        assertTopic(connection, "Java basics", "PROGRAMMING", "UNANSWERED", true, 0, "Java", "ana", "2024-01-01 10:00:00");
        assertTopic(connection, "Neural nets", "AI", "ANSWERED", true, 1, "Machine Learning", "ana", "2024-01-02 11:00:00");
        assertTopic(connection, "Hooks", "FRONTEND", "SOLVED", false, 1, "Angular", "ana", "2024-01-03 12:00:00");
        assertTopic(connection, "Pandas", "DATA", "UNANSWERED", true, 0, "Data Analysis", "bob", "2024-01-04 13:00:00");
        assertTopic(connection, "Roadmap", "INNOVATION", "UNANSWERED", true, 0, "Innovation Lab", "ana", "2024-01-05 14:00:00");
        assertTopic(connection, "Campaigns", "MARKETING", "UNANSWERED", true, 0, "Growth", "bob", "2024-01-06 15:00:00");
        assertTopic(connection, "Figma tips", "DESIGN", "UNANSWERED", true, 0, null, "bob", "2024-01-07 16:00:00");
    }

    private static void assertReplies(Connection connection) throws Exception {
        assertThat(count(connection, "replies")).isEqualTo(2);

        Map<String, Object> docs = new HashMap<>();
        try (ResultSet rs = query(connection, """
                SELECT r.message, r.author, r.solution, r.created_at, t.title
                FROM replies r JOIN topics t ON t.id = r.topic_id""")) {
            while (rs.next()) {
                docs.put(rs.getString("message"), rs.getString("title"));
                assertThat(rs.getString("author")).isEqualTo("bob");
                if (rs.getString("title").equals("Hooks")) {
                    assertThat(rs.getBoolean("solution")).isTrue();
                    assertThat(rs.getTimestamp("created_at")).isEqualTo(Timestamp.valueOf("2024-01-03 14:00:00"));
                } else {
                    assertThat(rs.getBoolean("solution")).isFalse();
                    assertThat(rs.getTimestamp("created_at")).isEqualTo(Timestamp.valueOf("2024-01-02 12:00:00"));
                }
            }
        }
        assertThat(docs).isEqualTo(Map.of(
                "Try the official docs", "Neural nets",
                "Use the accepted fix", "Hooks"));
    }

    private static void assertTopic(Connection connection, String title, String category, String status, boolean open,
                                    int replyCount, String course, String author, String createdAt) throws Exception {
        try (ResultSet rs = query(connection, """
                SELECT t.category, t.status, t.open, t.reply_count, t.created_at, c.name AS course, u.nickname AS author
                FROM topics t
                LEFT JOIN courses c ON c.id = t.course_id
                JOIN users u ON u.id = t.author_id
                WHERE t.title = '%s'""".formatted(title))) {
            assertThat(rs.next()).as("topic '%s' exists", title).isTrue();
            assertThat(rs.getString("category")).isEqualTo(category);
            assertThat(rs.getString("status")).isEqualTo(status);
            assertThat(rs.getBoolean("open")).isEqualTo(open);
            assertThat(rs.getInt("reply_count")).isEqualTo(replyCount);
            assertThat(rs.getString("course")).isEqualTo(course);
            assertThat(rs.getString("author")).isEqualTo(author);
            assertThat(rs.getTimestamp("created_at")).isEqualTo(Timestamp.valueOf(createdAt));
        }
    }

    // ---------- helpers ----------

    private static FluentConfiguration flyway() {
        return Flyway.configure().dataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
    }

    private static Connection connection() throws Exception {
        return DriverManager.getConnection(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
    }

    private static void execute(Connection connection, String sql) throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private static ResultSet query(Connection connection, String sql) throws Exception {
        return connection.createStatement().executeQuery(sql);
    }

    private static List<String> strings(Connection connection, String sql) throws Exception {
        List<String> values = new java.util.ArrayList<>();
        try (ResultSet rs = query(connection, sql)) {
            while (rs.next()) {
                values.add(rs.getString(1));
            }
        }
        return values;
    }

    private static int count(Connection connection, String table) throws Exception {
        try (ResultSet rs = query(connection, "SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static String columnType(Connection connection, String table, String column) throws Exception {
        return singleString(connection, "SELECT column_type FROM information_schema.columns "
                + "WHERE table_schema = DATABASE() AND table_name = '" + table + "' AND column_name = '" + column + "'");
    }

    private static String nullable(Connection connection, String table, String column) throws Exception {
        return singleString(connection, "SELECT is_nullable FROM information_schema.columns "
                + "WHERE table_schema = DATABASE() AND table_name = '" + table + "' AND column_name = '" + column + "'");
    }

    private static String singleString(Connection connection, String sql) throws Exception {
        try (ResultSet rs = query(connection, sql)) {
            assertThat(rs.next()).isTrue();
            return rs.getString(1);
        }
    }
}

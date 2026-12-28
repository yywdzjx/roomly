package com.roomly.room;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.PreparedStatement;
import java.sql.Statement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RoomApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void cleanRooms() {
        jdbc.update("DELETE FROM booking");
        jdbc.update("DELETE FROM room");
    }

    @Test
    void listsOnlyActiveRoomsByDefault() throws Exception {
        long firstId = insertRoom("3F-301", 8, "3F 东侧", "靠窗，有白板", true);
        long secondId = insertRoom("3F-302", 4, "3F 东侧", null, true);
        insertRoom("5F-501", 12, "5F 中庭", "大会议室", false);

        mockMvc.perform(get("/api/rooms"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(firstId))
                .andExpect(jsonPath("$[0].name").value("3F-301"))
                .andExpect(jsonPath("$[0].capacity").value(8))
                .andExpect(jsonPath("$[0].location").value("3F 东侧"))
                .andExpect(jsonPath("$[0].description").value("靠窗，有白板"))
                .andExpect(jsonPath("$[0].active").value(true))
                .andExpect(jsonPath("$[1].id").value(secondId))
                .andExpect(jsonPath("$[1].name").value("3F-302"))
                .andExpect(jsonPath("$[1].capacity").value(4))
                .andExpect(jsonPath("$[1].active").value(true));
    }

    @Test
    void listsInactiveRoomsWhenIncludeInactiveIsTrue() throws Exception {
        long firstId = insertRoom("3F-301", 8, "3F 东侧", null, true);
        long inactiveId = insertRoom("5F-501", 12, "5F 中庭", null, false);

        mockMvc.perform(get("/api/rooms").param("includeInactive", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(firstId))
                .andExpect(jsonPath("$[1].id").value(inactiveId))
                .andExpect(jsonPath("$[1].active").value(false));
    }

    @Test
    void getsRoomById() throws Exception {
        long id = insertRoom("3F-301", 8, "3F 东侧", "靠窗，有白板", true);

        mockMvc.perform(get("/api/rooms/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("3F-301"))
                .andExpect(jsonPath("$.capacity").value(8))
                .andExpect(jsonPath("$.location").value("3F 东侧"))
                .andExpect(jsonPath("$.description").value("靠窗，有白板"))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void returnsProblemDetailWhenRoomNotFound() throws Exception {
        mockMvc.perform(get("/api/rooms/{id}", 999999))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.type").value("about:blank"))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("会议室不存在"))
                .andExpect(jsonPath("$.instance").value("/api/rooms/999999"))
                .andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"));
    }

    @Test
    void createsRoom() throws Exception {
        String body = """
                {"name":"4F-401","capacity":10,"location":"4F 西侧","description":"新装修"}
                """;

        mockMvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("4F-401"))
                .andExpect(jsonPath("$.capacity").value(10))
                .andExpect(jsonPath("$.location").value("4F 西侧"))
                .andExpect(jsonPath("$.description").value("新装修"))
                .andExpect(jsonPath("$.active").value(true));

        Long createdId = jdbc.queryForObject("SELECT id FROM room WHERE name = ?", Long.class, "4F-401");
        mockMvc.perform(get("/api/rooms"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(createdId))
                .andExpect(jsonPath("$[0].name").value("4F-401"));
    }

    @Test
    void rejectsBlankRoomName() throws Exception {
        String body = """
                {"name":"  ","capacity":8,"location":"3F 东侧"}
                """;

        mockMvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.instance").value("/api/rooms"))
                .andExpect(jsonPath("$.fields.name").value("名称不能为空"));

        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM room", Integer.class);
        assertEquals(0, count);
    }

    @Test
    void rejectsNonPositiveCapacity() throws Exception {
        for (int capacity : new int[] {0, -3}) {
            String body = """
                    {"name":"4F-401","capacity":%d,"location":"4F 西侧"}
                    """.formatted(capacity);

            mockMvc.perform(post("/api/rooms")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.fields.capacity").value("容量必须为正整数"));
        }
    }

    @Test
    void rejectsBlankLocation() throws Exception {
        String body = """
                {"name":"4F-401","capacity":10,"location":"   "}
                """;

        mockMvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields.location").value("位置不能为空"));
    }

    @Test
    void rejectsDuplicateRoomName() throws Exception {
        insertRoom("3F-301", 8, "3F 东侧", null, true);
        String body = """
                {"name":"3F-301","capacity":6,"location":"2F 西侧"}
                """;

        mockMvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ROOM_NAME_DUPLICATE"))
                .andExpect(jsonPath("$.detail").value("会议室名称已存在"));

        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM room", Integer.class));
    }

    @Test
    void updatesRoom() throws Exception {
        long id = insertRoom("3F-301", 8, "3F 东侧", "旧描述", true);
        String body = """
                {"name":"3F-301A","capacity":10,"location":"3F 西侧","description":"新描述"}
                """;

        mockMvc.perform(put("/api/rooms/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("3F-301A"))
                .andExpect(jsonPath("$.capacity").value(10))
                .andExpect(jsonPath("$.location").value("3F 西侧"))
                .andExpect(jsonPath("$.description").value("新描述"))
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(get("/api/rooms/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("3F-301A"))
                .andExpect(jsonPath("$.capacity").value(10))
                .andExpect(jsonPath("$.location").value("3F 西侧"));
    }

    @Test
    void updatesInactiveRoomWithoutReactivatingIt() throws Exception {
        long id = insertRoom("5F-501", 12, "5F 中庭", null, false);
        String body = """
                {"name":"5F-501","capacity":14,"location":"5F 中庭","description":"扩容"}
                """;

        mockMvc.perform(put("/api/rooms/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capacity").value(14))
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void returnsNotFoundWhenUpdatingMissingRoom() throws Exception {
        String body = """
                {"name":"3F-301","capacity":8,"location":"3F 东侧"}
                """;

        mockMvc.perform(put("/api/rooms/{id}", 999999)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"));
    }

    @Test
    void rejectsRenamingToAnotherRoomsName() throws Exception {
        long id = insertRoom("3F-301", 8, "3F 东侧", null, true);
        insertRoom("3F-302", 4, "3F 东侧", null, true);
        String body = """
                {"name":"3F-302","capacity":8,"location":"3F 东侧"}
                """;

        mockMvc.perform(put("/api/rooms/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_NAME_DUPLICATE"));

        assertEquals("3F-301", jdbc.queryForObject("SELECT name FROM room WHERE id = ?", String.class, id));
    }

    @Test
    void allowsKeepingOwnNameWhenUpdating() throws Exception {
        long id = insertRoom("3F-301", 8, "3F 东侧", null, true);
        String body = """
                {"name":"3F-301","capacity":9,"location":"3F 东侧"}
                """;

        mockMvc.perform(put("/api/rooms/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("3F-301"))
                .andExpect(jsonPath("$.capacity").value(9));
    }

    @Test
    void deactivatesRoomIdempotently() throws Exception {
        long id = insertRoom("3F-301", 8, "3F 东侧", null, true);
        long otherId = insertRoom("3F-302", 4, "3F 东侧", null, true);

        mockMvc.perform(post("/api/rooms/{id}/deactivate", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(post("/api/rooms/{id}/deactivate", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/rooms"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(otherId));
        mockMvc.perform(get("/api/rooms").param("includeInactive", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void returnsNotFoundWhenDeactivatingMissingRoom() throws Exception {
        mockMvc.perform(post("/api/rooms/{id}/deactivate", 999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"));
    }

    @Test
    void activatesRoomIdempotently() throws Exception {
        long id = insertRoom("5F-501", 12, "5F 中庭", null, false);

        mockMvc.perform(post("/api/rooms/{id}/activate", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.active").value(true));
        mockMvc.perform(post("/api/rooms/{id}/activate", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(get("/api/rooms"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(id));
    }

    @Test
    void returnsNotFoundWhenActivatingMissingRoom() throws Exception {
        mockMvc.perform(post("/api/rooms/{id}/activate", 999999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ROOM_NOT_FOUND"));
    }

    @Test
    void doesNotSupportDeletingRooms() throws Exception {
        long id = insertRoom("3F-301", 8, "3F 东侧", null, true);

        mockMvc.perform(delete("/api/rooms/{id}", id))
                .andExpect(status().isMethodNotAllowed());

        mockMvc.perform(get("/api/rooms/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("3F-301"));
    }

    @Test
    void rejectsOverlongRoomName() throws Exception {
        String body = """
                {"name":"%s","capacity":8,"location":"3F 东侧"}
                """.formatted("N".repeat(101));

        mockMvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields.name").value("名称不能超过 100 字"));
    }

    @Test
    void returnsProblemDetailForMalformedRequestBody() throws Exception {
        mockMvc.perform(post("/api/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"4F-401","capacity":"abc","location":"4F 西侧"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.instance").value("/api/rooms"));
    }

    @Test
    void returnsProblemDetailForNonNumericRoomId() throws Exception {
        mockMvc.perform(get("/api/rooms/{id}", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.instance").value("/api/rooms/abc"));
    }

    private long insertRoom(String name, int capacity, String location, String description, boolean active) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO room (name, capacity, location, description, active) VALUES (?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, name);
            ps.setInt(2, capacity);
            ps.setString(3, location);
            ps.setString(4, description);
            ps.setBoolean(5, active);
            return ps;
        }, keyHolder);
        return keyHolder.getKey().longValue();
    }
}

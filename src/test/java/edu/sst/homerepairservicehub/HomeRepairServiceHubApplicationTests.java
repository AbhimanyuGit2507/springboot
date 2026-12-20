package edu.sst.homerepairservicehub;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:lab2testdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@Transactional
class HomeRepairServiceHubApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void emptyListsReturn200WithEmptyArrays() throws Exception {
        mockMvc.perform(get("/api/profiles"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/profiles/search").param("tag", "north-district"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings/search").param("tag", "plumbing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void customerProfileCrudValidationConflictAndTagSearch() throws Exception {
        String samPayload = """
                {
                  "name": "Sam Patel",
                  "email": "sam@example.test",
                  "description": "Customer in North District",
                  "tags": ["north-district", "North-District"]
                }
                """;

        // Create profile (201 Created, duplicate tag deduplicated, no entity leak)
        String createdBody = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(samPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Sam Patel"))
                .andExpect(jsonPath("$.email").value("sam@example.test"))
                .andExpect(jsonPath("$.description").value("Customer in North District"))
                .andExpect(jsonPath("$.tags", contains("north-district")))
                .andExpect(jsonPath("$.createdAt").exists())
                .andExpect(jsonPath("$.updatedAt").exists())
                .andExpect(jsonPath("$.repairRequests").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        Long samId = JsonPath.<Number>read(createdBody, "$.id").longValue();
        String originalCreatedAt = JsonPath.read(createdBody, "$.createdAt");

        // Duplicate email (case-insensitive) -> 409 Conflict
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Other Sam",
                                  "email": "SAM@EXAMPLE.TEST",
                                  "description": "Duplicate email check",
                                  "tags": ["south-district"]
                                }
                                """))
                .andExpect(status().isConflict());

        // Mixed-case complete tag search -> matches once
        mockMvc.perform(get("/api/profiles/search").param("tag", "NORTH-DISTRICT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(samId));

        // Partial tag search -> no match (empty array)
        mockMvc.perform(get("/api/profiles/search").param("tag", "north"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // PATCH with one field + explicit null -> preserves untouched & null fields
        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sam R. Patel",
                                  "email": null,
                                  "description": null,
                                  "tags": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(samId))
                .andExpect(jsonPath("$.name").value("Sam R. Patel"))
                .andExpect(jsonPath("$.email").value("sam@example.test"))
                .andExpect(jsonPath("$.description").value("Customer in North District"))
                .andExpect(jsonPath("$.tags", contains("north-district")));

        // PUT replaces full editable state while keeping id and createdAt
        mockMvc.perform(put("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sam Patel",
                                  "email": "sam.patel@example.test",
                                  "description": "Moved to West District",
                                  "tags": ["west-district", "apartment"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(samId))
                .andExpect(jsonPath("$.email").value("sam.patel@example.test"))
                .andExpect(jsonPath("$.description").value("Moved to West District"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("apartment", "west-district")))
                .andExpect(jsonPath("$.createdAt").value(originalCreatedAt));

        // Missing ID -> 404, invalid input -> 400
        mockMvc.perform(get("/api/profiles/{id}", 99999L))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \",\"email\":\"not-an-email\",\"description\":\"hi\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/profiles/search").param("tag", "   "))
                .andExpect(status().isBadRequest());
    }

    @Test
    void repairRequestCrudOwnerLookupAndTagSearch() throws Exception {
        String samBody = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Sam Patel",
                                  "email": "sam@example.test",
                                  "description": "Customer in North District",
                                  "tags": ["north-district"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long samId = JsonPath.<Number>read(samBody, "$.id").longValue();

        String mayaBody = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Maya Rao",
                                  "email": "maya@example.test",
                                  "description": "Customer in East District",
                                  "tags": ["east-district"]
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long mayaId = JsonPath.<Number>read(mayaBody, "$.id").longValue();

        // Owner exists with no listings -> 200 []
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", mayaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Unknown owner -> 404 on both create and by-owner lookup
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Broken hinge",
                                  "description": "Cabinet door hinge snapped",
                                  "tags": ["carpentry"],
                                  "ownerId": 99999
                                }
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", 99999L))
                .andExpect(status().isNotFound());

        // Create listing under Sam Patel
        String listingBody = mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Leaking kitchen tap",
                                  "description": "Kitchen tap leaks at the base",
                                  "tags": ["plumbing"],
                                  "ownerId": %d
                                }
                                """.formatted(samId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Leaking kitchen tap"))
                .andExpect(jsonPath("$.description").value("Kitchen tap leaks at the base"))
                .andExpect(jsonPath("$.tags", contains("plumbing")))
                .andExpect(jsonPath("$.ownerId").value(samId))
                .andExpect(jsonPath("$.ownerName").value("Sam Patel"))
                .andExpect(jsonPath("$.owner").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        Long listingId = JsonPath.<Number>read(listingBody, "$.id").longValue();

        // Mixed-case complete-tag search
        mockMvc.perform(get("/api/listings/search").param("tag", "PlUmBiNg"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(listingId));

        // Partial tag does not match
        mockMvc.perform(get("/api/listings/search").param("tag", "plumb"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Lookup by owner returns listing
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", samId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].ownerId").value(samId));

        // PATCH updates title only; explicit null keeps description/tags/ownerId
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Leaking kitchen faucet",
                                  "description": null,
                                  "tags": null,
                                  "ownerId": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Leaking kitchen faucet"))
                .andExpect(jsonPath("$.description").value("Kitchen tap leaks at the base"))
                .andExpect(jsonPath("$.tags", contains("plumbing")))
                .andExpect(jsonPath("$.ownerId").value(samId));

        // PUT replaces full editable state
        mockMvc.perform(put("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Replace kitchen mixer",
                                  "description": "Full mixer replacement needed",
                                  "tags": ["plumbing", "kitchen"],
                                  "ownerId": %d
                                }
                                """.formatted(mayaId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(listingId))
                .andExpect(jsonPath("$.title").value("Replace kitchen mixer"))
                .andExpect(jsonPath("$.ownerId").value(mayaId))
                .andExpect(jsonPath("$.ownerName").value("Maya Rao"))
                .andExpect(jsonPath("$.tags", containsInAnyOrder("kitchen", "plumbing")));

        // Verify ownership transfer reflected in by-owner query
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", samId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", mayaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Invalid input (blank tag) -> 400
        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Test",
                                  "description": "Desc",
                                  "tags": [" "],
                                  "ownerId": %d
                                }
                                """.formatted(samId)))
                .andExpect(status().isBadRequest());
    }
}


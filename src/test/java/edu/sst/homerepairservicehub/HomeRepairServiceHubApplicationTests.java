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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:lab3testdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@Transactional
class HomeRepairServiceHubApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void emptyPaginatedResponsesHaveTotalPagesZeroAndFirstLastTrue() throws Exception {
        for (String path : new String[]{
                "/api/profiles",
                "/api/profiles?page=5&size=10",
                "/api/profiles/search?tag=north-district",
                "/api/profiles/search?tag=north-district&page=3&size=5",
                "/api/listings",
                "/api/listings/search?tag=plumbing"
        }) {
            mockMvc.perform(get(path))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(0)))
                    .andExpect(jsonPath("$.totalElements").value(0))
                    .andExpect(jsonPath("$.totalPages").value(0))
                    .andExpect(jsonPath("$.first").value(true))
                    .andExpect(jsonPath("$.last").value(true));
        }
    }

    @Test
    void customerProfileCrudValidationPatchNullAndPagination() throws Exception {
        String samPayload = """
                {
                  "name": "Sam Patel",
                  "email": "sam@example.test",
                  "description": "Customer in North District",
                  "tags": ["north-district", "North-District"]
                }
                """;

        // Create (201, deduplicated tag)
        String createdBody = mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(samPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Sam Patel"))
                .andExpect(jsonPath("$.email").value("sam@example.test"))
                .andExpect(jsonPath("$.tags", contains("north-district")))
                .andExpect(jsonPath("$.repairRequests").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        Long samId = JsonPath.<Number>read(createdBody, "$.id").longValue();
        String originalCreatedAt = JsonPath.read(createdBody, "$.createdAt");

        // Duplicate email (case-insensitive) -> 409 Conflict with ErrorResponse shape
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
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.path").value("/api/profiles"))
                .andExpect(jsonPath("$.errors").isMap());

        // Empty PATCH {} is a valid no-op
        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sam Patel"))
                .andExpect(jsonPath("$.email").value("sam@example.test"))
                .andExpect(jsonPath("$.tags", contains("north-district")));

        // PATCH with explicit null for required details -> 400 and leaves record unchanged
        for (String badPatch : new String[]{
                "{\"name\":null}",
                "{\"email\":null}",
                "{\"description\":null}",
                "{\"tags\":null}",
                "{\"name\":\"Sam R. Patel\",\"email\":null}"
        }) {
            mockMvc.perform(patch("/api/profiles/{id}", samId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badPatch))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }
        mockMvc.perform(get("/api/profiles/{id}", samId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sam Patel"))
                .andExpect(jsonPath("$.email").value("sam@example.test"));

        // PATCH single omitted-safe field preserves rest
        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Sam R. Patel\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Sam R. Patel"))
                .andExpect(jsonPath("$.email").value("sam@example.test"))
                .andExpect(jsonPath("$.description").value("Customer in North District"))
                .andExpect(jsonPath("$.tags", contains("north-district")));

        // PATCH tags: [] clears tags
        mockMvc.perform(patch("/api/profiles/{id}", samId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tags\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags", hasSize(0)));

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
                .andExpect(jsonPath("$.tags", containsInAnyOrder("apartment", "west-district")))
                .andExpect(jsonPath("$.createdAt").value(originalCreatedAt));

        // Add two more profiles to verify pagination ordering & out-of-range page
        for (int i = 2; i <= 3; i++) {
            mockMvc.perform(post("/api/profiles")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "name": "Profile %d",
                                      "email": "profile%d@example.test",
                                      "description": "Customer in West District",
                                      "tags": ["west-district"]
                                    }
                                    """.formatted(i, i)))
                    .andExpect(status().isCreated());
        }

        mockMvc.perform(get("/api/profiles").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get("/api/profiles/search").param("tag", "WEST-DISTRICT").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));

        // Out-of-range page returns empty content with accurate totals
        mockMvc.perform(get("/api/profiles").param("page", "5").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));

        // Trimmed-length validation failures & missing tags array
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": " a ",
                                  "email": "short@example.test",
                                  "description": "Valid description",
                                  "tags": []
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Missing Tags",
                                  "email": "missingtags@example.test",
                                  "description": "Valid description"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.tags").exists());

        // > 10 tags rejected
        mockMvc.perform(post("/api/profiles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Too Many Tags",
                                  "email": "manytags@example.test",
                                  "description": "Valid description",
                                  "tags": ["t1","t2","t3","t4","t5","t6","t7","t8","t9","t10","t11"]
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Invalid path/query params -> 400; malformed JSON -> 400; missing ID -> 404; wrong HTTP method -> 405
        mockMvc.perform(get("/api/profiles/0")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/profiles/-1")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/profiles/abc")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/profiles?page=-1")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/profiles?size=0")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/profiles?size=101")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/profiles/search")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/profiles/search?tag=   ")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/profiles/99999")).andExpect(status().isNotFound());
        mockMvc.perform(post("/api/profiles").contentType(MediaType.APPLICATION_JSON).content("{bad json"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/profiles/" + samId)).andExpect(status().isMethodNotAllowed());
    }

    @Test
    void repairRequestCrudValidationPaginationAndOwnerLookup() throws Exception {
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

        // Syntactically valid unknown owner -> 404 (not empty page!)
        mockMvc.perform(get("/api/listings/by-owner/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // Invalid ownerId -> 400
        mockMvc.perform(get("/api/listings/by-owner/0")).andExpect(status().isBadRequest());

        // Existing owner with zero listings -> 200 empty page (first=true, last=true)
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", mayaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        // Create two plumbing listings under Sam Patel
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
                .andExpect(jsonPath("$.ownerId").value(samId))
                .andExpect(jsonPath("$.ownerName").value("Sam Patel"))
                .andReturn().getResponse().getContentAsString();
        Long listingId = JsonPath.<Number>read(listingBody, "$.id").longValue();

        mockMvc.perform(post("/api/listings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Clogged bathroom drain",
                                  "description": "Drain empties very slowly",
                                  "tags": ["plumbing", "bathroom"],
                                  "ownerId": %d
                                }
                                """.formatted(samId)))
                .andExpect(status().isCreated());

        // Paginated search by tag (case-insensitive distinct)
        mockMvc.perform(get("/api/listings/search").param("tag", "PlUmBiNg").param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        // Partial tag does not match
        mockMvc.perform(get("/api/listings/search").param("tag", "plumb"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));

        // Paginated by-owner lookup
        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", samId).param("page", "0").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(true));

        // PATCH explicit null rejected (400)
        for (String badPatch : new String[]{
                "{\"title\":null}",
                "{\"description\":null}",
                "{\"tags\":null}",
                "{\"ownerId\":null}"
        }) {
            mockMvc.perform(patch("/api/listings/{id}", listingId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badPatch))
                    .andExpect(status().isBadRequest());
        }

        // Empty PATCH {} is valid no-op
        mockMvc.perform(patch("/api/listings/{id}", listingId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Leaking kitchen tap"));

        // PUT replaces full editable state and transfers owner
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
                .andExpect(jsonPath("$.ownerId").value(mayaId))
                .andExpect(jsonPath("$.ownerName").value("Maya Rao"));

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", samId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(get("/api/listings/by-owner/{ownerId}", mayaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }
}

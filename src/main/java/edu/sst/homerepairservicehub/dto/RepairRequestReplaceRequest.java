package edu.sst.homerepairservicehub.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public class RepairRequestReplaceRequest {

    @NotBlank(message = "title is required and must not be blank")
    @Size(min = 2, max = 100, message = "title must be between 2 and 100 characters")
    private String title;

    @NotBlank(message = "description is required and must not be blank")
    @Size(min = 5, max = 1000, message = "description must be between 5 and 1000 characters")
    private String description;

    @NotNull(message = "tags array is required")
    @Size(max = 10, message = "tags must contain at most 10 entries")
    private List<@NotBlank(message = "tag must not be blank") @Size(min = 1, max = 40, message = "tag must be between 1 and 40 characters") String> tags;

    @NotNull(message = "ownerId is required")
    @Positive(message = "ownerId must be a positive integer")
    private Long ownerId;

    public RepairRequestReplaceRequest() {
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
    }
}

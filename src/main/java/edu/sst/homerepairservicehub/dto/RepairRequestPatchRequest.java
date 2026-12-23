package edu.sst.homerepairservicehub.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Partial update payload for RepairRequest.
 * Omitted fields leave existing values unchanged.
 * Explicit null values for title, description, tags, or ownerId are rejected with HTTP 400.
 * Supplying [] for tags clears existing tags. An empty object {} is a valid no-op.
 */
public class RepairRequestPatchRequest {

    @Size(min = 2, max = 100, message = "title must be between 2 and 100 characters")
    private String title;

    @Size(min = 5, max = 1000, message = "description must be between 5 and 1000 characters")
    private String description;

    @Size(max = 10, message = "tags must contain at most 10 entries")
    private List<@NotBlank(message = "tag must not be blank") @Size(min = 1, max = 40, message = "tag must be between 1 and 40 characters") String> tags;

    @Positive(message = "ownerId must be a positive integer")
    private Long ownerId;

    @JsonIgnore
    private boolean titleProvided;

    @JsonIgnore
    private boolean descriptionProvided;

    @JsonIgnore
    private boolean tagsProvided;

    @JsonIgnore
    private boolean ownerIdProvided;

    public RepairRequestPatchRequest() {
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
        this.titleProvided = true;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
        this.descriptionProvided = true;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
        this.tagsProvided = true;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(Long ownerId) {
        this.ownerId = ownerId;
        this.ownerIdProvided = true;
    }

    public boolean isTitleProvided() {
        return titleProvided;
    }

    public boolean isDescriptionProvided() {
        return descriptionProvided;
    }

    public boolean isTagsProvided() {
        return tagsProvided;
    }

    public boolean isOwnerIdProvided() {
        return ownerIdProvided;
    }
}

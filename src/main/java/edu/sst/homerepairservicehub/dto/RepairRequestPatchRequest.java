package edu.sst.homerepairservicehub.dto;

import java.util.List;

/**
 * Partial update payload for RepairRequest.
 * Omitted fields and explicit null values leave the stored value unchanged.
 */
public class RepairRequestPatchRequest {

    private String title;
    private String description;
    private List<String> tags;
    private Long ownerId;

    public RepairRequestPatchRequest() {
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


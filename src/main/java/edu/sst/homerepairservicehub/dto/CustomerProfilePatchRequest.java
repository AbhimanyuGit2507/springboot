package edu.sst.homerepairservicehub.dto;

import java.util.List;

/**
 * Partial update payload for CustomerProfile.
 * Omitted fields and explicit null values leave the stored value unchanged.
 */
public class CustomerProfilePatchRequest {

    private String name;
    private String email;
    private String description;
    private List<String> tags;

    public CustomerProfilePatchRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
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
}


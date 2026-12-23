package edu.sst.homerepairservicehub.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Partial update payload for CustomerProfile.
 * Omitted fields leave existing values unchanged.
 * Explicit null values for name, email, description, or tags are rejected with HTTP 400.
 * Supplying [] for tags clears existing tags. An empty object {} is a valid no-op.
 */
public class CustomerProfilePatchRequest {

    @Size(min = 2, max = 100, message = "name must be between 2 and 100 characters")
    private String name;

    @Email(message = "email must be a valid email address")
    @Size(max = 254, message = "email must not exceed 254 characters")
    private String email;

    @Size(min = 5, max = 1000, message = "description must be between 5 and 1000 characters")
    private String description;

    @Size(max = 10, message = "tags must contain at most 10 entries")
    private List<@NotBlank(message = "tag must not be blank") @Size(min = 1, max = 40, message = "tag must be between 1 and 40 characters") String> tags;

    @JsonIgnore
    private boolean nameProvided;

    @JsonIgnore
    private boolean emailProvided;

    @JsonIgnore
    private boolean descriptionProvided;

    @JsonIgnore
    private boolean tagsProvided;

    public CustomerProfilePatchRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
        this.nameProvided = true;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
        this.emailProvided = true;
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

    public boolean isNameProvided() {
        return nameProvided;
    }

    public boolean isEmailProvided() {
        return emailProvided;
    }

    public boolean isDescriptionProvided() {
        return descriptionProvided;
    }

    public boolean isTagsProvided() {
        return tagsProvided;
    }
}

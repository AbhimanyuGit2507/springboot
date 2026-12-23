package edu.sst.homerepairservicehub.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public class CustomerProfileReplaceRequest {

    @NotBlank(message = "name is required and must not be blank")
    @Size(min = 2, max = 100, message = "name must be between 2 and 100 characters")
    private String name;

    @NotBlank(message = "email is required and must not be blank")
    @Email(message = "email must be a valid email address")
    @Size(max = 254, message = "email must not exceed 254 characters")
    private String email;

    @NotBlank(message = "description is required and must not be blank")
    @Size(min = 5, max = 1000, message = "description must be between 5 and 1000 characters")
    private String description;

    @NotNull(message = "tags array is required")
    @Size(max = 10, message = "tags must contain at most 10 entries")
    private List<@NotBlank(message = "tag must not be blank") @Size(min = 1, max = 40, message = "tag must be between 1 and 40 characters") String> tags;

    public CustomerProfileReplaceRequest() {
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

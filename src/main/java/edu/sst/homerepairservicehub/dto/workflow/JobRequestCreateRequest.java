package edu.sst.homerepairservicehub.dto.workflow;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record JobRequestCreateRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 150, message = "Title must not exceed 150 characters")
        String title,

        @NotBlank(message = "Description is required")
        @Size(max = 2000, message = "Description must not exceed 2000 characters")
        String description,

        @NotBlank(message = "Category is required")
        @Size(max = 80, message = "Category must not exceed 80 characters")
        String category,

        @NotBlank(message = "Area is required")
        @Size(max = 120, message = "Area must not exceed 120 characters")
        String area,

        @NotBlank(message = "Exact address is required")
        @Size(max = 500, message = "Exact address must not exceed 500 characters")
        String exactAddress,

        @NotNull(message = "Preferred date is required")
        LocalDate preferredDate,

        List<String> tags
) {
}


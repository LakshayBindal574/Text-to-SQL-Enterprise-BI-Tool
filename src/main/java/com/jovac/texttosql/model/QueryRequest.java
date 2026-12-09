package com.jovac.texttosql.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record QueryRequest(
        @NotBlank(message = "Please enter a question.")
        @Size(max = 1000, message = "Question must be 1000 characters or fewer.")
        String question) {
}
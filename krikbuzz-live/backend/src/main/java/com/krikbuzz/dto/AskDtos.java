package com.krikbuzz.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AskDtos {

    public record AskRequest(
            @NotBlank(message = "Question cannot be empty")
            @Size(max = 300, message = "Question must be under 300 characters")
            String question
    ) {}

    public record AskResponse(
            String answer,
            String source,
            boolean grounded
    ) {}
}

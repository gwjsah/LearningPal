package com.learningpal.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record ApproveSelectedRequest(
        @NotEmpty(message = "Draft IDs list cannot be empty")
        List<@NotNull(message = "Draft ID cannot be null") Long> draftIds
) {}

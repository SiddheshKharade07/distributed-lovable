package com.hnkharade.distributed_lovable.intelligence_service.dto.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ChatRequest(
        @NotBlank String message,
        @NotNull Long projectId
) {
}

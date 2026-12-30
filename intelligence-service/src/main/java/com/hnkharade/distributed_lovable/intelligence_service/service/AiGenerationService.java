package com.hnkharade.distributed_lovable.intelligence_service.service;

import com.hnkharade.distributed_lovable.intelligence_service.dto.chat.StreamResponse;
import reactor.core.publisher.Flux;

public interface AiGenerationService {
    Flux<StreamResponse> streamResponse(String userMessage, Long projectId);
}

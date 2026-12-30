package com.hnkharade.distributed_lovable.intelligence_service.dto.chat;

import com.hnkharade.distributed_lovable.common_lib.enums.ChatEventType;

public record ChatEventResponse(
        Long id,
        ChatEventType type,
        Integer sequenceOrder,
        String content,
        String filePath,
        String metaData
) {
}

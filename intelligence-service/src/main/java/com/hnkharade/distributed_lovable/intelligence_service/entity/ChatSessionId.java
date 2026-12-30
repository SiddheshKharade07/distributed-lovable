package com.hnkharade.distributed_lovable.intelligence_service.entity;

import lombok.*;

import java.io.Serializable;

@Builder
@ToString
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class ChatSessionId implements Serializable {
    Long projectId;
    Long userId;
}

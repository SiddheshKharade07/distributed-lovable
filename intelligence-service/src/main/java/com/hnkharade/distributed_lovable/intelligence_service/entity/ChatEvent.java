package com.hnkharade.distributed_lovable.intelligence_service.entity;

import com.hnkharade.distributed_lovable.common_lib.enums.ChatEventStatus;
import com.hnkharade.distributed_lovable.common_lib.enums.ChatEventType;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "chat_events")
public class ChatEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(nullable = false)
    private ChatMessage chatMessage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ChatEventType type;

    @Column(nullable = false)
    private Integer sequenceOrder;

    @Column(columnDefinition = "text")
    private String content;

    private String filePath;

    @Column(columnDefinition = "text")
    private String metadata;

    private String sagaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ChatEventStatus status;
}

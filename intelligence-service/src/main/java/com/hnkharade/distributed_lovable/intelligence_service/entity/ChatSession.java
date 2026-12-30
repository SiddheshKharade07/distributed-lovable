package com.hnkharade.distributed_lovable.intelligence_service.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Getter
@Setter
@Builder
@Table(name = "chat_sessions")
@AllArgsConstructor
@NoArgsConstructor
public class ChatSession {

    @EmbeddedId
    ChatSessionId id;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    private Instant deletedAt; // soft delete

}

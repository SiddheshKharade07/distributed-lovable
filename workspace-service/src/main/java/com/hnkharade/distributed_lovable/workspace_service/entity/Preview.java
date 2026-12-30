package com.hnkharade.distributed_lovable.workspace_service.entity;

import com.hnkharade.distributed_lovable.common_lib.enums.PreviewStatus;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class Preview {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    private Project projectId;

    private String namespace;

    private String podName;

    private String previewUrl;

    private PreviewStatus status;

    private Instant startedAt;

    private Instant terminatedAt;

    private Instant createdAt;
}

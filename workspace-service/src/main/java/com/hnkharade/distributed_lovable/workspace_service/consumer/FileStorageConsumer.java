package com.hnkharade.distributed_lovable.workspace_service.consumer;

import com.hnkharade.distributed_lovable.common_lib.event.FileStoreRequestEvent;
import com.hnkharade.distributed_lovable.common_lib.event.FileStoreResponseEvent;
import com.hnkharade.distributed_lovable.workspace_service.entity.ProcessedEvent;
import com.hnkharade.distributed_lovable.workspace_service.repository.ProcessedEventRepository;
import com.hnkharade.distributed_lovable.workspace_service.service.ProjectFileService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileStorageConsumer {

    private final ProjectFileService projectFileService;
    private final ProcessedEventRepository processedEventRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Transactional
    @KafkaListener(topics = "file-storage-request-event", groupId = "workspace-group")
    public void consumeFileEvent(FileStoreRequestEvent requestEvent) {

        // Idempotency check
        if (processedEventRepository.existsById(requestEvent.sagaId())) {
            log.info("Duplicate Saga detected: {}. Resending previous ACK.", requestEvent.sagaId());
            sendResponse(requestEvent, true, null);
            return;
        }

        try {
            log.info("Saving file: {}", requestEvent.filePath());

            projectFileService.saveFile(requestEvent.projectId(), requestEvent.filePath(), requestEvent.content());
            processedEventRepository.save(new ProcessedEvent(
                    requestEvent.sagaId(), LocalDateTime.now()
            ));

            sendResponse(requestEvent, true, null);
        } catch (Exception exception) {
            log.error("Error saving file: {}", exception.getMessage());
            sendResponse(requestEvent, false, exception.getMessage());
        }
    }

    private void sendResponse(FileStoreRequestEvent req, boolean success, String error) {
        FileStoreResponseEvent response = FileStoreResponseEvent.builder()
                .sagaId(req.sagaId())
                .success(success)
                .errorMessage(error)
                .projectId(req.projectId())
                .build();

        kafkaTemplate.send("file-store-response", response);
    }
}

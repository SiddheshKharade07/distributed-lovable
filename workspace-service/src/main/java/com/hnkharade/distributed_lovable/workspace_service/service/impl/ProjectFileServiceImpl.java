package com.hnkharade.distributed_lovable.workspace_service.service.impl;

import com.hnkharade.distributed_lovable.common_lib.dto.FileNode;
import com.hnkharade.distributed_lovable.common_lib.dto.FileTreeDto;
import com.hnkharade.distributed_lovable.common_lib.error.ResourceNotFoundException;
import com.hnkharade.distributed_lovable.workspace_service.entity.Project;
import com.hnkharade.distributed_lovable.workspace_service.entity.ProjectFile;
import com.hnkharade.distributed_lovable.workspace_service.mapper.ProjectFileMapper;
import com.hnkharade.distributed_lovable.workspace_service.repository.ProjectFileRepository;
import com.hnkharade.distributed_lovable.workspace_service.repository.ProjectRepository;
import com.hnkharade.distributed_lovable.workspace_service.service.ProjectFileService;
import io.minio.GetObjectArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class ProjectFileServiceImpl implements ProjectFileService {

    private final ProjectRepository projectRepository;
    private final ProjectFileRepository projectFileRepository;
    private final MinioClient minioClient;
    private final ProjectFileMapper projectFileMapper;

    private final String BUCKET_NAME = "projects";

    @Value("${minio.project-bucket}")
    private String projectBucket;

    @Override
    public FileTreeDto getFileTree(Long projectId) {
        List<ProjectFile> projectFileList = projectFileRepository.findByProjectId(projectId);
        List<FileNode> projectFileNodes = projectFileMapper.toListOfFileNode(projectFileList);
        return new FileTreeDto(projectFileNodes);
    }

    @Override
    public String getFileContent(Long projectId, String path) {
        log.info("path: {}", path);
        String objectName = projectId + "/" + path;

        try (
                InputStream inputStream = minioClient.getObject(
                        GetObjectArgs.builder()
                                .bucket(BUCKET_NAME)
                                .object(objectName)
                                .build())
        ) {

            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);

        } catch (Exception exception) {
            log.error("Failed to read file: {}/{}", projectId, path, exception);
            throw new RuntimeException("Failed to read file content", exception);
        }
    }

    @Override
    public void saveFile(Long projectId, String filePath, String fileContent) {

        // saving the file content
        Project project = projectRepository.findById(projectId).orElseThrow(
                () -> new ResourceNotFoundException("projectId", projectId.toString())
        );

        String cleanPath = filePath.startsWith("/") ? filePath.substring(1) : filePath;
        String objectKey = projectId + "/" + cleanPath;

        try {
            byte[] contentBytes = fileContent.getBytes(StandardCharsets.UTF_8);
            InputStream inputStream = new ByteArrayInputStream(contentBytes);
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(projectBucket)
                            .object(objectKey)
                            .stream(inputStream, contentBytes.length, -1)
                            .contentType(determineContentType(filePath))
                            .build());

            // saving the metadata
            ProjectFile file = projectFileRepository.findByProjectIdAndPath(projectId, cleanPath)
                    .orElseGet(() -> ProjectFile.builder()
                            .project(project)
                            .path(cleanPath)
                            .minioObjectKey(objectKey)
                            .createdAt(Instant.now())
                            .build());

            file.setUpdatedAt(Instant.now());
            projectFileRepository.save(file);
            log.info("Saved file: {}", objectKey);
        } catch (Exception exception) {
            log.error("Failed to save file {}/{}", projectId, cleanPath, exception);
            throw new RuntimeException("File saved failed", exception);
        }
    }

    private String determineContentType(String path) {
        String type = URLConnection.guessContentTypeFromName(path);
        if (type != null) return type;
        if (path.endsWith(".jsx") || path.endsWith(".ts") || path.endsWith(".tsx")) return "text/javascript";
        if (path.endsWith(".json")) return "application/json";
        if (path.endsWith(".css")) return "text/css";

        return "text/plain";
    }
}

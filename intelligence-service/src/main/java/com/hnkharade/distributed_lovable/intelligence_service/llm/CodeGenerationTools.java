package com.hnkharade.distributed_lovable.intelligence_service.llm;

import com.hnkharade.distributed_lovable.intelligence_service.client.WorkspaceClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
public class CodeGenerationTools {

    private final Long projectId;
    private final WorkspaceClient workspaceClient;
    private final String authorizationHeader;

    @Tool(
            name = "read_files",
            description = "Read the content of files. Only input the file names present inside the FILE_TREE. DO NOT input any path which is not present under the FILE_TREE."
    )
    public List<String> readFiles(
            @ToolParam(description = "List of relative paths (e.g. ['src/App.jsx'])")
            List<String> paths
    ) {

        List<String> result = new ArrayList<>();

        for (String path : paths) {
            String cleanPath = path.startsWith("/") ? path.substring(1) : path;

            log.info("Requested files: {}", cleanPath);

            String content = workspaceClient.getFileContent(projectId, cleanPath, authorizationHeader);
            result.add(String.format(
                    "--- START OF FILE: %s ---\n%s\n--- END OF FILE ---",
                    cleanPath, content
            ));
        }

        return result;
    }
}

package com.file.receiver.file.controller;

import com.file.receiver.dto.FileReqDTO;
import com.file.receiver.file.service.FileUploadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.desair.tus.server.TusFileUploadService;
import me.desair.tus.server.exception.TusException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.function.client.WebClient;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/file")
@RequiredArgsConstructor
public class FileController {

    private final TusFileUploadService tusFileUploadService;
    private final FileUploadService fileUploadService;
    private final WebClient webClient = WebClient.create("http://localhost:8080");

    /**
     * Sender에게 파일 전송 요청
     */
    @PostMapping("/trigger")
    public ResponseEntity<String> triggerFileSend(@RequestParam Long fileId) {

        webClient.post()
            .uri("/api/file/send")
            .bodyValue(new FileReqDTO(fileId))
            .retrieve()
            .bodyToMono(String.class)
            .block();

        return ResponseEntity.ok("파일 전송 요청 완료");
    }

    /**
     * TUS 프로토콜의 모든 요청 처리 (POST, PATCH, HEAD, OPTIONS, DELETE)
     */
    @RequestMapping(value = {"/upload", "/upload/**"}, method = {
            RequestMethod.POST, RequestMethod.PATCH, RequestMethod.HEAD,
            RequestMethod.DELETE, RequestMethod.OPTIONS, RequestMethod.GET
    })
    public void handleTusUpload(HttpServletRequest request, HttpServletResponse response) throws IOException, TusException {
        // TUS 프로토콜 처리
        tusFileUploadService.process(request, response);

        // 업로드 완료 확인 및 처리
        String uploadUrl = request.getRequestURL().toString();
        fileUploadService.processCompletedUpload(uploadUrl);
    }
}

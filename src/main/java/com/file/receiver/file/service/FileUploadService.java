package com.file.receiver.file.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.desair.tus.server.TusFileUploadService;
import me.desair.tus.server.exception.TusException;
import me.desair.tus.server.upload.UploadInfo;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileUploadService {

    private final TusFileUploadService tusFileUploadService;
    private final MinioService minioService;

    /**
     * TUS 업로드 완료 후 처리
     * - MinIO로 파일 이동
     * - 로컬 임시 파일 삭제
     */
    public void processCompletedUpload(String uploadUrl) throws IOException, TusException {
        UploadInfo uploadInfo = tusFileUploadService.getUploadInfo(uploadUrl);

        if (uploadInfo == null || uploadInfo.isUploadInProgress()) {
            return;
        }

        try {
            // TUS 메타데이터에서 파일명과 타입 가져오기
            String fileName = uploadInfo.getMetadata().getOrDefault("filename", uploadInfo.getFileName());
            String fileType = uploadInfo.getMetadata().getOrDefault("filetype", uploadInfo.getFileMimeType());

            // 로컬 임시 파일 읽기
            InputStream fileStream = tusFileUploadService.getUploadedBytes(uploadUrl);

            // MinIO에 업로드 (날짜별/타입별 폴더 구조)
            minioService.uploadFile(
                    fileName,
                    uploadInfo.getId().toString(),
                    fileStream,
                    uploadInfo.getLength(),
                    fileType
            );

            // 로컬 파일 정리
            tusFileUploadService.deleteUpload(uploadUrl);
            log.info("로컬 임시 파일 삭제 완료");

        } catch (Exception e) {
            log.error("파일 처리 실패", e);
            throw new RuntimeException("파일 처리 실패", e);
        }
    }
}

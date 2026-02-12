package com.file.receiver.file.service;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class MinioService {

    private final MinioClient minioClient;

    @Value("${minio.bucket}")
    private String bucket;

    /**
     * 버킷이 없으면 생성
     */
    public void checkBucket() {
        try {
            boolean exists = minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(bucket).build());
            if (!exists) {
                minioClient.makeBucket(
                        MakeBucketArgs.builder().bucket(bucket).build());
            }
        } catch (Exception e) {
            throw new RuntimeException("버킷 확인/생성 실패", e);
        }
    }

    /**
     * 파일을 날짜별/타입별 폴더 구조로 MinIO에 업로드
     * 폴더 구조: {날짜}/{파일타입}/{uploadId}_{파일명}
     */
    public void uploadFile(String fileName, String uploadId, InputStream stream, long size, String contentType) {
        try {
            checkBucket();
            String objectPath = mkdirPath(fileName, uploadId, contentType);

            // Custom metadata 생성
            Map<String, String> userMetadata = new HashMap<>();
//            userMetadata.put("original-filename", fileName);
//            userMetadata.put("content-type", contentType != null ? contentType : "application/octet-stream");

            minioClient.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectPath)
                    .stream(stream, size, -1)
                    .contentType(contentType != null ? contentType : "application/octet-stream")
//                    .userMetadata(userMetadata)
                    .build());
            log.info("MinIO 업로드 완료: {}/{}", bucket, objectPath);
        } catch (Exception e) {
            throw new RuntimeException("MinIO 업로드 실패: " + fileName, e);
        }
    }

    /**
     * MinIO 객체 경로 생성
     * 형식: {날짜}/{파일타입}/{uploadId}_{파일명}
     * 예: 2026-02-11/images/abc123_photo.jpg
     */
    private String mkdirPath(String fileName, String uploadId, String contentType) {
        String date = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE);
        String fileType = getFileTypeFolder(contentType);
        return String.format("%s/%s/%s_%s", date, fileType, uploadId, fileName);
    }

    /**
     * MIME 타입에 따라 파일 타입 폴더명 반환
     */
    private String getFileTypeFolder(String contentType) {
        if (contentType == null) {
            return "others";
        }
        if (contentType.startsWith("image/")) {
            return "images";
        } else if (contentType.startsWith("video/")) {
            return "videos";
        } else if (contentType.startsWith("audio/")) {
            return "audios";
        } else {
            return "others";
        }
    }
}

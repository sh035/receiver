package com.file.receiver.config;

import me.desair.tus.server.TusFileUploadService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TusConfig {

    @Value("${tus.storage-path}")
    private String storagePath;

    @Value("${tus.expiration-period}") // 24시간 (밀리초)
    private Long expirationPeriod;

    @Bean
    public TusFileUploadService tusFileUploadService() {
        return new TusFileUploadService()
                .withStoragePath(storagePath)
                .withDownloadFeature()
                .withMaxUploadSize(10L * 1024 * 1024 * 1024) // 10GB
                .withUploadExpirationPeriod(expirationPeriod)
                .withThreadLocalCache(true)
                .withUploadUri("/api/file/upload");
    }
}

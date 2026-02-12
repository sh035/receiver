# File Transfer System with TUS Protocol & MinIO

## 프로젝트 개요

이 시스템은 **Sender**와 **Receiver** 두 개의 Spring Boot 애플리케이션으로 구성되어 있으며, **TUS 프로토콜**을 이용한 안정적인 파일 업로드와 **MinIO**를 통한 객체 스토리지 저장을 구현합니다.

### 주요 기술 스택
- **Spring Boot 4.0.2** (Java 17)
- **TUS Protocol** (재개 가능한 파일 업로드)
- **MinIO** (S3 호환 객체 스토리지)
- **PostgreSQL** (Sender의 파일 메타데이터 관리)

---

## 시스템 아키텍처

## 시스템 구성 요소

### 1. Sender (포트: 8080)

#### 주요 책임
- 사용자로부터 파일 업로드 받기
- 로컬 디스크 및 PostgreSQL에 파일 저장
- TUS 클라이언트로 Receiver에 파일 전송
- 중단된 업로드 재개 지원

#### 핵심 컴포넌트

**FileController** (`FileController.java:22`)
- `POST /api/file/upload`: 다중 파일 업로드
- `GET /api/file/list`: 저장된 파일 목록 조회
- `POST /api/file/send`: Receiver로 파일 전송 시작

**FileService** (`FileService.java:79`)
- `sendFileToReceiver()`: TUS 클라이언트를 이용한 파일 전송
  - 100KB 청크 단위 업로드
  - 진행률 실시간 로깅
  - 재개 가능 업로드 지원

**DBTusURLStore** (`DBTusURLStore.java:14`)
- TUS 업로드 ID를 PostgreSQL에 저장
- `set()`: 새 업로드 시 UUID 저장
- `get()`: 재개 시 기존 업로드 URL 조합
- `remove()`: 업로드 완료 후 정리

#### 설정 (`application.yaml`)
```yaml
receiver:
  tus:
    url: http://localhost:8081/api/file/upload

spring:
  servlet:
    multipart:
      max-file-size: 1200MB
      max-request-size: 1200MB
```

---

### 2. Receiver (포트: 8081)

#### 주요 책임
- TUS 서버로 청크 업로드 수신
- 업로드 완료 후 MinIO로 파일 이동
- 날짜별/타입별 폴더 구조로 파일 관리

#### 핵심 컴포넌트

**FileController** (`FileController.java:32`)
- `POST /api/file/trigger`: Sender에게 파일 전송 요청
- `ALL /api/file/upload/**`: TUS 프로토콜 엔드포인트
  - POST: 새 업로드 생성
  - PATCH: 청크 데이터 전송
  - HEAD: 업로드 진행 상태 확인
  - DELETE: 업로드 취소

**FileUploadService** (`FileUploadService.java:26`)
- `processCompletedUpload()`: 업로드 완료 후 처리
  1. TUS에서 파일 메타데이터 조회
  2. 로컬 임시 파일 읽기
  3. MinIO에 업로드
  4. 로컬 파일 삭제

**MinioService** (`MinioService.java:49`)
- `uploadFile()`: MinIO 객체 스토리지에 업로드
- `buildObjectPath()`: 날짜/타입별 경로 생성
  - 예: `2026-02-12/images/abc123_photo.jpg`
- `getFileTypeFolder()`: MIME 타입 기반 폴더 분류
  - images, videos, audios, documents, others

#### 설정 (`TusConfig.java:18`)
```java
TusFileUploadService
  .withStoragePath(storagePath)          // 로컬 임시 저장소
  .withMaxUploadSize(10GB)               // 최대 파일 크기
  .withUploadExpirationPeriod(24시간)    // 업로드 만료 시간
  .withUploadUri("/api/file/upload")
```

---

## TUS 프로토콜 동작 원리

### 1. 업로드 생성 (POST)
```http
POST /api/file/upload
Upload-Length: 1048576
Upload-Metadata: filename dGVzdC5qcGc=, filetype aW1hZ2UvanBlZw==
```

**응답**
```http
201 Created
Location: /api/file/upload/abc-123-uuid
```

### 2. 청크 업로드 (PATCH)
```http
PATCH /api/file/upload/abc-123-uuid
Upload-Offset: 0
Content-Type: application/offset+octet-stream
Content-Length: 102400

[바이너리 데이터 100KB]
```

**응답**
```http
204 No Content
Upload-Offset: 102400
```

### 3. 업로드 재개 (HEAD)
```http
HEAD /api/file/upload/abc-123-uuid
```

**응답**
```http
200 OK
Upload-Offset: 524288
Upload-Length: 1048576
```

### 4. 재개 가능한 업로드의 장점
- **네트워크 중단 대응**: 연결 끊김 시 처음부터 재전송 불필요
- **대용량 파일 지원**: 10GB 파일도 안정적으로 전송
- **진행 상태 추적**: Upload-Offset으로 정확한 진행률 확인
- **서버 재시작 복구**: DB에 저장된 tusUploadId로 복구 가능

---

## MinIO 저장 구조

### 폴더 구조
```
my-bucket/
├── 2026-02-11/
│   ├── images/
│   │   ├── abc123_photo1.jpg
│   │   └── def456_photo2.png
│   ├── videos/
│   │   └── ghi789_video.mp4
│   └── documents/
│       └── jkl012_report.pdf
└── 2026-02-12/
    └── others/
        └── mno345_file.bin
```

### 파일 타입 분류 (`MinioService.java:86`)
| MIME 타입 패턴 | 폴더명 |
|---------------|--------|
| `image/*` | images |
| `video/*` | videos |
| `audio/*` | audios |
| `application/pdf`, `text/*`, `application/*word*` | documents |
| 기타 | others |


## 참고 문헌

- [TUS Protocol Specification](https://tus.io/protocols/resumable-upload.html)
- [MinIO Documentation](https://min.io/docs/minio/linux/index.html)
- [tus-java-client](https://github.com/tus/tus-java-client)
- [tus-java-server](https://github.com/tomdesair/tus-java-server)

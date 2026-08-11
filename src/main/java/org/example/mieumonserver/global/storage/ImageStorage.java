package org.example.mieumonserver.global.storage;

import org.springframework.web.multipart.MultipartFile;

/**
 * 이미지 저장소 추상화. 실제 구현체는 배포 환경에 맞게 교체한다
 * (로컬 개발: {@link LocalFileImageStorage}, 운영: S3 등).
 */
public interface ImageStorage {

    /**
     * 파일을 저장하고 접근 가능한 URL(또는 경로)을 반환한다.
     */
    String upload(MultipartFile file);
}

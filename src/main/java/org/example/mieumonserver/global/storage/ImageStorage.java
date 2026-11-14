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

    /**
     * {@link #upload}가 돌려준 URL의 파일을 지운다. 개인정보 파기 배치가 DB 행만 지우고
     * 실제 이미지를 남겨두면 파기가 되지 않으므로 저장소 쪽도 함께 지울 수 있어야 한다.
     *
     * <p>이미 없는 파일이어도 예외를 던지지 않는다 — 배치가 한 건 때문에 통째로 멈추면
     * 나머지 사용자의 파기가 밀린다.
     */
    void delete(String imageUrl);
}

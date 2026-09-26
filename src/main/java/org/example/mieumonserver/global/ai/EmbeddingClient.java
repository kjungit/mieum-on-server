package org.example.mieumonserver.global.ai;

/**
 * 텍스트 임베딩 생성 추상화. 벤더(Gemini/OpenAI 등)가 정해지면 이 인터페이스의 구현체만
 * 추가하면 된다 — {@link AiExplanationClient}, {@code global.ocr.OcrClient}와 동일한 패턴.
 */
public interface EmbeddingClient {

    /**
     * 텍스트 하나를 임베딩 벡터로 변환한다. 반환 차원은 구현체(모델)마다 고정되어 있고,
     * DB 컬럼(knowledge_chunks.embedding)의 vector 차원과 반드시 일치해야 한다.
     */
    float[] embed(String text);
}

# domain/chat

RAG 기반 챗봇 검색 도메인. ERD v1에는 없는 신규 테이블 `knowledge_chunks`, `chat_answer_cache`를
다룬다 (`V10__add_chat_rag.sql`). 여기서는 코드를 유지보수할 때 바로 필요한 요약만 남긴다.

## 테이블

- **knowledge_chunks**: `id`, `source_type`(INGREDIENT/INGREDIENT_RULE/EVIDENCE), `source_id`(다른
  도메인 로우의 Long id, FK 없음), `title`, `source_org`, `source_url`, `content`, `embedding`(pgvector,
  768차원), `created_at`, `updated_at`. **`embedding` 컬럼은 JPA에 매핑되어 있지 않다** — Hibernate가
  vector 타입을 모르기 때문에 `KnowledgeChunkSearchRepository`가 JdbcTemplate 네이티브 쿼리로만
  읽고 쓴다. `KnowledgeChunk` 엔티티를 고칠 때 이 컬럼을 추가하지 않는다.
- **chat_answer_cache**: `id`, `question_hash`(UK), `intent`, `user_id`, `child_id`(nullable),
  `product_id`(nullable), `answer_text`, `cited_chunk_ids`(콤마 구분 Long), `created_at`.

## 핵심 원칙 — 반드시 지킬 것

`domain/analysis`와 동일한 원칙을 챗봇에도 그대로 적용한다: **AI는 판정하지 않는다.**

- "이 제품 우리 아이 먹여도 돼?" 류 질문(PERSONALIZED)은 RAG로 위험도를 다시 추론하게 두지 않고,
  이미 있고 테스트된 `AnalysisService.analyze()`를 그대로 호출해 그 결과를 근거로 답한다. RAG(지식
  검색)는 일반 지식 설명·근거 보강에만 쓴다.
- "개인화 답변이 필요한가"라는 라우팅 판단조차 LLM에 맡기지 않는다 — `ChatIntentClassifier`가
  키워드 + childId/productId 존재 여부만으로 결정론적으로 분류한다(LLM 호출 없음, 비용 없음).

## 처리 흐름

```text
POST /api/chat (message, childId?, productId?)
  → ChatIntentClassifier.classify() → KNOWLEDGE / PERSONALIZED / NEEDS_CONTEXT
  → NEEDS_CONTEXT: LLM 호출 없이 안내 문구만 반환
  → 캐시 조회 (ChatAnswerHasher: intent + 정규화된 질문 [+ PERSONALIZED면 AnalysisHasher 결과 해시])
  → 캐시 미스: (PERSONALIZED면 analyze() 먼저) → 벡터 검색 top-5 → ChatCompletionClient.answer() → 캐시 저장
```

## 결정된 사항

- **단발성 Q&A만 지원** — 멀티턴 대화 기록/세션 없음. 필요해지면 후속 작업으로 별도 설계한다.
- **재색인은 수동 트리거** (`POST /api/chat/reindex`) — 성분/규칙/근거가 바뀔 때마다 자동으로
  재색인하는 훅은 아직 없다. 데이터를 바꾼 뒤에는 재색인을 다시 호출해야 최신 상태로 검색된다.
- **벡터 근접 검색 인덱스(ivfflat/hnsw) 없음** — 코퍼스가 작은 동안은 `ORDER BY embedding <=> ?`
  순차 스캔으로 충분하다고 보고 의도적으로 생략했다. 코퍼스가 커지면 추가한다.
- **AI 벤더**: `ai.vendor` 설정값(`none`/`openai`)에 따라 `NotConfiguredEmbeddingClient`/
  `NotConfiguredChatCompletionClient` 또는 `OpenAiEmbeddingClient`/`OpenAiChatCompletionClient`가
  `@ConditionalOnProperty`로 대신 등록된다. `global/ocr`(`ocr.vendor`)과 `global/ai/AiExplanationClient`
  (`ai.vendor`)도 같은 패턴이다 — 벤더별로 `havingValue`, 기본값 쪽은 `matchIfMissing = true`를 준다.
- **임베딩 차원은 768로 고정한다** — DB 컬럼이 `vector(768)`(`V10__add_chat_rag.sql`)이다. OpenAI
  `text-embedding-3-small`의 기본 출력은 1536차원이라 `OpenAiEmbeddingClient`가 요청에 `dimensions: 768`을
  항상 넣는다. 차원을 바꾸려면 마이그레이션과 재색인을 함께 한다. 임베딩 모델을 바꾸면 기존 벡터와 비교할 수
  없으므로 반드시 `/api/chat/reindex`를 다시 돌린다.

## 아직 미정 / 알려진 갭

- `/api/chat/reindex`는 ADMIN 전용이다(`global/security/SecurityConfig`) — 외부 임베딩 호출 비용이
  들어 일반 사용자가 호출할 수 없게 막아뒀다.
- `KnowledgeChunkSearchRepository`는 pgvector 전용 네이티브 쿼리라 **H2 기반 자동 테스트 대상에서
  제외**했다. 실제 검색 품질은 로컬/스테이징 Postgres에 대해 수동으로 검증한다.
- OpenAI REST 스키마(`OpenAiChat`, `OpenAiEmbeddingClient`의 record들)는 Chat Completions·Embeddings
  공개 문서 기준이다. 실제 키로 처음 연동할 때 AI 설명 1건과 재색인 1회로 응답을 확인한다.
## 컨벤션

- 답변 캐시 저장(`ChatAnswerCacheWriter.saveIfAbsent`)은 `NOT_SUPPORTED`다. 예전에는 `REQUIRES_NEW`였는데, 동시 요청으로 유니크 위반이 나면 예외를 잡아도 커밋 시점에 `UnexpectedRollbackException`이 새어 나와 500이 됐다(PostgreSQL에서 재현, `ChatAnswerCacheWriterIntegrationTest`).

- `KnowledgeIndexingService`는 `domain/ingredient`의 Repository(`IngredientRepository` 등)를 직접
  주입한다 — `domain/analysis/service/AnalysisService`가 이미 쓰는 것과 동일한 패턴(다른 도메인의
  Service만 거쳐야 하는 것은 아니고, 읽기 전용으로 Repository를 조합하는 것 자체는 이 코드베이스에서
  허용된다). 다만 FK는 여전히 걸지 않는다 — `KnowledgeChunk.sourceId`는 Long일 뿐이다.
- `EvidenceResponse`(`domain/analysis/dto/response`)를 그대로 재사용해 인용 근거를 표현한다 — 구조가
  이미 동일(`id, title, sourceOrg, sourceUrl`)해서 새 DTO를 따로 만들지 않았다.

package org.example.mieumonserver.global.ai;

import java.util.List;

/**
 * 챗봇 답변 생성 요청. {@link AiExplanationPrompt}와 마찬가지로 프리미티브/컬렉션만 사용한다 —
 * global 패키지는 domain 타입을 몰라야 한다. domain/chat이 라우팅·검색 결과를 이 레코드로
 * 변환해서 넘긴다. personalized가 아니면 분석 관련 필드는 전부 비워둔다.
 */
public record ChatPrompt(
        /** personalized일 때 누구 기준의 분석인지. 아니면 null. */
        String subject,
        String question,
        boolean personalized,
        String overallGrade,
        boolean needsReview,
        List<String> allergyWarningIngredients,
        List<String> ageWarnings,
        List<String> cautionWarnings,
        List<KnowledgeSnippet> knowledgeSnippets) {

    public record KnowledgeSnippet(String title, String content, String sourceOrg, String sourceUrl) {}
}

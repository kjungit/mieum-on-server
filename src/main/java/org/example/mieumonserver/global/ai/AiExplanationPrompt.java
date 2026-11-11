package org.example.mieumonserver.global.ai;

import java.util.List;

/**
 * AI 설명 생성 요청. 프리미티브/컬렉션만 사용한다 — global 패키지는 도메인 타입을 몰라야 하므로
 * domain/analysis가 자신의 구조화된 분석 결과를 이 레코드로 변환해서 넘긴다.
 */
public record AiExplanationPrompt(
        /** 누구 기준의 분석인지 — 예: "사용자 본인(만 35세)", "아이 서준(14개월)". */
        String subject,
        String productName,
        String overallGrade,
        boolean needsReview,
        List<String> allergyWarningIngredients,
        List<String> allergyNeedsReviewIngredients,
        List<String> ageWarnings,
        List<String> cautionWarnings,
        List<String> nutritionWarnings) {}

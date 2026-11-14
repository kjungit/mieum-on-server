package org.example.mieumonserver.domain.analysis.util;

import org.example.mieumonserver.domain.child.entity.ProfileRelation;

/**
 * AI 설명·챗봇 프롬프트에 "누구 기준의 분석인지"를 한 줄로 적는다. 서비스 대상이 본인·가족으로 넓어진 뒤
 * (기획서 v1 §11.1 이슈#17) 프롬프트에 기준이 없으면 모델이 기본값으로 "아이에게…"라고 쓰기 쉽다.
 * 성인에게 "420개월"은 뜻이 없어 36개월 이상은 만 나이로 적는다.
 */
public final class AnalysisSubject {

    private AnalysisSubject() {}

    public static String describe(String name, ProfileRelation relation, int ageMonths) {
        String age = ageMonths < 36 ? ageMonths + "개월" : "만 " + (ageMonths / 12) + "세";
        return switch (relation) {
            case SELF -> "사용자 본인(" + age + ")";
            case CHILD -> "아이 " + name + "(" + age + ")";
            case FAMILY -> "가족 " + name + "(" + age + ")";
        };
    }
}

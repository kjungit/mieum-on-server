package org.example.mieumonserver.domain.chat.controller;

import jakarta.validation.Valid;
import org.example.mieumonserver.domain.chat.dto.request.ChatAskRequest;
import org.example.mieumonserver.domain.chat.dto.response.ChatAnswerResponse;
import org.example.mieumonserver.domain.chat.dto.response.ChatReindexResponse;
import org.example.mieumonserver.domain.chat.service.ChatQueryService;
import org.example.mieumonserver.domain.chat.service.KnowledgeIndexingService;
import org.example.mieumonserver.global.common.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatQueryService chatQueryService;
    private final KnowledgeIndexingService knowledgeIndexingService;

    public ChatController(ChatQueryService chatQueryService, KnowledgeIndexingService knowledgeIndexingService) {
        this.chatQueryService = chatQueryService;
        this.knowledgeIndexingService = knowledgeIndexingService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ChatAnswerResponse>> ask(
            @AuthenticationPrincipal Long userId, @Valid @RequestBody ChatAskRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(chatQueryService.ask(userId, request)));
    }

    /**
     * 지식 코퍼스(성분/규칙/근거) 전체 재색인. 역할(Role) 기반 인가가 아직 없어 로그인한 누구나
     * 호출할 수 있다 — 이 프로젝트에 이미 문서화된 갭이며 운영 전 반드시 해결해야 한다.
     */
    @PostMapping("/reindex")
    public ResponseEntity<ApiResponse<ChatReindexResponse>> reindex() {
        int count = knowledgeIndexingService.reindexAll();
        return ResponseEntity.ok(ApiResponse.ok(new ChatReindexResponse(count)));
    }
}

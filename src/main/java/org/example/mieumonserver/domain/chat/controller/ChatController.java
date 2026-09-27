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
     * 지식 코퍼스(성분/규칙/근거) 전체 재색인. 외부 임베딩 호출 비용이 들어 ADMIN만 호출할 수 있다
     * ({@code global/security/SecurityConfig}).
     */
    @PostMapping("/reindex")
    public ResponseEntity<ApiResponse<ChatReindexResponse>> reindex() {
        int count = knowledgeIndexingService.reindexAll();
        return ResponseEntity.ok(ApiResponse.ok(new ChatReindexResponse(count)));
    }
}

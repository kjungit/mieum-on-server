package org.example.mieumonserver.domain.chat.dto.response;

import java.util.List;
import org.example.mieumonserver.domain.analysis.dto.response.EvidenceResponse;
import org.example.mieumonserver.domain.chat.entity.ChatIntent;

public record ChatAnswerResponse(String answer, ChatIntent intent, List<EvidenceResponse> citedEvidences, boolean cached) {}

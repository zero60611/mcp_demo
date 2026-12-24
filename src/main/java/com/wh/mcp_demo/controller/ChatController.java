package com.wh.mcp_demo.controller;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final Optional<ChatClient> chatClient;

    ChatController(Optional<ChatClient> chatClient) {
        this.chatClient = chatClient;
    }

    @PostMapping
    ChatResponse chat(@RequestBody ChatRequest request) {
        if (chatClient.isEmpty()) {
            return new ChatResponse("處理請求出錯：聊天功能尚未設定");
        }

        try {
            String content = chatClient.orElseThrow().prompt().user(request.message()).call().content();
            return new ChatResponse(content);
        }
        catch (RuntimeException failure) {
            log.warn("Chat request failed ({})", failure.getClass().getSimpleName());
            return new ChatResponse("處理請求出錯");
        }
    }

    record ChatRequest(String message) {
    }

    record ChatResponse(String content) {
    }
}

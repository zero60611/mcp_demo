package com.wh.mcp_demo.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "spring.ai.model.chat", havingValue = "openai")
class ChatClientConfig {

    @Bean
    ChatClient chatClient(ChatClient.Builder builder,
            @Qualifier("usersToolCallbackProvider") ToolCallbackProvider userTools) {
        return builder.defaultSystem("""
                你是一個使用者管理工具，可以新增、刪除、查詢使用者，請好好妥善管理使用，生殺大權操之在你
                """)
                .defaultTools(userTools)
                .build();
    }
}

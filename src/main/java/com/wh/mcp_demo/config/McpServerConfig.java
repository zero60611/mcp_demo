package com.wh.mcp_demo.config;

import com.wh.mcp_demo.mcp.UserTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class McpServerConfig {

    @Bean
    ToolCallbackProvider usersToolCallbackProvider(UserTools userTools) {
        return MethodToolCallbackProvider.builder().toolObjects(userTools).build();
    }
}

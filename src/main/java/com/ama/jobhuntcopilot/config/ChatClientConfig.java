package com.ama.jobhuntcopilot.config;

import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChatClientConfig {
    @Bean
    ChatClient parserClient(ChatClient.Builder builder, ModelConfig models) {
        return builder.clone()
                .defaultOptions(AnthropicChatOptions.builder().model(models.parser()))
                .build();
    }

    @Bean
    ChatClient judgeClient(ChatClient.Builder builder, ModelConfig models) {
        return builder.clone()
                .defaultOptions(AnthropicChatOptions.builder().model(models.judge()))
                .build();
    }
}

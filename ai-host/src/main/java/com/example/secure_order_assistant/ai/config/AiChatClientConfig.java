package com.example.secure_order_assistant.ai.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.session.compaction.ChatModelSummarizer;
import org.springframework.ai.session.compaction.TurnCountTrigger;
import org.springframework.ai.session.compaction.WindowCompactionStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiChatClientConfig {

    @Bean
    public ChatClient generalChatClient(ChatModel chatModel, SessionService sessionService) {
        return ChatClient.builder(chatModel)
                .defaultAdvisors(
                        SessionAdvisors.builder(sessionService)
                                .compaction(
                                        new TurnCountTrigger(3),
                                        WindowCompactionStrategy.builder()
                                                .lastTurns(2)
                                                .summarizer(
                                                        ChatModelSummarizer.builder(chatModel)
                                                                .build()
                                                )
                                                .build()
                                )
                                .build()
                )
                .build();
    }
}

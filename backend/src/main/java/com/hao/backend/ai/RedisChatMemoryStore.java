package com.hao.backend.ai;

import java.time.Duration;
import java.util.Collections;
import java.util.List;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ChatMessageDeserializer;
import dev.langchain4j.data.message.ChatMessageSerializer;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;

@Component 
public class RedisChatMemoryStore implements ChatMemoryStore{
    
    private static final String CHAT_MEMORY_KEY_PREFIX = "codeGen:chatMemory:";
    // 默认1天过期
    private static final Duration TTL = Duration.ofDays(1);

    private final StringRedisTemplate redisTemplate;

    public RedisChatMemoryStore(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void deleteMessages(Object memoryId) {
        redisTemplate.delete(key(memoryId));
    }

    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        String messageJson = redisTemplate.opsForValue().get(key(memoryId));
        if(messageJson == null || messageJson.isBlank()) {
            return Collections.emptyList();
        }
        // 调用LangChain4j的反序列化方法，将JSON转换为ChatMessage列表
        return ChatMessageDeserializer.messagesFromJson(messageJson);
    }

    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        String messageJson = ChatMessageSerializer.messagesToJson(messages);
        redisTemplate.opsForValue().set(key(memoryId), messageJson, TTL);
    }



    private String key(Object memoryId) {
        return CHAT_MEMORY_KEY_PREFIX + memoryId;
    }
    
}

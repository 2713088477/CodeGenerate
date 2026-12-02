package com.hao.backend.model.vo;

import java.time.LocalDateTime;

import org.springframework.beans.BeanUtils;

import com.hao.backend.model.entity.ChatHistory;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class ChatHistoryVO {

    @Schema(type = "string")
    private Long id;

    /** user 或 ai */
    private String messageType;

    /** user 为提问原文，ai 为模型返回的完整 JSON */
    private String content;

    private LocalDateTime createdAt;

    public static ChatHistoryVO from(ChatHistory history) {
        ChatHistoryVO vo = new ChatHistoryVO();
        BeanUtils.copyProperties(history, vo);
        return vo;
    }
}

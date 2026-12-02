package com.hao.backend.model.vo;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class ChatHistoryCursorVO {

    /** 本页消息，按 id 从早到晚 */
    private List<ChatHistoryVO> records;

    /** 更早一页的游标。没有更早的消息时为 null */
    @Schema(type = "string")
    private Long nextCursor;
}

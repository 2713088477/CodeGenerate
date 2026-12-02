package com.hao.backend.service;

import com.hao.backend.model.entity.ChatHistory;
import com.hao.backend.model.enums.ChatMessageTypeEnum;
import com.hao.backend.model.vo.ChatHistoryCursorVO;
import com.mybatisflex.core.service.IService;

/**
 * 对话历史 服务层。
 *
 * @author <a href="https://github.com/2713088477">艺艺生辉</a>
 */
public interface ChatHistoryService extends IService<ChatHistory> {

    /**
     * 保存一条对话消息。用户消息存提问原文，AI 消息存模型返回的完整 JSON。
     * @param appId 应用 id
     * @param messageType 消息类型，详情见{@link ChatMessageTypeEnum}
     * @param content 消息内容
     */
    void saveMessage(Long appId, ChatMessageTypeEnum messageType, String content);

    /**
     * 按游标取一页历史。不传 cursor 时取最新的 15 条；传入时取 id 更小的更早 15 条。
     * 返回按 id 从早到晚排列。没有更早消息时 nextCursor 为 null。
     * @param appId 应用 id
     * @param cursor 上一页最小的消息 id，首页传 null
     */
    ChatHistoryCursorVO listByCursor(Long appId, Long cursor);

    /**
     * 删除应用下的全部对话历史（逻辑删除）。应用没有任何消息时不报错。
     * @param appId 应用 id
     */
    void removeByAppId(Long appId);
}

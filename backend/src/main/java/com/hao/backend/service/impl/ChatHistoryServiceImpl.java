package com.hao.backend.service.impl;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import com.hao.backend.common.ResponseCode;
import com.hao.backend.common.ThrowUtil;
import com.hao.backend.mapper.ChatHistoryMapper;
import com.hao.backend.model.entity.ChatHistory;
import com.hao.backend.model.enums.ChatMessageTypeEnum;
import com.hao.backend.model.vo.ChatHistoryCursorVO;
import com.hao.backend.model.vo.ChatHistoryVO;
import com.hao.backend.service.ChatHistoryService;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.spring.service.impl.ServiceImpl;

/**
 * 对话历史 服务层实现。
 *
 * @author <a href="https://github.com/2713088477">艺艺生辉</a>
 */
@Service
public class ChatHistoryServiceImpl extends ServiceImpl<ChatHistoryMapper, ChatHistory> implements ChatHistoryService {

    /** 固定页大小。多取 1 条用来判断还有没有更早的消息 */
    private static final int PAGE_SIZE = 15;

    @Override
    public void saveMessage(Long appId, ChatMessageTypeEnum messageType, String content) {
        ThrowUtil.throwIf(appId == null, ResponseCode.PARAMS_ERROR, "应用id不能为空");
        ThrowUtil.throwIf(messageType == null, ResponseCode.PARAMS_ERROR, "消息类型不能为空");
        String text = StringUtils.trimToNull(content);
        ThrowUtil.throwIf(text == null, ResponseCode.PARAMS_ERROR, "消息内容不能为空");

        ChatHistory history = new ChatHistory();
        history.setAppId(appId);
        history.setMessageType(messageType.getValue());
        history.setContent(text);
        boolean saved = save(history);
        ThrowUtil.throwIf(!saved, ResponseCode.INTERNAL_SERVER_ERROR, "保存对话消息失败");
    }

    @Override
    public ChatHistoryCursorVO listByCursor(Long appId, Long cursor) {
        // 走 idx_appId_id：按应用取出比游标更早的消息，倒序便于从最新往回翻
        QueryWrapper query = QueryWrapper.create()
                .eq(ChatHistory::getAppId, appId)
                .lt(ChatHistory::getId, cursor, cursor != null)
                .orderBy(ChatHistory::getId, false)
                .limit(PAGE_SIZE + 1);
        List<ChatHistory> rows = new ArrayList<>(list(query));
        boolean hasMore = rows.size() > PAGE_SIZE;
        if (hasMore) {
            rows.remove(rows.size() - 1);
        }
        // 取这次查询的最早的消息，作为下一页游标
        Long nextCursor = hasMore ? rows.get(rows.size() - 1).getId() : null;
        Collections.reverse(rows);

        ChatHistoryCursorVO result = new ChatHistoryCursorVO();
        result.setRecords(rows.stream().map(ChatHistoryVO::from).toList());
        result.setNextCursor(nextCursor);
        return result;
    }

    @Override
    public void removeByAppId(Long appId) {
        ThrowUtil.throwIf(appId == null, ResponseCode.PARAMS_ERROR, "应用id不能为空");
        remove(QueryWrapper.create().eq(ChatHistory::getAppId, appId));
    }
}

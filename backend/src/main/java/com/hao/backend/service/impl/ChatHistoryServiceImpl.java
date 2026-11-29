package com.hao.backend.service.impl;

import com.mybatisflex.spring.service.impl.ServiceImpl;
import com.hao.backend.model.entity.ChatHistory;
import com.hao.backend.mapper.ChatHistoryMapper;
import com.hao.backend.service.ChatHistoryService;
import org.springframework.stereotype.Service;

/**
 * 对话历史 服务层实现。
 *
 * @author <a href="https://github.com/2713088477">艺艺生辉</a>
 */
@Service
public class ChatHistoryServiceImpl extends ServiceImpl<ChatHistoryMapper, ChatHistory>  implements ChatHistoryService{

}

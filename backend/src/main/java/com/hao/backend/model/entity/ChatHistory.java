package com.hao.backend.model.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.io.Serializable;
import java.time.LocalDateTime;

import java.io.Serial;

import com.mybatisflex.core.keygen.KeyGenerators;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 对话历史 实体类。
 *
 * @author <a href="https://github.com/2713088477">艺艺生辉</a>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("chat_history")
public class ChatHistory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * id
     */
    @Id(keyType = KeyType.Generator,value = KeyGenerators.snowFlakeId)
    private Long id;

    /**
     * 应用 id
     */
    @Column("appId")
    private Long appId;

    /**
     * 消息类型 user:用户 ai:助手
     */
    @Column("messageType")
    private String messageType;

    /**
     * user 为原文，ai 为模型返回的完整 JSON
     */
    private String content;

    /**
     * 是否删除
     */
    @Column(value = "isDeleted", isLogicDelete = true)
    private Boolean isDeleted;

    /**
     * 创建时间
     */
    @Column("createdAt")
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @Column("updatedAt")
    private LocalDateTime updatedAt;

}

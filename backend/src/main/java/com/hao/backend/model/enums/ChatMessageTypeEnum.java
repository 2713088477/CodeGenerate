package com.hao.backend.model.enums;

import java.util.Arrays;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ChatMessageTypeEnum {

    USER("用户", "user"),
    AI("助手", "ai");

    private final String text;
    private final String value;

    public static ChatMessageTypeEnum fromValue(String value) {
        return Arrays.stream(values())
                .filter(type -> type.value.equals(value))
                .findFirst()
                .orElse(null);
    }
}

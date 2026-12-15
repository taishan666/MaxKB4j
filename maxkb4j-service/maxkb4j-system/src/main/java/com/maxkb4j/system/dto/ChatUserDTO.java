package com.maxkb4j.system.dto;

import com.maxkb4j.system.entity.ChatUserEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@EqualsAndHashCode(callSuper = true)
@Data
public class ChatUserDTO extends ChatUserEntity {
    private List<String> userGroupIds;
}

package com.maxkb4j.system.vo;

import com.maxkb4j.system.entity.ChatUserEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@EqualsAndHashCode(callSuper = true)
@Data
public class ChatUserVO extends ChatUserEntity {
    private List<String> userGroupIds;
    private List<String> userGroupNames;
}

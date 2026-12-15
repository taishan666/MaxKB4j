package com.maxkb4j.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @author tarzan
 * @date 2024-12-25 11:27:27
 */
@AllArgsConstructor
@NoArgsConstructor
@Data
@TableName(value = "chat_user_group",autoResultMap = true)
public class ChatUserGroupEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String name;

} 

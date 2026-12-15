package com.maxkb4j.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.maxkb4j.system.entity.ChatUserEntity;
import com.maxkb4j.system.vo.ChatUserSimpleVO;
import com.maxkb4j.system.vo.ChatUserVO;
import com.maxkb4j.user.dto.UserQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;


/**
 * @author tarzan
 * @date 2024-12-25 11:27:27
 */
@Mapper
public interface ChatUserMapper extends BaseMapper<ChatUserEntity>{
    IPage<ChatUserVO> pageList(Page<ChatUserEntity> userPage, @Param("query") UserQuery query);

    IPage<ChatUserSimpleVO> groupPageList(Page<ChatUserEntity> userPage, String groupId, UserQuery query);
}

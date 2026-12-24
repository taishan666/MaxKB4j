package com.maxkb4j.system.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.maxkb4j.system.dto.ChatUserDTO;
import com.maxkb4j.system.dto.ChatUserRePasswordDTO;
import com.maxkb4j.system.dto.UserAddGroupDTO;
import com.maxkb4j.system.entity.ChatUserEntity;
import com.maxkb4j.system.vo.ChatUserSimpleVO;
import com.maxkb4j.system.vo.ChatUserVO;
import com.maxkb4j.user.dto.UserQuery;

import java.util.List;

public interface IChatUserService extends IChatUserApi,IService<ChatUserEntity> {

    IPage<ChatUserVO> pageList(Page<ChatUserEntity> userPage, UserQuery query);
    IPage<ChatUserSimpleVO> groupPageList(Page<ChatUserEntity> userPage, String groupId, UserQuery query);

    /**
     * 重置对话用户口令，仅本地（LOCAL）来源用户允许修改。
     *
     * @param userId 对话用户ID
     * @param dto    口令信息，支持 encryptedData 加密传输
     */
    boolean rePassword(String userId, ChatUserRePasswordDTO dto);

    boolean saveUser(ChatUserDTO dto);

    boolean updateUser(ChatUserDTO dto);

    boolean delete(String id);

    boolean batchDelete(List<String> ids);

    boolean batchAddGroup(UserAddGroupDTO dto);

    List<ChatUserEntity> userList(UserQuery dto);
}

package com.maxkb4j.user.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.maxkb4j.user.dto.UserDTO;
import com.maxkb4j.user.dto.UserQuery;

import java.util.Map;
import java.util.Set;

public interface IUserService {
    boolean existsUsers();
    void createDefaultAdminUser();
    Set<String> getRoleById(String userId);

    Map<String, String> getNicknameMap();

    String getUsername(String userId);

    String getNickname(String userId);

    String getLanguage(String userId);

    UserDTO getByUsernameOrEmail(String username, String email);

    void saveDTO(UserDTO user);

    IPage<UserDTO> pageList(String role, int current, int size, UserQuery query);

    Boolean removeMember(String role, String id);
}

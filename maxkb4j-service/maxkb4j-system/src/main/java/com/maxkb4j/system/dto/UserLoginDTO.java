package com.maxkb4j.system.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class UserLoginDTO {
    @NotBlank(message = "用户名不能为空")
    private String username;
    private String password;
    @NotBlank(message = "密码不能为空")
    private String encryptedData;
    @NotBlank(message = "验证码不能为空")
    private String captcha;
}

package com.example.vnollxonlinejudge.model.dto.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

@Data
public class UpdateUserInfoDTO {
    @Email(message = "邮箱格式不正确")
    private String email;

    @Size(min = 2, max = 20, message = "用户名长度必须在2-20位之间")
    private String name;

    private String option;
    private String verifyCode;
    private String signature;
    private MultipartFile avatar;
}

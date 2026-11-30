package com.example.vnollxonlinejudge.model.dto.admin;

import lombok.Data;

import java.util.List;

@Data
public class AdminSaveNotificationDTO {
    private String title;
    private String description;
    private List<Long> targetUserIds;
}

package com.example.vnollxonlinejudge.model.dto.judge;

import lombok.Data;

@Data
public class TestCodeDTO {
    private String code;
    private String problemId;
    private String option;
    private String inputExample;
    private String outputExample;
    private Boolean customTest;
}

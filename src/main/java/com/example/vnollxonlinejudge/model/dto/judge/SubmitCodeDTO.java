package com.example.vnollxonlinejudge.model.dto.judge;

import lombok.Data;


@Data
public class SubmitCodeDTO {
    private String code;
    private String option;
    private String problemId;
    private String competitionId;
}

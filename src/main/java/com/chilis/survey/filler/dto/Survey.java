package com.chilis.survey.filler.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class Survey {
    private String email;
    private String storeId;
    private Long locationId;
    private SurveyStatus status;
}

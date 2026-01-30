package com.chilis.survey.filler.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StartSessionRequest {
    @Builder.Default
    private Long merchantId = 2508L;
    private Long locationId;
    private Long questionnaireId;
    private String emailAddress;
}

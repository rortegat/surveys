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
    @Builder.Default
    private Long locationId = 62543L;
    @Builder.Default
    private Long questionnaireId = 5078L;
    private String emailAddress;
}

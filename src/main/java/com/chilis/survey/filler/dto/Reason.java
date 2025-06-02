package com.chilis.survey.filler.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Reason {
    private Long reasonsId;
    @Builder.Default
    private Integer impact = 1;
}

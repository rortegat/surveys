package com.chilis.survey.filler.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Answer {
    private Long questionId;
    private Long answerId;
    @Builder.Default
    private Integer weightless = 1;
    private Integer weight;
    private String answerText;
}

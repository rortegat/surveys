package com.chilis.survey.filler.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class Answer {
    private Long questionId;
    private Long answerId;
    private Integer weightless;
    private Integer weight;
    private String answerText;
}

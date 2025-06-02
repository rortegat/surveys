package com.chilis.survey.filler.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Questionnaire {
    @Builder.Default
    private Long questionnaireId = 5078L;
    @Builder.Default
    private Integer rating = 5;
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX", timezone = "America/Mexico_City")
    private ZonedDateTime dateTimeExperiencedLocal;
    private String email;
    private String sessionid;
    private Integer surveyTimeInSeconds;
    @Builder.Default
    private Integer viewportWidth = 1207;
    @Builder.Default
    private Integer viewportHeight = 953;
    @Builder.Default
    private Long locationsId = 62543L;
    private Set<Answer> answers;
    private Set<Snapshot> snapshots;
}

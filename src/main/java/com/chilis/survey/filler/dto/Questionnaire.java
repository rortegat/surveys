package com.chilis.survey.filler.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;
import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class Questionnaire {
    private Long questionnaireId;
    private Integer rating;
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX", timezone = "America/Mexico_City")
    private ZonedDateTime dateTimeExperiencedLocal;
    private String email;
    private String sessionid;
    private Integer surveyTimeInSeconds;
    private Integer viewportWidth;
    private Integer viewportHeight;
    private Long locationsId;
    private Set<Answer> answers;
    private Set<Snapshot> snapshots;
}

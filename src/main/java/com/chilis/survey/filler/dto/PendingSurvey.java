package com.chilis.survey.filler.dto;

import lombok.Data;

@Data
public class PendingSurvey {
    final String email;
    final String storeId;
    final Long locationId;
}

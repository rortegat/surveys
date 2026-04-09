package com.chilis.survey.filler.service;

import com.chilis.survey.filler.dto.PendingSurvey;

import java.util.List;

public interface SurveyService {
    void sendSurveys(Integer qty, String storeId, Long locationId);
    List<PendingSurvey> getPendingSurveys();
}

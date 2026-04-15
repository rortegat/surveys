package com.chilis.survey.filler.service;

import com.chilis.survey.filler.dto.Survey;

import java.util.List;

public interface SurveyService {
    void sendSurveys(Integer qty, String storeId, Long locationId);
    List<Survey> getPendingSurveys();
    List<Survey> getCompletedSurveys();
    void cleanCompletedSurveys();
}

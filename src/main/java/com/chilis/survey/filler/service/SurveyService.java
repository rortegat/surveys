package com.chilis.survey.filler.service;

public interface SurveyService {
    void sendSurveys(Integer qty, String storeId, Long locationId);
}

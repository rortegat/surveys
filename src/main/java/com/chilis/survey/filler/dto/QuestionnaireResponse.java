package com.chilis.survey.filler.dto;

import lombok.Data;

@Data
public class QuestionnaireResponse {
    private Boolean result;
    private Customer customer;
    private Survey survey;

    @Data
    public static class Customer {
        private Long id;
        private Long userId;
        private Boolean activated;
        private String email;
    }


    @Data
    public static class Survey {
        private Long id;
        private Boolean alreadyCompleted;
    }
}

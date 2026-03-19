package com.chilis.survey.filler;

import com.chilis.survey.filler.service.SurveyService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/surveys")
@RequiredArgsConstructor
public class SurveySenderController {

    private final SurveyService surveyService;

    @GetMapping("/send")
    public void sendSurveys(@RequestParam Integer qty,
                           @RequestParam String storeId,
                           @RequestParam Long locationId) {
        surveyService.sendSurveys(qty, storeId, locationId);
    }

}

package com.chilis.survey.filler;

import com.chilis.survey.filler.dto.Survey;
import com.chilis.survey.filler.service.SurveyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/surveys")
@RequiredArgsConstructor
public class SurveySenderController {

    private final SurveyService surveyService;

    @GetMapping
    public String showForm() {
        return "survey-form";
    }

    @PostMapping("/send")
    public String sendSurveys(@RequestParam Integer qty,
                              @RequestParam String storeId,
                              @RequestParam Long locationId,
                              RedirectAttributes redirectAttributes) {
        surveyService.sendSurveys(qty, storeId, locationId);
        redirectAttributes.addFlashAttribute("success",
                "Encuestas agregadas satisfactoriamente a la cola de envío.");
        return "redirect:/surveys";
    }

    @GetMapping("/pending")
    @ResponseBody
    public List<Survey> getPendingSurveys() {
        return surveyService.getPendingSurveys();
    }

    @GetMapping("/completed")
    @ResponseBody
    public List<Survey> getCompletedSurveys() {
        return surveyService.getCompletedSurveys();
    }

    @DeleteMapping("/clean")
    @ResponseBody
    public void cleanCompletedSurveys() {
        surveyService.cleanCompletedSurveys();
    }

}

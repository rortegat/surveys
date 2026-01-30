package com.chilis.survey.filler.service;

import com.chilis.survey.filler.dto.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import net.datafaker.Faker;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.*;

@Slf4j
@Service
public class SurveyServiceImpl implements SurveyService {

    private static final String[] DOMAINS = {"gmail.com", "outlook.com", "hotmail.com"};
    private static final String[] CHARACTERS = {"", "_", "."};
    private static final String[] AGE_RANGES = {"18-25", "26-35", "36-45", "46-55"};
        private static final String STORE_ID = "5078"; // CDMX
        private static final long LOCATION_ID = 62543L; // CDMX
//    private static final String STORE_ID = "6877"; // Querétaro
//    private static final long LOCATION_ID = 64222L; // Querétaro

    private final Random random = new Random();

    @Autowired
    @Qualifier("webClientCom")
    private WebClient webClientCom;

    @Autowired
    @Qualifier("webClientIo")
    private WebClient webClientIo;

    private final Faker faker = new Faker(new Locale("es", "MX"));
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Override
    public void sendSurveys(Integer qty) {
        log.info("Request received. Starting to send {} surveys in the background...", qty);
        Set<String> emails = emailsGenerator(qty);
        Flux.fromIterable(emails)
                .flatMap(email -> createSurvey(email)
                        .doOnSuccess(completeFatigueResponse ->
                                log.info("Fatigue Completed: {}", completeFatigueResponse))
                        .onErrorResume(error -> {
                            log.error("Failed to submit survey for email: {}", email, error);
                            return Mono.empty();
                        }))
                .count()
                .subscribe(count -> log.info("Total sent: {} of {} requested surveys.", count, emails.size()));
    }

    private Mono<FatigueResponse> createSurvey(String email) {
        ZonedDateTime now = ZonedDateTime.now(ZoneId.of("America/Mexico_City"));
        ZonedDateTime datetime = now.minusDays(random.nextInt(1, 5))
                .withHour(random.nextInt(8, 23)).withMinute(30).withSecond(0).withNano(0);
        return startFatigue().flatMap(fatigueResponse -> {
            log.info("fatigue response: {}", fatigueResponse);
            return startSession(email)
                    .flatMap(sessionResponse -> {
                        log.info("session response: {}", sessionResponse);
                        int millis = random.nextInt(190_000, 230_000);
                        return tickFatigue(fatigueResponse.getFatigue())
                                .delayElement(Duration.ofMillis(millis))
                                .then(Mono.just(fatigueResponse))
                                .flatMap(tickedResponse -> {
                                    log.info("tick response: {}", tickedResponse);
                                    return submitQuestionnaire(email, sessionResponse.getSessionId(), datetime, millis / 1000)
                                            .flatMap(submitted -> {
                                                log.info("submit response: {}", submitted);
                                                return completeFatigue(tickedResponse.getFatigue());
                                            });
                                });
                    });
        });
    }

    private Set<String> emailsGenerator(Integer qty) {
        var emails = new HashSet<String>();
        for (int i = 0; i < qty; i++) {
            String firstName = normalize(faker.name().firstName().toLowerCase());
            String lastName = normalize(faker.name().lastName().toLowerCase());

            String domain = DOMAINS[random.nextInt(DOMAINS.length)];
            String character = CHARACTERS[random.nextInt(CHARACTERS.length)];
            String email = firstName + character + lastName + random.nextInt(9999) + "@" + domain;
            emails.add(email);
        }
        return emails;
    }

    private String normalize(String input) {
        return java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replaceAll("[^a-z0-9]", ""); // Remove special chars
    }

    private Mono<FatigueResponse> startFatigue() {
        return webClientCom.post()
                .uri("/v2/api/questionnaire/" + STORE_ID + "/fatigue/start")
                .retrieve()
                .bodyToMono(FatigueResponse.class);
    }

    private Mono<FatigueResponse> tickFatigue(Fatigue fatigue) {
        fatigue.setLastCompletedIndex(6);
        fatigue.setTotalQuestionsDisplayed(7);
        return webClientCom.post()
                .uri("/v2/api/questionnaire/" + STORE_ID + "/fatigue/tick")
                .bodyValue(fatigue)
                .retrieve()
                .bodyToMono(FatigueResponse.class);
    }

    private Mono<FatigueResponse> completeFatigue(Fatigue fatigue) {
        return webClientCom.post()
                .uri("/v2/api/questionnaire/" + STORE_ID + "/fatigue/complete")
                .bodyValue(fatigue)
                .retrieve()
                .bodyToMono(FatigueResponse.class);
    }

    private Mono<SessionResponse> startSession(String email) {
        var sessionRequest = StartSessionRequest.builder()
                .questionnaireId(Long.valueOf(STORE_ID))
                .locationId(LOCATION_ID)
                .emailAddress(email)
                .build();

        return webClientIo.post()
                .uri("/surveys/api/customer-survey/start-session")
                .bodyValue(sessionRequest)
                .retrieve()
                .onStatus(HttpStatusCode::is5xxServerError, clientResponse -> {
                    log.error("[startSession] Api Call Error with status code {}", clientResponse.statusCode());
                    throw new IllegalArgumentException("WebClient error while getting device users");
                })
                .bodyToMono(SessionResponse.class);
    }

    private Mono<QuestionnaireResponse> submitQuestionnaire(String email, String sessionId, ZonedDateTime dateTime, Integer seconds) {

        Questionnaire questionnaire = loadQuestionnaire();
        questionnaire.setQuestionnaireId(Long.valueOf(STORE_ID));
        questionnaire.setDateTimeExperiencedLocal(dateTime);
        questionnaire.setEmail(email);
        questionnaire.setSessionid(sessionId);
        questionnaire.setSurveyTimeInSeconds(seconds);

        for (var answer : questionnaire.getAnswers()) {
            if (Set.of(77821L, 109638L).contains(answer.getQuestionId())) {
                answer.setAnswerText(AGE_RANGES[random.nextInt(AGE_RANGES.length)]);
            }
        }

        setRandomComment("food.txt", 1L, questionnaire);
        setRandomComment("service.txt", 2L, questionnaire);
        setRandomComment("order-accuracy.txt", 5L, questionnaire);
        setRandomComment("kindness.txt", 6L, questionnaire);
        setRandomComment("cleaning.txt", 7L, questionnaire);
        setRandomComment("place.txt", 8L, questionnaire);

        try {
            log.info("Request body: {}", mapper.writeValueAsString(questionnaire));
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
        return webClientIo.post()
                .uri("/surveys/api/customer-survey/submit")
                .bodyValue(questionnaire)
                .retrieve()
                .bodyToMono(QuestionnaireResponse.class);
    }

    private Questionnaire loadQuestionnaire() {
        try (InputStream inputStream = getClass().getResourceAsStream("/requests/" + STORE_ID + ".json")) {
            if (inputStream == null) {
                throw new RuntimeException("Resource not found: /requests/" + STORE_ID + ".json");
            }
            return mapper.readValue(inputStream, Questionnaire.class);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load questionnaire from resources", e);
        }
    }

    private List<String> loadComments(String fileName) {
        try {
            var resource = new ClassPathResource("comments/" + fileName);
            try (var reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                return reader.lines().filter(line -> !line.isBlank()).toList();
            }
        } catch (Exception e) {
            throw new IllegalStateException("Error loading reviews file", e);
        }
    }

    private void setRandomComment(String fileName, Long snapshotId, Questionnaire questionnaire) {
        var comments = loadComments(fileName);

        if (CollectionUtils.isEmpty(comments)) {
            return;
        }

        var randomComment = comments.get(random.nextInt(comments.size()));

        questionnaire.getSnapshots().stream()
                .filter(snapshot -> snapshotId.equals(snapshot.getSnapshotId()))
                .findFirst()
                .ifPresent(snapshot -> snapshot.setComment(randomComment));
    }

}

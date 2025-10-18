package com.chilis.survey.filler.service;

import com.chilis.survey.filler.dto.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import net.datafaker.Faker;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashSet;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

@Slf4j
@Service
public class SurveyServiceImpl implements SurveyService {

    private static final String[] DOMAINS = {"gmail.com", "outlook.com", "hotmail.com"};
    private static final String[] CHARACTERS = {"", "_", "."};
    private static final String[] AGE_RANGES = {"18-25", "26-35", "36-45", "46-55"};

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
                        .doOnSuccess(response -> log.info("Successfully submitted: {}", email))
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
            return startSession(email).flatMap(sessionResponse -> {
                log.info("session response: {}", sessionResponse);
                return tickFatigue(fatigueResponse.getFatigue()).flatMap(tickedResponse -> {
                    log.info("tick response: {}", tickedResponse);
                    return submitQuestionnaire(email, sessionResponse.getSessionId(), datetime).flatMap(submitted -> {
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
                .uri("/v2/api/questionnaire/5078/fatigue/start")
                .retrieve()
                .bodyToMono(FatigueResponse.class);
    }

    private Mono<FatigueResponse> tickFatigue(Fatigue fatigue) {
        fatigue.setLastCompletedIndex(6);
        fatigue.setTotalQuestionsDisplayed(7);
        return webClientCom.post()
                .uri("/v2/api/questionnaire/5078/fatigue/tick")
                .bodyValue(fatigue)
                .retrieve()
                .bodyToMono(FatigueResponse.class);
    }

    private Mono<FatigueResponse> completeFatigue(Fatigue fatigue) {
        return webClientCom.post()
                .uri("/v2/api/questionnaire/5078/fatigue/tick")
                .bodyValue(fatigue)
                .retrieve()
                .bodyToMono(FatigueResponse.class);
    }

    private Mono<SessionResponse> startSession(String email) {
        var sessionRequest = StartSessionRequest.builder()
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

    private Mono<QuestionnaireResponse> submitQuestionnaire(String email, String sessionId, ZonedDateTime dateTime) {
        String ageRange = AGE_RANGES[random.nextInt(AGE_RANGES.length)];
        var questionnaireRequest = Questionnaire.builder()
                .dateTimeExperiencedLocal(dateTime)
                .email(email)
                .sessionid(sessionId)
                .surveyTimeInSeconds(390)
                .answers(Set.of(
                        Answer.builder().questionId(77813L).answerId(64895L).weight(67).answerText("Every 1-2 weeks or more").build(),
                        Answer.builder().questionId(77817L).answerId(33986L).weight(100).answerText("Yes").build(),
                        Answer.builder().questionId(86089L).answerId(67596L).weight(100).answerText("Yes").build(),
                        Answer.builder().questionId(77818L).answerId(56424L).weight(0).answerText("No").build(),
                        Answer.builder().questionId(77821L).answerId(33993L).weight(80).answerText(ageRange).build(),
                        Answer.builder().questionId(85899L).answerId(67394L).weight(0).answerText("No").build(),
                        Answer.builder().questionId(77822L).answerId(null).weight(0).answerText("").build()
                ))
                .snapshots(Set.of(
                        Snapshot.builder().snapshotId(1L).reasons(Set.of(
                                Reason.builder().reasonsId(6779L).build(),
                                Reason.builder().reasonsId(6780L).build(),
                                Reason.builder().reasonsId(6781L).build(),
                                Reason.builder().reasonsId(6782L).build()
                        )).build(),
                        Snapshot.builder().snapshotId(2L).reasons(Set.of(
                                Reason.builder().reasonsId(6L).build(),
                                Reason.builder().reasonsId(6773L).build(),
                                Reason.builder().reasonsId(6775L).build(),
                                Reason.builder().reasonsId(6776L).build()
                        )).build(),
                        Snapshot.builder().snapshotId(5L).reasons(Set.of(
                                Reason.builder().reasonsId(26L).build(),
                                Reason.builder().reasonsId(27L).build(),
                                Reason.builder().reasonsId(261L).build(),
                                Reason.builder().reasonsId(6778L).build(),
                                Reason.builder().reasonsId(6785L).build()
                        )).build(),
                        Snapshot.builder().snapshotId(6L).reasons(Set.of(
                                Reason.builder().reasonsId(32L).build(),
                                Reason.builder().reasonsId(33L).build(),
                                Reason.builder().reasonsId(46L).build()
                        )).build(),
                        Snapshot.builder().snapshotId(7L).reasons(Set.of(
                                Reason.builder().reasonsId(40L).build(),
                                Reason.builder().reasonsId(55L).build(),
                                Reason.builder().reasonsId(6783L).build(),
                                Reason.builder().reasonsId(6784L).build()
                        )).build(),
                        Snapshot.builder().snapshotId(8L).reasons(Set.of(
                                Reason.builder().reasonsId(56L).build(),
                                Reason.builder().reasonsId(57L).build(),
                                Reason.builder().reasonsId(64L).build(),
                                Reason.builder().reasonsId(6772L).build()
                        )).build()
                ))
                .build();
        try {
            log.info("Request body: {}", mapper.writeValueAsString(questionnaireRequest));
        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }
        return webClientIo.post()
                .uri("/surveys/api/customer-survey/submit")
                .bodyValue(questionnaireRequest)
                .retrieve()
                .bodyToMono(QuestionnaireResponse.class);
    }

}

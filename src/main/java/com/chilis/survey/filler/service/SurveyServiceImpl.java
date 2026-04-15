package com.chilis.survey.filler.service;

import com.chilis.survey.filler.dto.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.netty.handler.timeout.ReadTimeoutException;
import io.netty.handler.timeout.WriteTimeoutException;
import lombok.extern.slf4j.Slf4j;
import net.datafaker.Faker;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatusCode;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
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

    private final List<Survey> surveys = new ArrayList<>();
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
    public void sendSurveys(Integer qty, String storeId, Long locationId) {
        log.info("Request received. Enqueuing {} surveys Store: {} Location: {} for scheduled sending...", qty, storeId, locationId);
        Set<String> emails = emailsGenerator(qty);
        for (String email : emails) {
            surveys.add(new Survey(email, storeId, locationId, SurveyStatus.PENDING));
        }
        log.info("Enqueued {} emails for survey sending for store {}.", emails.size(), storeId);
    }

    @Override
    public List<Survey> getPendingSurveys() {
        return surveys.stream()
                .filter(s -> s.getStatus() == SurveyStatus.PENDING || s.getStatus() == SurveyStatus.PROCESSING)
                .toList();
    }

    @Override
    public List<Survey> getCompletedSurveys() {
        return surveys.stream()
                .filter(s -> s.getStatus() == SurveyStatus.SUCCESS || s.getStatus() == SurveyStatus.FAILED)
                .toList();
    }

    @Override
    public void cleanCompletedSurveys() {
        int beforeSize = surveys.size();
        surveys.removeIf(s -> s.getStatus() == SurveyStatus.SUCCESS || s.getStatus() == SurveyStatus.FAILED);
        int removed = beforeSize - surveys.size();
        log.info("Cleaned {} completed surveys from the list.", removed);
    }

    @Scheduled(fixedDelay = 333_333)
    public void processPendingSurveys() {
        // Get pending surveys grouped by store
        Map<String, List<Survey>> pendingByStore = surveys.stream()
                .filter(s -> s.getStatus() == SurveyStatus.PENDING)
                .collect(java.util.stream.Collectors.groupingBy(Survey::getStoreId));

        // Process one pending survey per store
        for (Map.Entry<String, List<Survey>> entry : pendingByStore.entrySet()) {
            String storeId = entry.getKey();
            List<Survey> storeSurveys = entry.getValue();

            if (!storeSurveys.isEmpty()) {
                Survey pending = storeSurveys.get(0);
                // Update status to Processing
                pending.setStatus(SurveyStatus.PROCESSING);
                log.info("Processing survey for email: {} (storeId: {})", pending.getEmail(), storeId);

                createSurvey(pending.getEmail(), storeId, pending.getLocationId())
                        .doOnSuccess(resp -> {
                            pending.setStatus(SurveyStatus.SUCCESS);
                            log.info("Survey sent successfully for email: {} (storeId: {})", pending.getEmail(), storeId);
                        })
                        .doOnError(err -> {
                            pending.setStatus(SurveyStatus.FAILED);
                            log.error("Failed to send survey for email: {} (storeId: {})", pending.getEmail(), storeId, err);
                        })
                        .subscribe();
            }
        }
    }

    private Mono<FatigueResponse> createSurvey(String email, String storeId, Long locationId) {
        ZonedDateTime now = ZonedDateTime.now(ZoneId.of("America/Mexico_City"));
        ZonedDateTime datetime = now.withHour(random.nextInt(8, now.getHour()))
                .withMinute(30).withSecond(0).withNano(0);
        return startFatigue(storeId)
                .flatMap(fatigueResponse -> startSession(email, storeId, locationId)
                        .flatMap(sessionResponse -> {
                            var millis = Duration.ofMillis(random.nextInt(150_000, 200_000));
                            return tickFatigue(fatigueResponse.getFatigue(), storeId)
                                    .delayElement(millis)
                                    .then(Mono.just(fatigueResponse))
                                    .flatMap(tickedResponse ->
                                            submitQuestionnaire(email, sessionResponse.getSessionId(), datetime, millis.toSeconds(), storeId)
                                                    .flatMap(submitted -> completeFatigue(tickedResponse.getFatigue(), storeId))
                                    );
                        })
                );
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

    private Mono<FatigueResponse> startFatigue(String storeId) {
        return webClientCom.post()
                .uri("/v2/api/questionnaire/" + storeId + "/fatigue/start")
                .retrieve()
                .bodyToMono(FatigueResponse.class)
                .retryWhen(Retry.backoff(3, Duration.ofSeconds(2))
                        .doBeforeRetry(signal -> log.warn("Retrying startFatigue for store {} (attempt {})", storeId, signal.totalRetries() + 1))
                        .filter(this::isRetryable)
                );
    }

    private Mono<FatigueResponse> tickFatigue(Fatigue fatigue, String storeId) {
        fatigue.setLastCompletedIndex(6);
        fatigue.setTotalQuestionsDisplayed(7);
        return webClientCom.post()
                .uri("/v2/api/questionnaire/" + storeId + "/fatigue/tick")
                .bodyValue(fatigue)
                .retrieve()
                .bodyToMono(FatigueResponse.class)
                .retryWhen(Retry.backoff(3, Duration.ofSeconds(2))
                        .doBeforeRetry(signal -> log.warn("Retrying tickFatigue for store {} (attempt {})", storeId, signal.totalRetries() + 1))
                        .filter(this::isRetryable)
                );
    }

    private Mono<FatigueResponse> completeFatigue(Fatigue fatigue, String storeId) {
        return webClientCom.post()
                .uri("/v2/api/questionnaire/" + storeId + "/fatigue/complete")
                .bodyValue(fatigue)
                .retrieve()
                .bodyToMono(FatigueResponse.class)
                .retryWhen(Retry.backoff(3, Duration.ofSeconds(2))
                        .doBeforeRetry(signal -> log.warn("Retrying completeFatigue for store {} (attempt {})", storeId, signal.totalRetries() + 1))
                        .filter(this::isRetryable)
                );
    }

    private Mono<SessionResponse> startSession(String email, String storeId, Long locationId) {
        var sessionRequest = StartSessionRequest.builder()
                .questionnaireId(Long.valueOf(storeId))
                .locationId(locationId)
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
                .bodyToMono(SessionResponse.class)
                .retryWhen(Retry.backoff(3, Duration.ofSeconds(2))
                        .doBeforeRetry(signal -> log.warn("Retrying startSession for email: {} (attempt {})", email, signal.totalRetries() + 1))
                        .filter(this::isRetryable)
                );
    }

    private Mono<QuestionnaireResponse> submitQuestionnaire(String email, String sessionId, ZonedDateTime dateTime, Long seconds, String storeId) {

        Questionnaire questionnaire = loadQuestionnaire(storeId);
        questionnaire.setQuestionnaireId(Long.valueOf(storeId));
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
                .bodyToMono(QuestionnaireResponse.class)
                .retryWhen(Retry.backoff(3, Duration.ofSeconds(2))
                        .doBeforeRetry(signal -> log.warn("Retrying submitQuestionnaire for email: {} (attempt {})", email, signal.totalRetries() + 1))
                        .filter(throwable -> isRetryable(throwable))
                );
    }

    private boolean isRetryable(Throwable throwable) {
        // Retry on connection errors, timeouts, and 5xx errors
        return throwable instanceof ConnectException
                || throwable instanceof SocketTimeoutException
                || throwable instanceof ReadTimeoutException
                || throwable instanceof WriteTimeoutException
                || (throwable.getCause() != null && isRetryable(throwable.getCause()));
    }

    private Questionnaire loadQuestionnaire(String storeId) {
        try (InputStream inputStream = getClass().getResourceAsStream("/requests/" + storeId + ".json")) {
            if (inputStream == null) {
                throw new RuntimeException("Resource not found: /requests/" + storeId + ".json");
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

package com.chilis.survey.filler;

import net.datafaker.Faker;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Locale;
import java.util.Random;

@SpringBootTest
class FillerApplicationTests {

    private static final String[] DOMAINS = {"gmail.com", "outlook.com", "hotmail.com"};
    private static final String[] CHARACTERS = {"", "_", "."};
    private static final Random RANDOM = new Random();

    @Test
    void contextLoads() {
    }

    @Test
    void mytest() {
        Faker faker = new Faker(new Locale("es", "MX"));  // Mexican Spanish names

        for (int i = 0; i < 10; i++) {
            String firstName = normalize(faker.name().firstName().toLowerCase());
            String lastName = normalize(faker.name().lastName().toLowerCase());

            String domain = DOMAINS[RANDOM.nextInt(DOMAINS.length)];
            String character = CHARACTERS[RANDOM.nextInt(CHARACTERS.length)];
            String email = firstName + character + lastName + RANDOM.nextInt(9999) + "@" + domain;
            System.out.println(email);
        }

    }

    private static String normalize(String input) {
        return java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replaceAll("[^a-z0-9]", ""); // Remove special chars
    }

}

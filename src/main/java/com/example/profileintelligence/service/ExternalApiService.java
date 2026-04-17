package com.example.profileintelligence.service;

import com.example.profileintelligence.exception.ExternalApiException;
import com.example.profileintelligence.model.Profile;
import com.github.f4b6a3.uuid.UuidCreator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Service
public class ExternalApiService {

    private final RestTemplate restTemplate;

    public ExternalApiService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public static class GenderizeResponse {
        public String name;
        public String gender;
        public Double probability;
        public Integer count;
    }

    public static class AgifyResponse {
        public String name;
        public Integer age;
        public Integer count;
    }

    public static class NationalizeResponse {
        public String name;
        public List<CountryInfo> country;

        public static class CountryInfo {
            public String country_id;
            public Double probability;
        }
    }

    public Profile fetchAndProcessProfile(String name) {
        String genderizeUrl = "https://api.genderize.io?name=" + name;
        String agifyUrl = "https://api.agify.io?name=" + name;
        String nationalizeUrl = "https://api.nationalize.io?name=" + name;

        CompletableFuture<GenderizeResponse> genderFuture = CompletableFuture.supplyAsync(() -> {
            try {
                return restTemplate.getForObject(genderizeUrl, GenderizeResponse.class);
            } catch (Exception e) {
                throw new ExternalApiException("Genderize returned an invalid response");
            }
        });

        CompletableFuture<AgifyResponse> agifyFuture = CompletableFuture.supplyAsync(() -> {
            try {
                return restTemplate.getForObject(agifyUrl, AgifyResponse.class);
            } catch (Exception e) {
                throw new ExternalApiException("Agify returned an invalid response");
            }
        });

        CompletableFuture<NationalizeResponse> nationalizeFuture = CompletableFuture.supplyAsync(() -> {
            try {
                return restTemplate.getForObject(nationalizeUrl, NationalizeResponse.class);
            } catch (Exception e) {
                throw new ExternalApiException("Nationalize returned an invalid response");
            }
        });

        try {
            CompletableFuture.allOf(genderFuture, agifyFuture, nationalizeFuture).join();
        } catch (Exception e) {
            Throwable cause = e.getCause();
            if (cause instanceof ExternalApiException) {
                throw (ExternalApiException) cause;
            }
            throw new ExternalApiException("External API returned an invalid response");
        }

        try {
            GenderizeResponse genderRes = genderFuture.get();
            AgifyResponse agifyRes = agifyFuture.get();
            NationalizeResponse natRes = nationalizeFuture.get();

            if (genderRes == null || genderRes.gender == null || genderRes.count == null || genderRes.count == 0) {
                throw new ExternalApiException("Genderize returned an invalid response");
            }
            if (agifyRes == null || agifyRes.age == null) {
                throw new ExternalApiException("Agify returned an invalid response");
            }
            if (natRes == null || natRes.country == null || natRes.country.isEmpty()) {
                throw new ExternalApiException("Nationalize returned an invalid response");
            }

            Profile profile = new Profile();
            profile.setId(UuidCreator.getTimeOrderedEpoch()); // UUID v7
            profile.setName(name);
            profile.setGender(genderRes.gender);
            profile.setGenderProbability(genderRes.probability);
            profile.setSampleSize(genderRes.count);
            profile.setAge(agifyRes.age);
            profile.setAgeGroup(deriveAgeGroup(agifyRes.age));

            NationalizeResponse.CountryInfo topCountry = natRes.country.stream()
                    .max(Comparator.comparing(c -> c.probability != null ? c.probability : 0.0))
                    .orElseThrow(() -> new ExternalApiException("Nationalize returned an invalid response"));

            profile.setCountryId(topCountry.country_id);
            profile.setCountryProbability(topCountry.probability);

            profile.setCreatedAt(Instant.now().truncatedTo(ChronoUnit.SECONDS));

            return profile;

        } catch (Exception e) {
            if (e instanceof ExternalApiException) {
                throw (ExternalApiException) e;
            }
            throw new ExternalApiException("External API returned an invalid response");
        }
    }

    private String deriveAgeGroup(int age) {
        if (age >= 0 && age <= 12) return "child";
        if (age >= 13 && age <= 19) return "teenager";
        if (age >= 20 && age <= 59) return "adult";
        return "senior";
    }
}

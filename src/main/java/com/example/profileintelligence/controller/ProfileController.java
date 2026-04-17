package com.example.profileintelligence.controller;

import com.example.profileintelligence.exception.ProfileNotFoundException;
import com.example.profileintelligence.model.Profile;
import com.example.profileintelligence.repository.ProfileRepository;
import com.example.profileintelligence.service.ExternalApiService;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/profiles")
@CrossOrigin(origins = "*")
public class ProfileController {

    private final ProfileRepository profileRepository;
    private final ExternalApiService externalApiService;

    public ProfileController(ProfileRepository profileRepository, ExternalApiService externalApiService) {
        this.profileRepository = profileRepository;
        this.externalApiService = externalApiService;
    }

    public static class ProfileListDto {
        public UUID id;
        public String name;
        public String gender;
        public Integer age;
        @JsonProperty("age_group")
        public String ageGroup;
        @JsonProperty("country_id")
        public String countryId;

        public ProfileListDto(Profile p) {
            this.id = p.getId();
            this.name = p.getName();
            this.gender = p.getGender();
            this.age = p.getAge();
            this.ageGroup = p.getAgeGroup();
            this.countryId = p.getCountryId();
        }
    }

    @PostMapping
    public ResponseEntity<?> createProfile(@RequestBody Map<String, Object> body) {
        Object nameObj = body.get("name");
        if (nameObj == null) {
            throw new IllegalArgumentException("Missing or empty name");
        }
        if (!(nameObj instanceof String)) {
            throw new IllegalArgumentException("Invalid type");
        }
        String name = ((String) nameObj).trim();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Missing or empty name");
        }

        Optional<Profile> existing = profileRepository.findByNameIgnoreCase(name);
        if (existing.isPresent()) {
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("status", "success");
            response.put("message", "Profile already exists");
            response.put("data", existing.get());
            return ResponseEntity.ok(response);
        }

        Profile newProfile = externalApiService.fetchAndProcessProfile(name.toLowerCase());
        profileRepository.save(newProfile);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "success");
        response.put("data", newProfile);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getProfile(@PathVariable UUID id) {
        Profile profile = profileRepository.findById(id)
                .orElseThrow(() -> new ProfileNotFoundException("Profile not found"));

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "success");
        response.put("data", profile);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<?> searchProfiles(
            @RequestParam(required = false) String gender,
            @RequestParam(name = "country_id", required = false) String countryId,
            @RequestParam(name = "age_group", required = false) String ageGroup) {

        Specification<Profile> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (gender != null) {
                predicates.add(cb.equal(cb.lower(root.get("gender")), gender.toLowerCase()));
            }
            if (countryId != null) {
                predicates.add(cb.equal(cb.lower(root.get("countryId")), countryId.toLowerCase()));
            }
            if (ageGroup != null) {
                predicates.add(cb.equal(cb.lower(root.get("ageGroup")), ageGroup.toLowerCase()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        List<Profile> profiles = profileRepository.findAll(spec);
        List<ProfileListDto> data = profiles.stream().map(ProfileListDto::new).collect(Collectors.toList());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("status", "success");
        response.put("count", data.size());
        response.put("data", data);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProfile(@PathVariable UUID id) {
        if (!profileRepository.existsById(id)) {
            throw new ProfileNotFoundException("Profile not found");
        }
        profileRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}

package com.chatnest.chat.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.Set;
import java.util.HashSet;

@Service
public class StickerService {

    private final ObjectMapper mapper;
    private JsonNode catalog;
    private final Set<String> validIds = new HashSet<>();

    public StickerService(ObjectMapper mapper) { this.mapper = mapper; }

    // @PostConstruct
    // void load() throws Exception {
    //     try (InputStream in = new ClassPathResource("stickers.json").getInputStream()) {
    //         catalog = mapper.readTree(in);
    //     }
    //     catalog.path("packs").forEach(p ->
    //         p.path("stickers").forEach(s -> validIds.add(s.path("id").asText())));
    // }
    private static final Set<String> VALID =
        Set.of("buon", "crnm", "cuoi", "cuoituoi", "hon", "like");
public boolean isValid(String id) { return id != null && VALID.contains(id); }

    // public boolean isValid(String id) { return id != null && validIds.contains(id); }

    // public JsonNode catalog() { return catalog; }
}
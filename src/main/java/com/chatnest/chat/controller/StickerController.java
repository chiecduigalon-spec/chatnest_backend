package com.chatnest.chat.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
// @CrossOrigin
public class StickerController {

    @GetMapping("/api/stickers")
    public List<Map<String, String>> list() throws IOException {
        Resource[] files = new PathMatchingResourcePatternResolver()
                .getResources("classpath:static/stickers/*");
        List<Map<String, String>> result = new ArrayList<>();
        for (Resource f : files) {
            String filename = f.getFilename();
            String name = filename.substring(0, filename.lastIndexOf('.'));
            result.add(Map.of("name", name, "url", "/stickers/" + filename));
        }
        return result;
    }
}
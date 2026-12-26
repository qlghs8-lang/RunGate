package com.example.rungate;

import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
class LocalController {
    private final FixtureRegistry pages;

    LocalController(FixtureRegistry pages) {
        this.pages = pages;
    }

    @GetMapping("/api/v1/health")
    Map<String, String> health() {
        return Map.of("status", "UP");
    }

    @GetMapping("/demo/fixtures/{*path}")
    ResponseEntity<?> fixture(@PathVariable String path) {
        var page = path.startsWith("/") ? pages.get(path.substring(1)) : null;
        if (page == null) {
            return ResponseEntity.badRequest().body(Map.of("code", "INVALID_REQUEST",
                    "message", "등록되지 않은 화면입니다.", "correlationId", UUID.randomUUID().toString()));
        }
        return ResponseEntity.ok()
                .header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; form-action 'none'; base-uri 'none'")
                .header("Content-Type", "text/html;charset=UTF-8").body(page);
    }
}



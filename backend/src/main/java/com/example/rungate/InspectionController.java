package com.example.rungate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
@RequestMapping("/api/v1")
record InspectionController(Preflight preflight, InspectionStore store, SimulationService simulations) {
    record Request(String fixtureId) {}
    record Failure(String code, String message, UUID correlationId) {}

    @GetMapping("/fixtures")
    List<FixtureRegistry.Info> fixtures() { return preflight.fixtures().catalog(); }

    @GetMapping("/contract")
    ContractRegistry.Contract contract() { return preflight.registry().contract; }

    @PostMapping("/inspections")
    InspectionStore.Detail inspect(@RequestBody Request request) {
        if (preflight.fixtures().get(request.fixtureId()) == null) throw new InvalidRequest();
        var start = Instant.now().truncatedTo(ChronoUnit.MICROS);
        var result = preflight.inspect(request.fixtureId());
        return store.save("INSPECT", request.fixtureId(), start, Instant.now().truncatedTo(ChronoUnit.MICROS), result);
    }

    @GetMapping("/inspections/{id}")
    ResponseEntity<?> detail(@PathVariable long id) {
        var result = store.detail(id);
        if (result.isEmpty()) return failure(404, "NOT_FOUND", "검사 이력이 없습니다.");
        return ResponseEntity.ok(result.get());
    }

    @GetMapping("/inspections")
    List<InspectionStore.Item> latest(@RequestParam Optional<String> limit) {
        return store.latest(pageSize(limit));
    }

    private int pageSize(Optional<String> limit) {
        String size = limit.orElse("20");
        if (!size.matches("[0-9]{1,3}") || Integer.parseInt(size) < 1 || Integer.parseInt(size) > 100)
            throw new InvalidRequest();
        return Integer.parseInt(size);
    }

    @PostMapping("/simulations")
    ResponseEntity<?> simulate(@RequestBody SimulationService.Request request) {
        String id = request.requestId();
        if (id == null || !id.matches("(?i)[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")
                || request.fixtureId() == null || preflight.fixtures().get(request.fixtureId()) == null
                || contract().operations().stream().noneMatch(op -> op.id().equals(request.operationId())))
            throw new InvalidRequest();
        var result = simulations.simulate(new SimulationService.Request(
                UUID.fromString(id).toString(), request.fixtureId(), request.operationId()));
        if (result.isEmpty()) return failure(409, "REQUEST_ID_CONFLICT", "같은 요청 ID에 다른 화면 또는 작업이 지정되었습니다.");
        return ResponseEntity.ok(result.get());
    }

    @GetMapping("/simulations/{id}")
    ResponseEntity<?> simulation(@PathVariable long id) {
        var result = simulations.detail(id);
        if (result.isEmpty()) return failure(404, "NOT_FOUND", "모의 실행 이력이 없습니다.");
        return ResponseEntity.ok(result.get());
    }

    @GetMapping("/simulations")
    List<SimulationService.Result> simulations(@RequestParam Optional<String> limit) {
        return simulations.latest(pageSize(limit));
    }

    @GetMapping("/summary")
    InspectionStore.Summary summary() { return store.summary(); }

    private static class InvalidRequest extends RuntimeException {}

    @ExceptionHandler({InvalidRequest.class, HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class})
    ResponseEntity<Failure> invalid() {
        return failure(400, "INVALID_REQUEST", "요청 형식과 화면·작업 ID, 조회 범위를 확인하세요.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Failure> internal() {
        return failure(500, "INTERNAL_ERROR", "검사 이력을 처리할 수 없습니다.");
    }

    private ResponseEntity<Failure> failure(int status, String code, String message) {
        return ResponseEntity.status(status).body(new Failure(code, message, UUID.randomUUID()));
    }
}


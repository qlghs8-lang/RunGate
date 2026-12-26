package com.example.rungate;

import java.util.*;
import static com.example.rungate.ContractRegistry.*;

final class Evaluator {
    enum State { PASS, FAIL, NOT_CHECKED, ERROR }
    enum Status { PASS, BLOCK, ERROR }
    enum Impact { NONE, HIGH, UNKNOWN }
    record Observation(int count, Boolean visible, Boolean enabled, Boolean editable,
                       String tag, String type, Boolean nameMatch, Boolean contextMatch, Boolean authMatch) {
        static Observation countOnly(int count) {
            return new Observation(count, null, null, null, null, null, null, null, null);
        }
    }
    record Check(State state, Observation observation, List<String> codes) {}
    record RuleResult(String ruleId, String scope, State state, boolean changed, List<String> codes,
                      Observation baselineObservation, Observation currentObservation) {}
    record Outcome(String operationId, Status status, Impact impact, List<String> failedRuleIds) {}
    record Result(String contractId, int contractVersion, Status baselineStatus, String technicalCode,
                  List<Outcome> operations, List<RuleResult> rules) {
        public int changedRuleCount() {
            return (int) rules.stream().filter(RuleResult::changed).count();
        }
    }

    static Check check(Rule rule, Observation o) {
        if (o == null) return new Check(State.NOT_CHECKED, null, List.of());
        var codes = new TreeSet<String>();
        if (o.count() != 1) {
            codes.add(o.count() == 0 ? "MISSING" : "AMBIGUOUS");
        } else {
            if (!o.visible()) codes.add("HIDDEN");
            if (!rule.expectedTag().equals(o.tag())) codes.add("TAG_MISMATCH");
            if (rule.expectedType() != null) {
                if (!rule.expectedType().equals(o.type())) codes.add("TYPE_MISMATCH");
                if (!o.enabled()) codes.add("DISABLED");
            }
            if (Boolean.TRUE.equals(rule.requiredEditable()) && !o.editable()) codes.add("NOT_EDITABLE");
            if (rule.expectedName() != null && !o.nameMatch()) codes.add("NAME_MISMATCH");
            if (rule.kind() == Kind.CONTEXT && !o.contextMatch()) codes.add("CONTEXT_MISMATCH");
            if (rule.kind() == Kind.AUTH && !o.authMatch()) codes.add("AUTH_REQUIRED");
        }
        return new Check(codes.isEmpty() ? State.PASS : State.FAIL, o, List.copyOf(codes));
    }

    static boolean commonPass(Contract c, Map<String, Observation> data) {
        return c.common().stream().allMatch(r -> check(r, data.get(r.id())).state() == State.PASS);
    }

    static boolean validBaseline(Contract c, Map<String, Observation> data) {
        return commonPass(c, data) && c.operations().stream().flatMap(op -> op.rules().stream())
                .allMatch(r -> check(r, data.get(r.id())).state() == State.PASS);
    }

    static Result evaluate(Contract c, Map<String, Observation> baseline, Map<String, Observation> current) {
        boolean valid = baseline != null && validBaseline(c, baseline);
        if (!valid || current == null || !complete(c, current)) current = null;
        String error = baseline != null && !valid ? "BASELINE_INVALID"
                : current == null || baseline == null ? "CAPTURE_ERROR" : null;
        var results = new ArrayList<RuleResult>();
        collect(results, "COMMON", c.common(), baseline, current, error);
        boolean skip = results.stream().anyMatch(r -> r.state() != State.PASS);
        var outcomes = new ArrayList<Outcome>();
        for (var op : c.operations()) {
            collect(results, op.id(), op.rules(), baseline, skip ? null : current, error);
            var failed = results.stream().filter(r -> r.scope().equals("COMMON") || r.scope().equals(op.id()))
                    .filter(r -> r.state() == State.FAIL).map(RuleResult::ruleId).toList();
            Status status = error != null ? Status.ERROR : failed.isEmpty() ? Status.PASS : Status.BLOCK;
            outcomes.add(new Outcome(op.id(), status, switch (status) {
                case ERROR -> Impact.UNKNOWN;
                case BLOCK -> Impact.HIGH;
                case PASS -> Impact.NONE;
            }, failed));
        }
        return new Result(c.contractId(), c.version(), valid ? Status.PASS : Status.ERROR, error,
                List.copyOf(outcomes), List.copyOf(results));
    }

    private static boolean complete(Contract c, Map<String, Observation> observations) {
        if (c.common().stream().anyMatch(r -> observations.get(r.id()) == null)) return false;
        return !commonPass(c, observations) || c.operations().stream().flatMap(op -> op.rules().stream())
                .allMatch(r -> observations.get(r.id()) != null);
    }

    private static void collect(List<RuleResult> results, String scope, List<Rule> rules,
                                Map<String, Observation> baseline, Map<String, Observation> current, String error) {
        for (Rule rule : rules) {
            Check before = check(rule, baseline == null ? null : baseline.get(rule.id()));
            Check after = check(rule, current == null ? null : current.get(rule.id()));
            Check evidence = "BASELINE_INVALID".equals(error) ? before : after;
            boolean changed = error == null && after.state() != State.NOT_CHECKED && !before.equals(after);
            results.add(new RuleResult(rule.id(), scope, evidence.state(), changed, evidence.codes(),
                    before.observation(), after.observation()));
        }
    }
}

package com.example.rungate;

import java.util.Map;
import org.springframework.stereotype.Component;
import static com.example.rungate.Evaluator.*;

@Component
record Preflight(FixtureRegistry fixtures, ContractRegistry registry, Observer observer) {
    interface Observer {
        Map<String, Observation> capture(String id);
    }

    Result inspect(String id) {
        fixtures.require(id);
        var contract = registry.contract;
        Map<String, Observation> baseline = null;
        try {
            baseline = observer.capture("baseline");
            if (!validBaseline(contract, baseline)) return evaluate(contract, baseline, null);
            return evaluate(contract, baseline, observer.capture(id));
        } catch (RuntimeException failure) {
            return evaluate(contract, baseline, null);
        }
    }
}

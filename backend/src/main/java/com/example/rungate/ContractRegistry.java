package com.example.rungate;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.*;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
class ContractRegistry {
    enum Kind { CONTEXT, AUTH, FIELD, BUTTON }
    record Rule(String id, Kind kind, String label, String role, String expectedTag,
                String expectedType, String expectedName, Boolean requiredEditable,
                String attribute, String expectedValue) {}
    record Operation(String id, String label, List<Rule> rules) {
        Operation { rules = List.copyOf(rules); }
    }
    record Contract(String contractId, int version, List<Rule> common, List<Operation> operations) {
        Contract {
            common = List.copyOf(common);
            operations = List.copyOf(operations);
        }
    }

    final Contract contract;

    ContractRegistry() throws IOException {
        this(new ClassPathResource("fixtures/contract.json").getInputStream());
    }

    ContractRegistry(InputStream input) throws IOException {
        try (input) {
            contract = load(input);
        }
    }

    static Contract load(InputStream input) throws IOException {
        var mapper = JsonMapper.builder().disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
                .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .enable(DeserializationFeature.FAIL_ON_NUMBERS_FOR_ENUMS,
                        DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION).build();
        JsonNode tree = mapper.readTree(input);
        require(tree.path("version").isInt());
        // Reject scalar coercion and explicit extra/null fields before binding.
        tree.forEach(node -> {
            if (node.isArray()) node.forEach(ContractRegistry::checkTypes);
        });
        Contract c = mapper.treeToValue(tree, Contract.class);
        require("product_edit".equals(c.contractId()) && c.version() == 1);
        Set<String> ids = new HashSet<>();
        for (Rule r : c.common()) {
            require(ids.add(r.id()) && r.expectedTag().equals("div")
                    && r.label() == null && r.role() == null && r.expectedName() == null
                    && r.expectedType() == null && r.requiredEditable() == null);
            require(switch (r.id()) {
                case "PAGE" -> marker(r, Kind.CONTEXT, "data-page-id", "PRODUCT_EDIT");
                case "PRODUCT" -> marker(r, Kind.CONTEXT, "data-product-id", "P-100");
                case "AUTH" -> marker(r, Kind.AUTH, "data-state", "AUTHENTICATED");
                default -> false;
            });
        }
        require(ids.size() == 3);
        Set<String> operations = new HashSet<>();
        for (Operation op : c.operations()) {
            require(operations.add(op.id()) && !op.label().isBlank() && op.rules().size() == 2);
            for (Rule r : op.rules()) {
                require(ids.add(r.id()) && r.id().equals(op.id().replace("_UPDATE", "_") + r.kind())
                        && !r.label().isBlank() && r.attribute() == null && r.expectedValue() == null);
                require(switch (r.kind()) {
                    case FIELD -> "input".equals(r.expectedTag()) && "number".equals(r.expectedType())
                            && !r.expectedName().isBlank() && Boolean.TRUE.equals(r.requiredEditable())
                            && r.role() == null;
                    case BUTTON -> "button".equals(r.expectedTag()) && "button".equals(r.expectedType())
                            && "button".equals(r.role()) && r.expectedName() == null && r.requiredEditable() == null;
                    default -> false;
                });
            }
        }
        require(operations.equals(Set.of("PRICE_UPDATE", "STOCK_UPDATE")));
        return c;
    }

    private static void checkTypes(JsonNode node) {
        node.properties().forEach(field -> {
            var value = field.getValue();
            switch (field.getKey()) {
                case "rules" -> { require(value.isArray()); value.forEach(ContractRegistry::checkTypes); }
                case "requiredEditable" -> require(value.isBoolean());
                default -> require(value.isTextual());
            }
        });
    }

    private static boolean marker(Rule r, Kind kind, String attribute, String value) {
        return r.kind() == kind && attribute.equals(r.attribute()) && value.equals(r.expectedValue());
    }

    private static void require(boolean valid) {
        if (!valid) throw new IllegalArgumentException("Invalid v1 contract");
    }
}


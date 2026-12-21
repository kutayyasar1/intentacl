package com.intentacl.validation;

import com.intentacl.rule.AclRule;
import com.intentacl.testutil.TestJson;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Ek A şema dosyasının, doğrulayıcının kodla uyguladığı kurallarla aynı kaldığını denetler.
 * Şema LLM istemine eklenir (SRS FR-04); kod ile şema ayrışırsa LLM yanlış yönlendirilir.
 */
class SchemaFileTest {

    @SuppressWarnings("unchecked")
    private static Map<String, Object> schema() throws IOException {
        try (InputStream in = SchemaFileTest.class.getResourceAsStream("/schema/ara-temsil-v1.schema.json")) {
            assertNotNull(in, "Şema dosyası bulunamadı: resources/schema/ara-temsil-v1.schema.json");
            return (Map<String, Object>) TestJson.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void schemaMatchesValidatorConstants() throws IOException {
        Map<String, Object> s = schema();
        Map<String, Object> rootProps = (Map<String, Object>) s.get("properties");
        assertEquals(List.of(IrValidator.STATUS, IrValidator.QUESTION, IrValidator.RULES), List.copyOf(rootProps.keySet()));
        assertEquals(List.of(IrValidator.STATUS_OK, IrValidator.STATUS_AMBIGUOUS),
                ((Map<String, Object>) rootProps.get(IrValidator.STATUS)).get("enum"));
        assertEquals(ValidationOptions.DEFAULTS.maxRules(),
                ((Map<String, Object>) rootProps.get(IrValidator.RULES)).get("maxItems"));

        Map<String, Object> rule = (Map<String, Object>) ((Map<String, Object>) s.get("$defs")).get("kural");
        // Silmede yalnızca kaynak ve hedef zorunlu; eklemede (else) hepsi (istem v10)
        List<String> deleteRequired = IrValidator.RULE_FIELDS.stream()
                .filter(f -> !IrValidator.DELETE_OPTIONAL_FIELDS.contains(f)).toList();
        assertEquals(deleteRequired, rule.get("required"));
        assertEquals(List.of(IrValidator.SOURCE, IrValidator.DESTINATION), deleteRequired);
        assertEquals(IrValidator.RULE_FIELDS, ((Map<String, Object>) rule.get("else")).get("required"));
        assertEquals(RuleOperation.DELETE.irValue(), ((Map<String, Object>) ((Map<String, Object>)
                ((Map<String, Object>) rule.get("if")).get("properties")).get(IrValidator.OPERATION)).get("const"));
        List<String> allFields = new java.util.ArrayList<>(IrValidator.RULE_FIELDS);
        allFields.addAll(IrValidator.OPTIONAL_RULE_FIELDS);
        assertEquals(allFields, List.copyOf(((Map<String, Object>) rule.get("properties")).keySet()));
        Map<String, Object> operation = (Map<String, Object>) ((Map<String, Object>) rule.get("properties")).get(IrValidator.OPERATION);
        assertEquals(java.util.Arrays.stream(RuleOperation.values()).map(RuleOperation::irValue).toList(),
                operation.get("enum"));
        assertEquals(RuleOperation.ADD.irValue(), operation.get("default"));

        Map<String, Object> priority = (Map<String, Object>) ((Map<String, Object>) rule.get("properties")).get(IrValidator.PRIORITY);
        assertEquals(AclRule.MIN_PRIORITY, priority.get("minimum"));
        assertEquals(AclRule.MAX_PRIORITY, priority.get("maximum"));
    }
}

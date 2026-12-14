// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.ckan.deserializer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import io.github.genomicdatainfrastructure.discovery.config.JacksonConfig;
import io.github.genomicdatainfrastructure.discovery.remote.ckan.model.CkanRight;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A rights statement is a plain text in gdi_current and an object with an IRI and a label in
 * HealthDCAT-AP R8, whose label is a text per language. Any other shape fails.
 */
class CkanRightDeserializerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        new JacksonConfig().customize(objectMapper);
    }

    private CkanRight read(String json) throws JsonProcessingException {
        return objectMapper.readValue(json, CkanRight.class);
    }

    @Test
    void a_plain_text_is_the_label() throws JsonProcessingException {
        var right = read("\"Open access\"");

        assertThat(right.getUri()).isNull();
        assertThat(right.getLabel()).isEqualTo("Open access");
    }

    @Test
    void a_number_or_a_boolean_fails() {
        assertThatThrownBy(() -> read("5")).isInstanceOf(MismatchedInputException.class);
        assertThatThrownBy(() -> read("true")).isInstanceOf(MismatchedInputException.class);
    }

    @Test
    void a_list_where_a_statement_is_expected_fails() {
        assertThatThrownBy(() -> read("[\"Open\", \"Closed\"]"))
                .isInstanceOf(MismatchedInputException.class);
    }

    @Test
    void an_iri_that_is_not_a_text_fails() {
        assertThatThrownBy(() -> read("""
                {"uri": ["https://example.org/a", "https://example.org/b"]}
                """)).isInstanceOf(MismatchedInputException.class);
        assertThatThrownBy(() -> read("""
                {"uri": 42}
                """)).isInstanceOf(MismatchedInputException.class);
    }

    @Test
    void an_object_keeps_its_iri_and_label() throws JsonProcessingException {
        var right = read("""
                {"uri": "https://example.org/licence", "label": "Licence"}
                """);

        assertThat(right.getUri()).isEqualTo("https://example.org/licence");
        assertThat(right.getLabel()).isEqualTo("Licence");
    }

    @Test
    void a_text_per_language_prefers_english() throws JsonProcessingException {
        var right = read("""
                {"label_translated": {"nl": "Licentie", "en": "Licence"}}
                """);

        assertThat(right.getLabel()).isEqualTo("Licence");
    }

    @Test
    void a_text_per_language_without_english_takes_the_first_text() throws JsonProcessingException {
        var right = read("""
                {"label_translated": {"nl": " ", "fr": "Licence ouverte"}}
                """);

        assertThat(right.getLabel()).isEqualTo("Licence ouverte");
    }

    @Test
    void a_label_that_is_not_a_text_fails() {
        assertThatThrownBy(() -> read("""
                {"label": ["", "Licence"]}
                """)).isInstanceOf(MismatchedInputException.class);
    }

    @Test
    void a_text_per_language_with_a_value_that_is_not_a_text_fails() {
        assertThatThrownBy(() -> read("""
                {"label_translated": {"en": {"text": "Licence"}}}
                """)).isInstanceOf(MismatchedInputException.class);
        assertThatThrownBy(() -> read("""
                {"label_translated": ["Licence"]}
                """)).isInstanceOf(MismatchedInputException.class);
    }

    @Test
    void a_text_per_language_typed_as_one_text_is_the_label() throws JsonProcessingException {
        assertThat(read("""
                {"label_translated": "Licence"}
                """).getLabel()).isEqualTo("Licence");
    }

    @Test
    void a_label_without_any_text_leaves_the_iri() throws JsonProcessingException {
        var right = read("""
                {"uri": "https://example.org/licence", "label_translated": {"nl": "  "}}
                """);

        assertThat(right.getUri()).isEqualTo("https://example.org/licence");
        assertThat(right.getLabel()).isNull();
    }

    @Test
    void an_object_without_iri_and_label_is_no_statement() throws JsonProcessingException {
        assertThat(read("{\"label\": null}")).isNull();
    }

    @Test
    void a_blank_text_is_no_statement() throws JsonProcessingException {
        assertThat(read("\"  \"")).isNull();
    }

    @Test
    void a_json_null_is_no_statement() throws IOException {
        try (var parser = objectMapper.createParser("null")) {
            parser.nextToken();

            var right = new CkanRightDeserializer().deserialize(parser,
                    objectMapper.getDeserializationContext());

            assertThat(right).isNull();
        }
    }
}

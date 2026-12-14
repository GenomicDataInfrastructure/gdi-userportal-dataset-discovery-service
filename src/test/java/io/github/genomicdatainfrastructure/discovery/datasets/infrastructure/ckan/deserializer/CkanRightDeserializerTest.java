// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.ckan.deserializer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.genomicdatainfrastructure.discovery.config.JacksonConfig;
import io.github.genomicdatainfrastructure.discovery.remote.ckan.model.CkanRight;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A rights statement is a plain text in gdi_current and an object with an IRI and a label in
 * HealthDCAT-AP R8, where the label can also arrive as a text per language or as a list.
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
    void a_number_is_read_as_its_text() throws JsonProcessingException {
        assertThat(read("5").getLabel()).isEqualTo("5");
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
    void a_label_list_takes_its_first_text() throws JsonProcessingException {
        var right = read("""
                {"label": ["", "Licence"]}
                """);

        assertThat(right.getLabel()).isEqualTo("Licence");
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

// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.ckan.deserializer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import io.github.genomicdatainfrastructure.discovery.config.JacksonConfig;
import io.github.genomicdatainfrastructure.discovery.remote.ckan.model.CkanValueLabel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CkanValueLabelDeserializerTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        new JacksonConfig().customize(objectMapper);
    }

    private CkanValueLabel read(String json) throws JsonProcessingException {
        return objectMapper.readValue(json, CkanValueLabel.class);
    }

    @Test
    void a_list_fails_instead_of_keeping_one_entry() {
        assertThatThrownBy(() -> read("""
                [{"name": "http://example.org/a"}, {"name": "http://example.org/b"}]
                """)).isInstanceOf(MismatchedInputException.class);
    }

    @Test
    void a_text_is_value_and_label() throws JsonProcessingException {
        var valueLabel = read("\" http://example.org/open \"");

        assertThat(valueLabel.getName()).isEqualTo("http://example.org/open");
        assertThat(valueLabel.getDisplayName()).isEqualTo("http://example.org/open");
    }

    @Test
    void a_blank_text_is_no_value() throws JsonProcessingException {
        assertThat(read("\"   \"")).isNull();
    }

    @Test
    void a_value_that_is_neither_text_nor_object_fails() {
        assertThatThrownBy(() -> read("true")).isInstanceOf(MismatchedInputException.class);
        assertThatThrownBy(() -> read("3")).isInstanceOf(MismatchedInputException.class);
    }

    @Test
    void an_object_without_display_name_uses_its_name_and_ignores_a_count_that_is_no_number() throws JsonProcessingException {
        var valueLabel = read("""
                {"name": "http://example.org/open", "display_name": null, "count": "many"}
                """);

        assertThat(valueLabel.getName()).isEqualTo("http://example.org/open");
        assertThat(valueLabel.getDisplayName()).isEqualTo("http://example.org/open");
        assertThat(valueLabel.getCount()).isNull();
    }

    @Test
    void a_json_null_is_no_value() throws IOException {
        try (var parser = objectMapper.createParser("null")) {
            parser.nextToken();

            var valueLabel = new CkanValueLabelDeserializer().deserialize(parser,
                    objectMapper.getDeserializationContext());

            assertThat(valueLabel).isNull();
        }
    }
}

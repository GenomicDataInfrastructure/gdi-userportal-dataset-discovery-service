// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.ckan.deserializer;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import io.github.genomicdatainfrastructure.discovery.remote.ckan.model.CkanRight;
import org.apache.commons.lang3.StringUtils;

import java.io.IOException;

/**
 * Reads a rights statement of a distribution. The gdi_current profile holds one text, so CKAN sends
 * a plain string. HealthDCAT-AP R8 holds a list of statements, each an object with an optional IRI
 * ({@code uri}) and its text per language ({@code label_translated}), English first. Both become a
 * {@link CkanRight}, a blank one becomes {@code null}.
 * <p>
 * Any other shape (a number, a boolean, a list, an object with other shapes inside) fails the
 * request: picking a value out of it would hide a metadata problem instead of surfacing it.
 */
public class CkanRightDeserializer extends JsonDeserializer<CkanRight> {

    @Override
    public CkanRight deserialize(JsonParser parser,
            DeserializationContext context) throws IOException {
        JsonNode node = parser.getCodec().readTree(parser);

        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }

        if (node.isTextual()) {
            return of(null, StringUtils.trimToNull(node.asText()));
        }

        if (!node.isObject()) {
            return context.reportInputMismatch(CkanRight.class,
                    "A rights statement is a text or an object, not %s", node.getNodeType());
        }

        var uri = text(node.get("uri"), "uri", context);
        var label = StringUtils.firstNonBlank(
                text(node.get("label"), "label", context),
                textPerLanguage(node.get("label_translated"), context));

        return of(uri, label);
    }

    /** A text field of a statement: a string, or nothing. */
    private static String text(JsonNode node, String field,
            DeserializationContext context) throws IOException {
        if (node == null || node.isNull()) {
            return null;
        }

        if (!node.isTextual()) {
            return context.reportInputMismatch(CkanRight.class,
                    "The %s of a rights statement is a text, not %s", field, node.getNodeType());
        }

        return StringUtils.trimToNull(node.asText());
    }

    /**
     * The text of a statement per language: the English text, or else the first language with a
     * text. A plain string (a statement typed without a language) is accepted as it is.
     */
    private static String textPerLanguage(JsonNode node,
            DeserializationContext context) throws IOException {
        if (node == null || node.isNull()) {
            return null;
        }

        if (node.isTextual()) {
            return StringUtils.trimToNull(node.asText());
        }

        if (!node.isObject()) {
            return context.reportInputMismatch(CkanRight.class,
                    "The label_translated of a rights statement is a text per language, not %s",
                    node.getNodeType());
        }

        String first = null;
        for (var entry : node.properties()) {
            var text = text(entry.getValue(), "label_translated." + entry.getKey(), context);
            if ("en".equals(entry.getKey()) && text != null) {
                return text;
            }
            if (first == null) {
                first = text;
            }
        }

        return first;
    }

    private static CkanRight of(String uri, String label) {
        if (uri == null && label == null) {
            return null;
        }

        return CkanRight.builder()
                .uri(uri)
                .label(label)
                .build();
    }
}

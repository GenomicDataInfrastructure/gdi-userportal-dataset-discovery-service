// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.ckan.mapper.CkanDatasetsMapper;
import io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.ckan.mapper.CkanDatasetsMapperImpl;
import io.github.genomicdatainfrastructure.discovery.model.Agent;
import io.github.genomicdatainfrastructure.discovery.model.RetrievedDataset;
import io.github.genomicdatainfrastructure.discovery.model.ValueLabel;
import io.github.genomicdatainfrastructure.discovery.remote.ckan.model.CkanPackage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * The CKAN deployment decides the shape of a dataset through its metadata profiles. These tests
 * read the same kind of dataset as the gdi_current profile serves it (one value per field) and as
 * the HealthDCAT-AP R8 profile serves it (lists, and the R8-only properties), through the real
 * Jackson configuration and the real mapper.
 */
class MetadataProfileShapesTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final CkanDatasetsMapper mapper = new CkanDatasetsMapperImpl();

    @BeforeEach
    void setUp() {
        new JacksonConfig().customize(objectMapper);
    }

    private RetrievedDataset retrieve(String json) throws JsonProcessingException {
        return mapper.map(objectMapper.readValue(json, CkanPackage.class));
    }

    @Nested
    class GdiCurrentShape {

        private static final String DATASET = """
                {
                  "id": "gdi-1",
                  "title": "Dataset",
                  "notes": "Description",
                  "url": "https://example.org/landing",
                  "dcat_type": {"name": "http://example.org/type/a", "display_name": "Type A"},
                  "publisher": [{
                    "name": "Publisher",
                    "email": "p@example.org",
                    "url": "https://publisher.example.org"
                  }],
                  "resources": [{
                    "id": "r1",
                    "name": "Distribution",
                    "description": "Distribution description",
                    "access_url": "https://example.org/access",
                    "download_url": "https://example.org/download",
                    "rights": "Open access",
                    "hash": "abc123",
                    "hash_algorithm": {"name": "http://example.org/sha256", "display_name": "SHA-256"}
                  }]
                }
                """;

        @Test
        void single_values_fill_the_single_value_fields_and_one_entry_lists() throws JsonProcessingException {
            var dataset = retrieve(DATASET);

            assertThat(dataset.getUrl()).isEqualTo("https://example.org/landing");
            assertThat(dataset.getUrls()).containsExactly("https://example.org/landing");
            assertThat(dataset.getDcatType().getLabel()).isEqualTo("Type A");
            assertThat(dataset.getDcatTypes()).extracting(ValueLabel::getLabel)
                    .containsExactly("Type A");

            Agent publisher = dataset.getPublishers().getFirst();
            assertThat(publisher.getEmail()).isEqualTo("p@example.org");
            assertThat(publisher.getEmails()).containsExactly("p@example.org");
            assertThat(publisher.getUrl()).isEqualTo("https://publisher.example.org");
            assertThat(publisher.getUrls()).containsExactly("https://publisher.example.org");

            var distribution = dataset.getDistributions().getFirst();
            assertThat(distribution.getAccessUrl()).isEqualTo("https://example.org/access");
            assertThat(distribution.getAccessUrls()).containsExactly("https://example.org/access");
            assertThat(distribution.getDownloadUrl()).isEqualTo("https://example.org/download");
            assertThat(distribution.getDownloadUrls()).containsExactly(
                    "https://example.org/download");
            assertThat(distribution.getRights()).isEqualTo("Open access");
            assertThat(distribution.getRightsStatements()).extracting(ValueLabel::getValue,
                    ValueLabel::getLabel)
                    .containsExactly(tuple("Open access", "Open access"));
        }

        /*
         * The API before lists: a client written for it reads the same JSON types for a gdi_current
         * dataset. The single-value fields are texts and objects, never arrays.
         */
        @Test
        void the_single_value_fields_keep_the_json_types_of_the_api_before_lists() throws JsonProcessingException {
            JsonNode json = objectMapper.valueToTree(retrieve(DATASET));

            assertThat(json.get("url").isTextual()).isTrue();
            assertThat(json.get("dcatType").isObject()).isTrue();
            var publisher = json.get("publishers").get(0);
            assertThat(publisher.get("email").isTextual()).isTrue();
            assertThat(publisher.get("url").isTextual()).isTrue();
            var distribution = json.get("distributions").get(0);
            assertThat(distribution.get("accessUrl").isTextual()).isTrue();
            assertThat(distribution.get("downloadUrl").isTextual()).isTrue();
            assertThat(distribution.get("rights").isTextual()).isTrue();
            assertThat(distribution.get("rights").asText()).isEqualTo("Open access");
        }

        @Test
        void the_plain_hash_is_the_checksum() throws JsonProcessingException {
            var distribution = retrieve(DATASET).getDistributions().getFirst();

            assertThat(distribution.getChecksum()).isEqualTo("abc123");
            assertThat(distribution.getChecksumAlgorithm().getLabel()).isEqualTo("SHA-256");
        }

        @Test
        void the_properties_only_r8_defines_are_empty() throws JsonProcessingException {
            var dataset = retrieve(DATASET);

            assertThat(dataset.getCustodian()).isEmpty();
            assertThat(dataset.getHdabCoordinator()).isEmpty();
            assertThat(dataset.getVariables()).isEmpty();
            assertThat(dataset.getHasStructuredData()).isNull();
            assertThat(dataset.getDistributions().getFirst().getHasPolicy()).isNull();
        }
    }

    @Nested
    class HealthDcatApR8Shape {

        private static final String DATASET = """
                {
                  "id": "r8-1",
                  "title": "Dataset",
                  "notes": "Description",
                  "url": ["https://example.org/a", "https://example.org/b"],
                  "dcat_type": [
                    {"name": "http://example.org/type/a", "display_name": "Type A"},
                    {"name": "http://example.org/type/b", "display_name": "Type B"}
                  ],
                  "alternative_title": ["Alternative 1", "Alternative 2"],
                  "has_structured_data": true,
                  "related_resource": ["https://example.org/related"],
                  "source": ["https://example.org/source"],
                  "publisher": [{
                    "name": "Publisher",
                    "email": ["a@example.org", "b@example.org"],
                    "url": ["https://publisher.example.org/1", "https://publisher.example.org/2"],
                    "telephone": ["+31 20 1234567"],
                    "opening_hours": [{"description": "Weekdays", "frequency": ["Mo-Fr"]}],
                    "special_opening_hours": []
                  }],
                  "custodian": [{
                    "uri": "https://example.org/custodian",
                    "name": "Custodian",
                    "type": {"name": "http://example.org/agent-type/a", "display_name": "Agent type"},
                    "email": ["c@example.org"]
                  }],
                  "hdab_coordinator": [{"name": "Coordinator", "url": ["https://example.org/coordinator"]}],
                  "variables": [{
                    "title": "Group",
                    "title_translated": {"en": "Group", "nl": "Groep"},
                    "tables": [{
                      "title_translated": {"nl": "Tabel", "en": "Table in English"},
                      "keyword": ["k1"],
                      "url": "https://example.org/table.csv",
                      "columns": [{
                        "name": "age",
                        "title": "Age",
                        "description_translated": {"nl": "Leeftijd"},
                        "datatype": "integer",
                        "property_url": "https://example.org/age"
                      }]
                    }]
                  }],
                  "qualified_relation": [{
                    "relation": ["http://example.org/rel/1", "http://example.org/rel/2"],
                    "role": [{"name": "http://example.org/role/a", "display_name": "Role A"}]
                  }],
                  "qualified_attribution": [{
                    "role": [{"name": "http://example.org/role/b", "display_name": "Role B"}],
                    "agent": [{"name": "Attributed"}]
                  }],
                  "resources": [{
                    "id": "r2",
                    "name": "Distribution",
                    "description": "Distribution description",
                    "access_url": ["https://example.org/access/1", "https://example.org/access/2"],
                    "download_url": ["https://example.org/download"],
                    "rights": [
                      {"uri": "https://example.org/licence", "label": "Licence"},
                      {"label": "Only a label"},
                      {"uri": "https://example.org/only-an-iri"}
                    ],
                    "checksum": [{
                      "algorithm": {"name": "http://example.org/sha256", "display_name": "SHA-256"},
                      "checksum_value": "abc123"
                    }],
                    "has_policy": "https://example.org/policy"
                  }]
                }
                """;

        @Test
        void lists_keep_every_value() throws JsonProcessingException {
            var dataset = retrieve(DATASET);

            assertThat(dataset.getUrls()).containsExactly("https://example.org/a",
                    "https://example.org/b");
            assertThat(dataset.getDcatTypes()).extracting(ValueLabel::getLabel)
                    .containsExactly("Type A", "Type B");

            Agent publisher = dataset.getPublishers().getFirst();
            assertThat(publisher.getEmails()).containsExactly("a@example.org", "b@example.org");
            assertThat(publisher.getUrls()).containsExactly("https://publisher.example.org/1",
                    "https://publisher.example.org/2");
            assertThat(publisher.getTelephone()).containsExactly("+31 20 1234567");
            assertThat(publisher.getOpeningHours()).hasSize(1);
            assertThat(publisher.getOpeningHours().getFirst().getFrequency())
                    .containsExactly("Mo-Fr");
            assertThat(publisher.getSpecialOpeningHours()).isEmpty();
        }

        @Test
        void the_single_value_fields_hold_the_first_entry() throws JsonProcessingException {
            var dataset = retrieve(DATASET);

            assertThat(dataset.getUrl()).isEqualTo("https://example.org/a");
            assertThat(dataset.getDcatType().getLabel()).isEqualTo("Type A");

            Agent publisher = dataset.getPublishers().getFirst();
            assertThat(publisher.getEmail()).isEqualTo("a@example.org");
            assertThat(publisher.getUrl()).isEqualTo("https://publisher.example.org/1");

            var relation = dataset.getQualifiedRelation().getFirst();
            assertThat(relation.getRelation()).isEqualTo("http://example.org/rel/1");
            assertThat(relation.getRole().getLabel()).isEqualTo("Role A");
            assertThat(dataset.getQualifiedAttribution().getFirst().getRole().getLabel())
                    .isEqualTo("Role B");

            var distribution = dataset.getDistributions().getFirst();
            assertThat(distribution.getAccessUrl()).isEqualTo("https://example.org/access/1");
            assertThat(distribution.getDownloadUrl()).isEqualTo("https://example.org/download");
            // The label of the first statement, as the single rights text was before lists
            assertThat(distribution.getRights()).isEqualTo("Licence");
        }

        @Test
        void the_r8_only_properties_are_mapped() throws JsonProcessingException {
            var dataset = retrieve(DATASET);

            assertThat(dataset.getAlternativeTitle()).containsExactly("Alternative 1",
                    "Alternative 2");
            assertThat(dataset.getHasStructuredData()).isTrue();
            assertThat(dataset.getRelatedResource()).containsExactly("https://example.org/related");
            assertThat(dataset.getSource()).containsExactly("https://example.org/source");

            var custodian = dataset.getCustodian().getFirst();
            assertThat(custodian.getUri()).isEqualTo("https://example.org/custodian");
            assertThat(custodian.getName()).isEqualTo("Custodian");
            assertThat(custodian.getType().getLabel()).isEqualTo("Agent type");
            assertThat(custodian.getEmails()).containsExactly("c@example.org");

            assertThat(dataset.getHdabCoordinator().getFirst().getUrls())
                    .containsExactly("https://example.org/coordinator");
        }

        @Test
        void variables_keep_their_tables_and_columns() throws JsonProcessingException {
            var group = retrieve(DATASET).getVariables().getFirst();

            // CKAN resolved title is used, the text per language only when it is missing
            assertThat(group.getTitle()).isEqualTo("Group");

            var table = group.getTables().getFirst();
            assertThat(table.getTitle()).isEqualTo("Table in English");
            assertThat(table.getKeyword()).containsExactly("k1");
            assertThat(table.getUrl()).isEqualTo("https://example.org/table.csv");

            var column = table.getColumns().getFirst();
            assertThat(column.getName()).isEqualTo("age");
            assertThat(column.getTitle()).isEqualTo("Age");
            assertThat(column.getDescription()).isEqualTo("Leeftijd");
            assertThat(column.getDatatype()).isEqualTo("integer");
            assertThat(column.getPropertyUrl()).isEqualTo("https://example.org/age");
        }

        @Test
        void relations_and_attributions_keep_every_relation_and_role() throws JsonProcessingException {
            var dataset = retrieve(DATASET);

            var relation = dataset.getQualifiedRelation().getFirst();
            assertThat(relation.getRelations()).containsExactly("http://example.org/rel/1",
                    "http://example.org/rel/2");
            assertThat(relation.getRoles()).extracting(ValueLabel::getLabel)
                    .containsExactly("Role A");

            var attribution = dataset.getQualifiedAttribution().getFirst();
            assertThat(attribution.getRoles()).extracting(ValueLabel::getLabel)
                    .containsExactly("Role B");
        }

        @Test
        void a_distribution_keeps_its_lists_rights_and_checksum_entity() throws JsonProcessingException {
            var distribution = retrieve(DATASET).getDistributions().getFirst();

            assertThat(distribution.getAccessUrls()).containsExactly("https://example.org/access/1",
                    "https://example.org/access/2");
            assertThat(distribution.getDownloadUrls()).containsExactly(
                    "https://example.org/download");
            assertThat(distribution.getRightsStatements()).extracting(ValueLabel::getValue,
                    ValueLabel::getLabel)
                    .containsExactly(
                            tuple("https://example.org/licence", "Licence"),
                            tuple("Only a label", "Only a label"),
                            tuple("https://example.org/only-an-iri",
                                    "https://example.org/only-an-iri"));
            assertThat(distribution.getChecksum()).isEqualTo("abc123");
            assertThat(distribution.getChecksumAlgorithm().getLabel()).isEqualTo("SHA-256");
            assertThat(distribution.getHasPolicy()).isEqualTo("https://example.org/policy");
        }
    }

    @Nested
    class FutureProfiles {

        @Test
        void properties_the_model_does_not_know_are_ignored() throws JsonProcessingException {
            var dataset = retrieve("""
                    {
                      "id": "x",
                      "title": "Dataset",
                      "notes": "Description",
                      "some_future_field": {"nested": [1, 2, {"deeper": true}]},
                      "publisher": [{"name": "Publisher", "some_future_agent_field": ["a"]}],
                      "resources": [{"id": "r", "name": "Distribution", "description": "D",
                        "some_future_resource_field": "value"}]
                    }
                    """);

            assertThat(dataset.getTitle()).isEqualTo("Dataset");
            assertThat(dataset.getPublishers().getFirst().getName()).isEqualTo("Publisher");
            assertThat(dataset.getDistributions()).hasSize(1);
        }

        @Test
        void a_rights_list_leaves_out_blank_statements() throws JsonProcessingException {
            var dataset = retrieve("""
                    {"id": "x", "title": "T", "notes": "N",
                     "resources": [{"id": "r", "name": "D", "description": "D",
                       "rights": ["", {"label": " "}, "Real"]}]}
                    """);

            var distribution = dataset.getDistributions().getFirst();
            assertThat(distribution.getRightsStatements())
                    .extracting(ValueLabel::getValue)
                    .containsExactly("Real");
            assertThat(distribution.getRights()).isEqualTo("Real");
        }

        @Test
        void a_checksum_algorithm_served_as_a_plain_iri_keeps_the_iri() throws JsonProcessingException {
            var dataset = retrieve(
                    """
                            {"id": "x", "title": "T", "notes": "N",
                             "resources": [{"id": "r", "name": "D", "description": "D",
                               "checksum": [{"algorithm": "http://spdx.org/rdf/terms#checksumAlgorithm_sha256",
                                             "checksum_value": "abc123"}]}]}
                            """);

            var distribution = dataset.getDistributions().getFirst();
            assertThat(distribution.getChecksum()).isEqualTo("abc123");
            assertThat(distribution.getChecksumAlgorithm().getValue()).isEqualTo(
                    "http://spdx.org/rdf/terms#checksumAlgorithm_sha256");
        }

        @Test
        void an_empty_hash_algorithm_does_not_hide_the_algorithm_of_the_checksum_entity() throws JsonProcessingException {
            var dataset = retrieve(
                    """
                            {"id": "x", "title": "T", "notes": "N",
                             "resources": [{"id": "r", "name": "D", "description": "D",
                               "hash": "abc123",
                               "hash_algorithm": {"name": "", "display_name": " "},
                               "checksum": [{"algorithm": "http://spdx.org/rdf/terms#checksumAlgorithm_sha256",
                                             "checksum_value": "def456"}]}]}
                            """);

            var distribution = dataset.getDistributions().getFirst();
            assertThat(distribution.getChecksum()).isEqualTo("abc123");
            assertThat(distribution.getChecksumAlgorithm().getValue()).isEqualTo(
                    "http://spdx.org/rdf/terms#checksumAlgorithm_sha256");
        }

        @Test
        void checksum_entities_without_a_value_or_an_algorithm_are_skipped() throws JsonProcessingException {
            var dataset = retrieve(
                    """
                            {"id": "x", "title": "T", "notes": "N",
                             "resources": [{"id": "r", "name": "D", "description": "D",
                               "checksum": [{}, {"checksum_value": " "},
                                            {"algorithm": "http://example.org/sha256"},
                                            {"checksum_value": "abc123"}]}]}
                            """);

            var distribution = dataset.getDistributions().getFirst();
            assertThat(distribution.getChecksum()).isEqualTo("abc123");
            assertThat(distribution.getChecksumAlgorithm().getValue())
                    .isEqualTo("http://example.org/sha256");
        }

        @Test
        void a_text_served_as_a_list_fails_instead_of_losing_values() {
            assertThatThrownBy(() -> retrieve("""
                    {"id": "x", "title": "T", "notes": "N", "version": ["1.0", "2.0"]}
                    """)).isInstanceOf(MismatchedInputException.class);
        }

        @Test
        void a_text_served_per_language_where_a_text_is_expected_fails() {
            assertThatThrownBy(() -> retrieve("""
                    {"id": "x", "title": "T", "notes": "N", "version": {"en": "One"}}
                    """)).isInstanceOf(MismatchedInputException.class);
        }

        @Test
        void a_value_label_served_as_a_list_fails_instead_of_losing_values() {
            assertThatThrownBy(() -> retrieve("""
                    {"id": "x", "title": "T", "notes": "N",
                     "access_rights": [{"name": "http://example.org/open", "display_name": "Open"}]}
                    """)).isInstanceOf(MismatchedInputException.class);
        }

        /*
         * The one exception to failing on unexpected shapes, kept from main: CKAN serves {} for an
         * empty list field such as temporal_coverage, so {} is read as an empty list.
         */
        @Test
        void an_empty_object_for_a_list_field_is_an_empty_list() throws JsonProcessingException {
            var dataset = retrieve("""
                    {"id": "x", "title": "T", "notes": "N", "temporal_coverage": {}}
                    """);

            assertThat(dataset.getTemporalCoverage()).isEmpty();
        }

        @Test
        void a_mismatch_that_is_not_a_text_still_fails() {
            assertThatThrownBy(() -> retrieve("""
                    {"id": "x", "title": "T", "notes": "N", "number_of_records": {"a": 1}}
                    """)).isInstanceOf(MismatchedInputException.class);
        }
    }
}

// SPDX-FileCopyrightText: 2024 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.ckan.mapper;

import io.github.genomicdatainfrastructure.discovery.model.*;
import io.github.genomicdatainfrastructure.discovery.remote.ckan.model.*;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static java.time.OffsetDateTime.parse;
import static org.assertj.core.api.Assertions.assertThat;

class CkanDatasetsMapperTest {

    private final CkanDatasetsMapper mapper = new CkanDatasetsMapperImpl();

    /*
     * The deprecated single-value fields hold the first entry of their list field. MapStruct only
     * calls these helpers with a list, so the null and empty cases are checked here directly.
     */
    @Nested
    class FirstEntryTest {

        @Test
        void a_missing_list_gives_no_first_entry() {
            assertThat(mapper.firstText(null)).isNull();
            assertThat(mapper.firstValueLabel(null)).isNull();
            assertThat(mapper.firstRightsLabel(null)).isNull();
        }

        @Test
        void an_empty_list_gives_no_first_entry() {
            assertThat(mapper.firstText(List.of())).isNull();
            assertThat(mapper.firstValueLabel(List.of())).isNull();
            assertThat(mapper.firstRightsLabel(List.of())).isNull();
        }

        @Test
        void entries_without_a_value_are_skipped() {
            var texts = new ArrayList<String>();
            texts.add(null);
            texts.add("https://example.org/a");
            assertThat(mapper.firstText(texts)).isEqualTo("https://example.org/a");

            var valueLabels = new ArrayList<CkanValueLabel>();
            valueLabels.add(null);
            valueLabels.add(CkanValueLabel.builder().build());
            valueLabels.add(CkanValueLabel.builder().name("http://example.org/type").build());
            assertThat(mapper.firstValueLabel(valueLabels)).isEqualTo(ValueLabel.builder()
                    .value("http://example.org/type")
                    .label("http://example.org/type")
                    .build());
        }

        @Test
        void the_rights_text_is_the_label_of_the_first_statement_or_its_iri() {
            var rights = new ArrayList<CkanRight>();
            rights.add(null);
            rights.add(CkanRight.builder().build());
            rights.add(CkanRight.builder().uri("https://example.org/licence").build());
            rights.add(CkanRight.builder().label("Second").build());

            assertThat(mapper.firstRightsLabel(rights)).isEqualTo("https://example.org/licence");
            assertThat(mapper.mapRights(rights)).hasSize(2);
        }

        @Test
        void a_date_with_line_breaks_is_not_read() {
            assertThat(mapper.map("2024-01-01\r\nINFO forged log line")).isNull();
        }

        @Test
        void a_value_label_with_only_a_label_uses_it_as_value() {
            assertThat(mapper.map(CkanValueLabel.builder().displayName("Open").build()))
                    .isEqualTo(ValueLabel.builder().value("Open").label("Open").build());
        }
    }

    @Nested
    class RetrievedDatasetTest {

        @Test
        void given_ckanPackage_with_empty_collections_should_be_mapped_to_empty_Lists() {
            final var ckanPackage = CkanPackage.builder().build();

            final var actual = mapper.map(ckanPackage);
            final var expected = RetrievedDataset.builder()
                    .dcatTypes(List.of())
                    .custodian(List.of())
                    .hdabCoordinator(List.of())
                    .variables(List.of())
                    .isSeries(false)
                    .conformsTo(List.of())
                    .distributions(List.of())
                    .hasVersions(List.of())
                    .languages(List.of())
                    .themes(List.of())
                    .contacts(List.of())
                    .creators(List.of())
                    .publishers(List.of())
                    .datasetRelationships(List.of())
                    .dataDictionary(List.of())
                    .hdab(List.of())
                    .qualifiedRelation(List.of())
                    .retentionPeriod(List.of())
                    .spatialCoverage(List.of())
                    .provenanceActivity(List.of())
                    .qualifiedAttribution(List.of())
                    .qualityAnnotation(List.of())
                    .purpose(List.of())
                    .legalBasis(List.of())
                    .applicableLegislation(List.of())
                    .codeValues(List.of())
                    .codingSystem(List.of())
                    .healthCategory(List.of())
                    .healthTheme(List.of())
                    .personalData(List.of())
                    .analytics(List.of())
                    .samples(List.of())
                    .keywords(List.of())
                    .temporalCoverage(List.of())
                    .build();

            assertThat(actual)
                    .usingRecursiveComparison()
                    .isEqualTo(expected);
        }

        @Test
        void given_temporalCoverage_split_across_multiple_objects_it_should_keep_all_as_separate_entries() {
            final var ckanPackage = CkanPackage.builder()
                    .temporalCoverage(List.of(
                            CkanTimeWindow.builder().start("2015-02-02T00:00:00+00:00").build(),
                            CkanTimeWindow.builder().end("2018-11-30T00:00:00+00:00").build()))
                    .build();

            final var actual = mapper.map(ckanPackage);

            assertThat(actual.getTemporalCoverage())
                    .isEqualTo(List.of(
                            TimeWindow.builder()
                                    .start(parse("2015-02-02T00:00:00+00:00"))
                                    .build(),
                            TimeWindow.builder()
                                    .end(parse("2018-11-30T00:00:00+00:00"))
                                    .build()));
        }

        @Test
        void given_publisher_with_note_and_several_types_should_map_the_note_and_every_type() {
            final var ckanPackage = CkanPackage.builder()
                    .publisher(List.of(
                            CkanAgent.builder()
                                    .name("publisherName")
                                    .publisherNote("Publisher example note")
                                    .publisherType(List.of(
                                            getCkanValueLabel("Company",
                                                    "http://purl.org/adms/publishertype/Company"),
                                            getCkanValueLabel("National authority",
                                                    "http://purl.org/adms/publishertype/NationalAuthority")))
                                    .build()))
                    .build();

            final var actual = mapper.map(ckanPackage);

            assertThat(actual.getPublishers())
                    .singleElement()
                    .satisfies(publisher -> {
                        assertThat(publisher.getPublisherNote())
                                .isEqualTo("Publisher example note");
                        assertThat(publisher.getPublisherType())
                                .containsExactly(
                                        getValueLabel("Company",
                                                "http://purl.org/adms/publishertype/Company"),
                                        getValueLabel("National authority",
                                                "http://purl.org/adms/publishertype/NationalAuthority"));
                    });
        }

        @Test
        void given_publisher_without_note_and_types_should_leave_them_empty() {
            final var ckanPackage = CkanPackage.builder()
                    .publisher(List.of(CkanAgent.builder().name("publisherName").build()))
                    .build();

            final var actual = mapper.map(ckanPackage);

            assertThat(actual.getPublishers())
                    .singleElement()
                    .satisfies(publisher -> {
                        assertThat(publisher.getPublisherNote()).isNull();
                        assertThat(publisher.getPublisherType()).isEmpty();
                    });
        }

        @Test
        void given_resource_with_issued_and_modified_should_map_release_and_modification_date() {
            final var ckanPackage = CkanPackage.builder()
                    .resources(List.of(
                            CkanResource.builder()
                                    .id("resource_id")
                                    .issued("2024-01-01T00:00:00+00:00")
                                    .modified("2024-02-02T00:00:00+00:00")
                                    .build()))
                    .build();

            final var actual = mapper.map(ckanPackage);

            assertThat(actual.getDistributions())
                    .singleElement()
                    .satisfies(distribution -> {
                        assertThat(distribution.getCreatedAt())
                                .isEqualTo(parse("2024-01-01T00:00:00+00:00"));
                        assertThat(distribution.getModifiedAt())
                                .isEqualTo(parse("2024-02-02T00:00:00+00:00"));
                    });
        }

        @Test
        void given_dates_in_the_formats_ckan_serves_should_map_them_to_utc() {
            assertThat(mapper.map("2024-01-01T10:00:00+02:00"))
                    .isEqualTo(parse("2024-01-01T10:00:00+02:00"));
            assertThat(mapper.map("2024-01-01T10:00:00"))
                    .isEqualTo(parse("2024-01-01T10:00:00+00:00"));
            assertThat(mapper.map("2024-01-01T10:00:00.123456"))
                    .isEqualTo(parse("2024-01-01T10:00:00+00:00"));
            assertThat(mapper.map("2024-01-01")).isEqualTo(parse("2024-01-01T00:00:00+00:00"));
        }

        @Test
        void given_a_date_that_cannot_be_read_should_map_it_to_null_instead_of_failing() {
            final var ckanPackage = CkanPackage.builder()
                    .resources(List.of(
                            CkanResource.builder()
                                    .id("resource_id")
                                    .issued("not a date")
                                    .modified("2024-13-45")
                                    .build()))
                    .build();

            final var actual = mapper.map(ckanPackage);

            assertThat(actual.getDistributions())
                    .singleElement()
                    .satisfies(distribution -> {
                        assertThat(distribution.getCreatedAt()).isNull();
                        assertThat(distribution.getModifiedAt()).isNull();
                    });
        }

        @Test
        void given_only_one_bound_of_the_typical_age_should_keep_it_and_leave_the_other_null() {
            final var onlyMin = mapper.map(CkanPackage.builder().minTypicalAge(18).build());
            final var onlyMax = mapper.map(CkanPackage.builder().maxTypicalAge(65).build());

            assertThat(onlyMin.getMinTypicalAge()).isEqualTo(18);
            assertThat(onlyMin.getMaxTypicalAge()).isNull();
            assertThat(onlyMax.getMinTypicalAge()).isNull();
            assertThat(onlyMax.getMaxTypicalAge()).isEqualTo(65);
        }

        @Test
        void given_ckanPackage_should_be_mapped_to_expected_values() {
            final var ckanPackage = buildCkanPackage();

            final var actual = mapper.map(ckanPackage);
            final var expected = RetrievedDataset.builder()
                    .custodian(List.of())
                    .hdabCoordinator(List.of())
                    .variables(List.of())
                    .id("id")
                    .identifier("identifier")
                    .title("title")
                    .isSeries(false)
                    .version("1.0.0")
                    .ownerOrg("test-organization")
                    .dcatType(getValueLabel("type", "type-uri"))
                    .dcatTypes(List.of(getValueLabel("type", "type-uri")))
                    .description("notes")
                    .themes(getValueLabels("theme", "theme-name", 3))
                    .createdAt(parse("2024-07-01T22:00:00+00:00"))
                    .modifiedAt(parse("2024-07-02T22:00:00+00:00"))
                    .url("url")
                    .urls(List.of("url"))
                    .languages(getValueLabels("language", "en", 2))
                    .hasVersions(getValueLabels("version", "1"))
                    .creators(List.of(
                            Agent.builder().publisherType(List.of())
                                    .openingHours(List.of())
                                    .specialOpeningHours(List.of())
                                    .name("creatorName")
                                    .identifier(List.of("creatorIdentifier"))
                                    .email("email")
                                    .emails(List.of("email"))
                                    .url("url")
                                    .urls(List.of("url"))
                                    .homepage("http://example.com/creator1")
                                    .type(getValueLabel("Creator Type",
                                            "http://example.com/creator/type"))
                                    .country(List.of(getValueLabel("Netherlands",
                                            "http://publications.europa.eu/resource/authority/country/NLD")))
                                    .actedOnBehalfOf(List.of(
                                            Agent.builder().publisherType(List.of())
                                                    .openingHours(List.of())
                                                    .specialOpeningHours(List.of())
                                                    .name("Parent Org 1")
                                                    .country(List.of())
                                                    .actedOnBehalfOf(List.of())
                                                    .build()
                                    ))
                                    .build(),
                            Agent.builder().publisherType(List.of())
                                    .openingHours(List.of())
                                    .specialOpeningHours(List.of())
                                    .name("creatorName2")
                                    .identifier(List.of("creatorIdentifier2"))
                                    .email("email2")
                                    .emails(List.of("email2"))
                                    .url("url2")
                                    .urls(List.of("url2"))
                                    .homepage("http://example.com/creator2")
                                    .type(getValueLabel("Creator Type 2",
                                            "http://example.com/creator/type2"))
                                    .country(List.of(getValueLabel("Belgium",
                                            "http://publications.europa.eu/resource/authority/country/BEL")))
                                    .actedOnBehalfOf(List.of())
                                    .build()
                    ))
                    .publishers(List.of(
                            Agent.builder().publisherType(List.of())
                                    .openingHours(List.of())
                                    .specialOpeningHours(List.of())
                                    .name("publisherName")
                                    .identifier(List.of("publisherIdentifier"))
                                    .email("email")
                                    .emails(List.of("email"))
                                    .url("url")
                                    .urls(List.of("url"))
                                    .homepage("http://example.com/publisher1")
                                    .type(getValueLabel("Publisher Type",
                                            "http://example.com/publisher/type"))
                                    .country(List.of(getValueLabel("Netherlands",
                                            "http://publications.europa.eu/resource/authority/country/NLD")))
                                    .actedOnBehalfOf(List.of())
                                    .build(),
                            Agent.builder().publisherType(List.of())
                                    .openingHours(List.of())
                                    .specialOpeningHours(List.of())
                                    .name("publisherName2")
                                    .identifier(List.of("publisherIdentifier2"))
                                    .email("email2")
                                    .emails(List.of("email2"))
                                    .url("url2")
                                    .urls(List.of("url2"))
                                    .homepage("http://example.com/publisher2")
                                    .type(getValueLabel("Publisher Type 2",
                                            "http://example.com/publisher/type2"))
                                    .country(List.of(getValueLabel("Belgium",
                                            "http://publications.europa.eu/resource/authority/country/BEL")))
                                    .actedOnBehalfOf(List.of())
                                    .build()
                    ))
                    .accessRights(getValueLabel("accessRights", "public", 10))
                    .status(getValueLabel("Under Development",
                            "http://publications.europa.eu/resource/authority/dataset-status/DEVELOP"))
                    .conformsTo(
                            getValueLabels("DCAT-AP 3.0", "https://data.europa.eu/dcat-ap/3.0"))
                    .provenance("provenance")
                    .keywords(List.of("key-tag"))
                    .spatial(getValueLabel("spatial", "uri"))
                    .distributions(List.of(
                            RetrievedDistribution.builder()
                                    .rightsStatements(List.of())
                                    .id("resource_id")
                                    .title("resource_name")
                                    .description("resource_description")
                                    .createdAt(parse("2025-03-19T00:00Z"))
                                    .modifiedAt(parse("2025-03-19T13:37:05Z"))
                                    .format(getValueLabel("format", "pdf", 1))
                                    .accessUrl("https://accessUrl.com")
                                    .accessUrls(List.of("https://accessUrl.com"))
                                    .downloadUrl("https://downloadUrl.com")
                                    .downloadUrls(List.of("https://downloadUrl.com"))
                                    .compressionFormat(getValueLabel("gzip", "gzip"))
                                    .checksumAlgorithm(getValueLabel("SHA-256", "sha-256"))
                                    .languages(getValueLabels("language", "en", 2))
                                    .accessService(List.of(buildAccessService()))
                                    .applicableLegislation(List.of(
                                            getValueLabel("Regulation (EU) 2022/868",
                                                    "http://data.europa.eu/eli/reg/2022/868/oj")))
                                    .conformsTo(
                                            getValueLabels("DCAT-AP 3.0",
                                                    "https://data.europa.eu/dcat-ap/3.0"))
                                    .documentation(List.of())
                                    .retentionPeriod(List.of())
                                    .build()))
                    .contacts(List.of(
                            ContactPoint.builder()
                                    .name("Contact 1")
                                    .email("contact1@example.com")
                                    .identifier("contact-identifier-1")
                                    .url(List.of("http://example.com/contact-1"))
                                    .build(),
                            ContactPoint.builder()
                                    .name("Contact 2")
                                    .email("contact2@example.com")
                                    .identifier("contact-identifier-2")
                                    .url(List.of("http://example.com/contact-2"))
                                    .build()
                    ))
                    .datasetRelationships(List.of(
                            DatasetRelationEntry.builder().relation("Relation 1")
                                    .target("Dataset 1")
                                    .build(),
                            DatasetRelationEntry.builder().relation("Relation 2")
                                    .target("Dataset 2")
                                    .build()
                    ))
                    .dataDictionary(List.of(
                            DatasetDictionaryEntry.builder().name("Entry 1").type("Type 1")
                                    .description(
                                            "Description 1")
                                    .build(),
                            DatasetDictionaryEntry.builder().name("Entry 2").type("Type 2")
                                    .description(
                                            "Description 2")
                                    .build()
                    ))
                    .alternateIdentifier(List.of("internalURI:admsIdentifier0"))
                    .analytics(List.of(
                            RetrievedDistribution.builder()
                                    .rightsStatements(List.of())
                                    .id("analytics_resource_id")
                                    .title("analytics_resource_name")
                                    .description("analytics_resource_description")
                                    .createdAt(parse("2025-03-19T00:00Z"))
                                    .modifiedAt(parse("2025-03-19T13:37:05Z"))
                                    .format(getValueLabel("format", "json", 1))
                                    .accessUrl("https://analytics-accessUrl.com")
                                    .accessUrls(List.of("https://analytics-accessUrl.com"))
                                    .downloadUrl("https://analytics-downloadUrl.com")
                                    .downloadUrls(List.of("https://analytics-downloadUrl.com"))
                                    .languages(List.of())
                                    .conformsTo(List.of())
                                    .applicableLegislation(List.of())
                                    .documentation(null)
                                    .retentionPeriod(List.of())
                                    .accessService(List.of())
                                    .build()))
                    .samples(List.of(
                            RetrievedDistribution.builder()
                                    .rightsStatements(List.of())
                                    .id("sample_resource_id")
                                    .title("sample_resource_name")
                                    .description("sample_resource_description")
                                    .createdAt(parse("2025-03-19T00:00Z"))
                                    .modifiedAt(parse("2025-03-19T13:37:05Z"))
                                    .format(getValueLabel("format", "csv", 1))
                                    .accessUrl("https://sample-accessUrl.com")
                                    .accessUrls(List.of("https://sample-accessUrl.com"))
                                    .downloadUrl("https://sample-downloadUrl.com")
                                    .downloadUrls(List.of("https://sample-downloadUrl.com"))
                                    .languages(List.of())
                                    .conformsTo(List.of())
                                    .applicableLegislation(List.of())
                                    .documentation(null)
                                    .retentionPeriod(List.of())
                                    .accessService(List.of())
                                    .build()))
                    .applicableLegislation(List.of(
                            getValueLabel("Regulation (EU) 2022/868",
                                    "http://data.europa.eu/eli/reg/2022/868/oj")))
                    .codeValues(List.of(
                            getValueLabel("Code Label One", "http://example.com/code1", 7),
                            getValueLabel("Code Label Two", "http://example.com/code2", 8)))
                    .codingSystem(List.of(
                            getValueLabel("Coding System", "http://example.com/codingSystem")))
                    .hdab(List.of(Agent.builder().publisherType(List.of())
                            .openingHours(List.of())
                            .specialOpeningHours(List.of())
                            .name("EU Health Data Access Body")
                            .email("hdab@example.com")
                            .emails(List.of("hdab@example.com"))
                            .url("https://www.example.com/hdab")
                            .urls(List.of("https://www.example.com/hdab"))
                            .country(List.of())
                            .actedOnBehalfOf(List.of())
                            .build()))
                    .healthCategory(List.of(
                            getValueLabel("Genomics",
                                    "http://example.com/health-category/genomics", 6),
                            getValueLabel("Medical Imaging",
                                    "http://example.com/health-category/medical-imaging", 3),
                            getValueLabel("Electronic Health Records",
                                    "http://example.com/health-category/ehr", 1)))
                    .healthTheme(List.of(
                            getValueLabel("Health Theme 1",
                                    "http://www.wikidata.org/entity/Q58624061", 4),
                            getValueLabel("Health Theme 2",
                                    "http://www.wikidata.org/entity/Q7907952", 2)))
                    .legalBasis(List.of(
                            getValueLabel("Consent", "https://w3id.org/dpv#Consent")))
                    .maxTypicalAge(100)
                    .minTypicalAge(0)
                    .numberOfRecords(123456789)
                    .numberOfUniqueIndividuals(123456789)
                    .personalData(List.of(
                            getValueLabel("Age", "https://w3id.org/dpv/dpv-pd#Age", 9),
                            getValueLabel("Gender", "https://w3id.org/dpv/dpv-pd#Gender", 8),
                            getValueLabel("Health Record",
                                    "https://w3id.org/dpv/dpv-pd#HealthRecord", 7)))
                    .populationCoverage(
                            "This example includes a very non-descript population")
                    .trustedDataHolder(true)
                    .purpose(List.of(
                            getValueLabel("Academic Research",
                                    "https://w3id.org/dpv#AcademicResearch")))
                    .qualifiedRelation(List.of(
                            RetrievedDatasetQualifiedRelationInner.builder()
                                    .relation("http://example.com/dataset/3.141592")
                                    .relations(List.of("http://example.com/dataset/3.141592"))
                                    .role(getValueLabel("Academic Research Role",
                                            "https://w3id.org/dpv#AcademicResearchRole", 11))
                                    .roles(List.of(getValueLabel("Academic Research Role",
                                            "https://w3id.org/dpv#AcademicResearchRole", 11)))
                                    .build()))
                    .retentionPeriod(List.of(
                            TimeWindow.builder()
                                    .start(parse("2024-07-01T22:00:00Z"))
                                    .end(parse("2024-07-02T22:00:00Z"))
                                    .build()))
                    .spatialCoverage(List.of(
                            SpatialCoverage.builder()
                                    .uri(getValueLabel("Utrecht, Netherlands",
                                            "https://www.geonames.org/2745912/utrecht.html"))
                                    .text("Utrecht, Netherlands")
                                    .geom("POLYGON((5.045 52.090, 5.145 52.090, 5.145 52.150, 5.045 52.150, 5.045 52.090))")
                                    .bbox("5.045,52.090,5.145,52.150")
                                    .centroid("5.095,52.120")
                                    .build()))
                    .spatialResolutionInMeters(10.0f)
                    .temporalCoverage(List.of(
                            TimeWindow.builder()
                                    .start(parse("2024-07-12T22:00:00+00:00"))
                                    .end(parse("2024-07-13T22:00:00+00:00"))
                                    .build()))
                    .temporalResolution("P1D")
                    .provenanceActivity(List.of())
                    .qualifiedAttribution(List.of())
                    .qualityAnnotation(List.of(
                            RetrievedDatasetQualityAnnotationInner.builder()
                                    .body(getValueLabel("Data Quality",
                                            "http://example.com/quality/body"))
                                    .motivatedBy(getValueLabel("Assessed",
                                            "http://www.w3.org/ns/oa#assessing"))
                                    .target("http://example.com/quality-target")
                                    .build()))
                    .build();

            assertThat(actual)
                    .usingRecursiveComparison()
                    .isEqualTo(expected);
        }

        @Test
        void given_accessService_without_theme_should_map_to_empty_theme_list() {
            final var ckanPackage = buildCkanPackageWithAccessService(
                    buildCkanAccessServiceWithoutTheme());

            final var actual = mapper.map(ckanPackage);

            assertThat(actual.getDistributions())
                    .hasSize(1);
            assertThat(actual.getDistributions().getFirst().getAccessService())
                    .hasSize(1);
            assertThat(actual.getDistributions().getFirst().getAccessService().getFirst()
                    .getTheme())
                    .isEmpty();
        }

        @Test
        void given_accessService_with_multiple_themes_should_map_all_theme_entries() {
            final var ckanPackage = buildCkanPackageWithAccessService(
                    buildCkanAccessServiceWithThemes());

            final var actual = mapper.map(ckanPackage);

            assertThat(actual.getDistributions())
                    .hasSize(1);
            assertThat(actual.getDistributions().getFirst().getAccessService())
                    .hasSize(1);
            assertThat(actual.getDistributions().getFirst().getAccessService().getFirst()
                    .getTheme())
                    .usingRecursiveComparison()
                    .isEqualTo(List.of(
                            getValueLabel("Service Theme 1",
                                    "http://example.com/service/theme/1"),
                            getValueLabel("Service Theme 2",
                                    "http://example.com/service/theme/2")
                    ));
        }

    }

    private static CkanPackage buildCkanPackage() {
        return baseCkanPackageBuilder()
                .resources(getCkanResourcesWithAnalyticsAndSamples())
                .build();
    }

    private static CkanPackage buildCkanPackageWithAccessService(
            CkanResourceAccessServicesInner accessService) {
        return baseCkanPackageBuilder()
                .resources(getCkanResourcesWithAccessService(accessService))
                .build();
    }

    private static @NotNull List<CkanResource> getCkanResourcesWithAnalyticsAndSamples() {
        return List.of(
                // Regular distribution resource
                CkanResource.builder()
                        .id("resource_id")
                        .name("resource_name")
                        .description("resource_description")
                        .format(getCkanValueLabel("format", "pdf", 1))
                        .accessUrl(List.of("https://accessUrl.com"))
                        .downloadUrl(List.of("https://downloadUrl.com"))
                        .issued("2025-03-19")
                        .modified("2025-03-19T13:37:05Z")
                        .compressFormat(getCkanValueLabel("gzip", "gzip"))
                        .hashAlgorithm(getCkanValueLabel("SHA-256", "sha-256"))
                        .accessServices(List.of(buildCkanAccessService()))
                        .language(getCkanValueLabels("language", "en", 2))
                        .applicableLegislation(List.of(getCkanValueLabel("Regulation (EU) 2022/868",
                                "http://data.europa.eu/eli/reg/2022/868/oj")))
                        .conformsTo(getCkanValueLabels("DCAT-AP 3.0",
                                "https://data.europa.eu/dcat-ap/3.0"))
                        .documentation(List.of())
                        .build(),
                // Analytics distribution resource
                CkanResource.builder()
                        .id("analytics_resource_id")
                        .name("analytics_resource_name")
                        .uri("http://example.com/analytics")
                        .description("analytics_resource_description")
                        .format(getCkanValueLabel("format", "json", 1))
                        .accessUrl(List.of("https://analytics-accessUrl.com"))
                        .downloadUrl(List.of("https://analytics-downloadUrl.com"))
                        .issued("2025-03-19")
                        .modified("2025-03-19T13:37:05Z")
                        .build(),
                // Sample distribution resource
                CkanResource.builder()
                        .id("sample_resource_id")
                        .name("sample_resource_name")
                        .uri("http://example.com/sample")
                        .description("sample_resource_description")
                        .format(getCkanValueLabel("format", "csv", 1))
                        .accessUrl(List.of("https://sample-accessUrl.com"))
                        .downloadUrl(List.of("https://sample-downloadUrl.com"))
                        .issued("2025-03-19")
                        .modified("2025-03-19T13:37:05Z")
                        .build()
        );
    }

    private static CkanPackage.CkanPackageBuilder baseCkanPackageBuilder() {
        return CkanPackage.builder()
                .id("id")
                .identifier("identifier")
                .title("title")
                .version("1.0.0")
                .licenseId("CC-BY-4.0")
                .ownerOrg("test-organization")
                .type(getCkanValueLabel("dataset", "dataset"))
                .dcatType(List.of(getCkanValueLabel("type", "type-uri")))
                .notes("notes")
                .theme(getCkanValueLabels("theme", "theme-name", 3))
                .issued("2024-07-01T22:00:00+00:00")
                .modified("2024-07-02T22:00:00Z")
                .tags(getCkanTags())
                .url(List.of("url"))
                .language(getCkanValueLabels("language", "en", 2))
                .hasVersion(getCkanValueLabels("version", "1"))
                .accessRights(getCkanValueLabel("accessRights", "public", 10))
                .datasetStatus(getCkanValueLabel("Under Development",
                        "http://publications.europa.eu/resource/authority/dataset-status/DEVELOP"))
                .conformsTo(
                        getCkanValueLabels("DCAT-AP 3.0", "https://data.europa.eu/dcat-ap/3.0"))
                .provenance("provenance")
                .spatialUri(getCkanValueLabel("spatial", "uri"))
                .contact(List.of(
                        CkanContactPoint.builder()
                                .name("Contact 1")
                                .email("contact1@example.com")
                                .identifier("contact-identifier-1")
                                .url(List.of("http://example.com/contact-1"))
                                .build(),
                        CkanContactPoint.builder()
                                .name("Contact 2")
                                .email("contact2@example.com")
                                .identifier("contact-identifier-2")
                                .url(List.of("http://example.com/contact-2"))
                                .build()
                ))
                .creator(List.of(
                        CkanAgent.builder()
                                .name("creatorName")
                                .identifier(List.of("creatorIdentifier"))
                                .email(List.of("email"))
                                .url(List.of("url"))
                                .homepage("http://example.com/creator1")
                                .type(getCkanValueLabel("Creator Type",
                                        "http://example.com/creator/type"))
                                .country(List.of(getCkanValueLabel("Netherlands",
                                        "http://publications.europa.eu/resource/authority/country/NLD")))
                                .actedOnBehalfOf(List.of(
                                        CkanAgent.builder()
                                                .name("Parent Org 1")
                                                .build()
                                ))
                                .build(),
                        CkanAgent.builder()
                                .name("creatorName2")
                                .identifier(List.of("creatorIdentifier2"))
                                .email(List.of("email2"))
                                .url(List.of("url2"))
                                .homepage("http://example.com/creator2")
                                .type(getCkanValueLabel("Creator Type 2",
                                        "http://example.com/creator/type2"))
                                .country(List.of(getCkanValueLabel("Belgium",
                                        "http://publications.europa.eu/resource/authority/country/BEL")))
                                .build()
                ))
                .publisher(List.of(
                        CkanAgent.builder()
                                .name("publisherName")
                                .identifier(List.of("publisherIdentifier"))
                                .email(List.of("email"))
                                .url(List.of("url"))
                                .homepage("http://example.com/publisher1")
                                .type(getCkanValueLabel("Publisher Type",
                                        "http://example.com/publisher/type"))
                                .country(List.of(getCkanValueLabel("Netherlands",
                                        "http://publications.europa.eu/resource/authority/country/NLD")))
                                .build(),
                        CkanAgent.builder()
                                .name("publisherName2")
                                .identifier(List.of("publisherIdentifier2"))
                                .email(List.of("email2"))
                                .url(List.of("url2"))
                                .homepage("http://example.com/publisher2")
                                .type(getCkanValueLabel("Publisher Type 2",
                                        "http://example.com/publisher/type2"))
                                .country(List.of(getCkanValueLabel("Belgium",
                                        "http://publications.europa.eu/resource/authority/country/BEL")))
                                .build()
                ))
                .datasetRelationships(List.of(
                        CkanDatasetRelationEntry.builder().target("Dataset 1").relation(
                                "Relation 1").build(),
                        CkanDatasetRelationEntry.builder().target("Dataset 2").relation(
                                "Relation 2").build()
                ))
                .dataDictionary(List.of(
                        CkanDatasetDictionaryEntry.builder().name("Entry 1").type("Type 1")
                                .description("Description 1").build(),
                        CkanDatasetDictionaryEntry.builder().name("Entry 2").type("Type 2")
                                .description("Description 2").build()
                ))
                .healthTheme(List.of(
                        getCkanValueLabel("Health Theme 1",
                                "http://www.wikidata.org/entity/Q58624061", 4),
                        getCkanValueLabel("Health Theme 2",
                                "http://www.wikidata.org/entity/Q7907952", 2)))
                .healthCategory(List.of(
                        getCkanValueLabel("Genomics",
                                "http://example.com/health-category/genomics", 6),
                        getCkanValueLabel("Medical Imaging",
                                "http://example.com/health-category/medical-imaging", 3),
                        getCkanValueLabel("Electronic Health Records",
                                "http://example.com/health-category/ehr", 1)))
                .legalBasis(List.of(getCkanValueLabel("Consent", "https://w3id.org/dpv#Consent")))
                .hdab(List.of(
                        CkanAgent.builder()
                                .name("EU Health Data Access Body")
                                .url(List.of("https://www.example.com/hdab"))
                                .email(List.of("hdab@example.com"))
                                .build()
                )
                )
                .minTypicalAge(0)
                .maxTypicalAge(100)
                .numberOfRecords(123456789)
                .numberOfUniqueIndividuals(123456789)
                .personalData(List.of(
                        getCkanValueLabel("Age", "https://w3id.org/dpv/dpv-pd#Age", 9),
                        getCkanValueLabel("Gender", "https://w3id.org/dpv/dpv-pd#Gender", 8),
                        getCkanValueLabel("Health Record",
                                "https://w3id.org/dpv/dpv-pd#HealthRecord", 7)))
                .populationCoverage("This example includes a very non-descript population")
                .trustedDataHolder(true)
                .purpose(List.of(getCkanValueLabel("Academic Research",
                        "https://w3id.org/dpv#AcademicResearch")))
                .retentionPeriod(List.of(
                        CkanTimeWindow.builder()
                                .start("2024-07-01T22:00:00+00:00")
                                .end("2024-07-02T22:00:00+00:00")
                                .build()
                ))
                .codeValues(List.of(
                        getCkanValueLabel("Code Label One", "http://example.com/code1", 7),
                        getCkanValueLabel("Code Label Two", "http://example.com/code2", 8)))
                .analytics(List.of("http://example.com/analytics"))
                .sample(List.of("http://example.com/sample"))
                .codingSystem(List.of(getCkanValueLabel("Coding System",
                        "http://example.com/codingSystem")))
                .applicableLegislation(List.of(getCkanValueLabel(
                        "Regulation (EU) 2022/868", "http://data.europa.eu/eli/reg/2022/868/oj")))
                .qualifiedRelation(List.of(
                        CkanPackageQualifiedRelationInner.builder()
                                .role(List.of(getCkanValueLabel("Academic Research Role",
                                        "https://w3id.org/dpv#AcademicResearchRole", 11)))
                                .relation(List.of("http://example.com/dataset/3.141592"))
                                .build()
                ))
                .qualityAnnotation(List.of(
                        CkanPackageQualityAnnotationInner.builder()
                                .body(getCkanValueLabel("Data Quality",
                                        "http://example.com/quality/body"))
                                .motivatedBy(getCkanValueLabel("Assessed",
                                        "http://www.w3.org/ns/oa#assessing"))
                                .target("http://example.com/quality-target")
                                .build()
                ))
                .temporalCoverage(List.of(
                        CkanTimeWindow.builder()
                                .start("2024-07-12T22:00:00+00:00")
                                .end("2024-07-13T22:00:00+00:00")
                                .build()))
                .temporalResolution("P1D")
                .alternateIdentifier(List.of("internalURI:admsIdentifier0"))
                .spatialCoverage(List.of(
                        CkanSpatialCoverage.builder()
                                .uri(getCkanValueLabel("Utrecht, Netherlands",
                                        "https://www.geonames.org/2745912/utrecht.html"))
                                .text("Utrecht, Netherlands")
                                .geom("POLYGON((5.045 52.090, 5.145 52.090, 5.145 52.150, 5.045 52.150, 5.045 52.090))")
                                .bbox("5.045,52.090,5.145,52.150")
                                .centroid("5.095,52.120")
                                .build()
                ))
                .spatialResolutionInMeters(10.0f)
                .alternateIdentifier(List.of("internalURI:admsIdentifier0"))
                .inSeries(List.of("series-1", "series-2", "series-2", " "));
    }

    @Nested
    class SearchedDatasetTest {

        static Stream<Arguments> arguments() {
            return Stream.of(
                    Arguments.of(null, Collections.emptyList()), // null strings should be considered blank
                    Arguments.of(PackagesSearchResult.builder().results(Collections.emptyList())
                            .build(), Collections.emptyList()),
                    Arguments.of(PackagesSearchResult.builder().results(List.of(buildCkanPackage()))
                            .build(), List.of(buildSearchedDataset()))
            );
        }

        @ParameterizedTest
        @MethodSource("arguments")
        void given_list_of_SearchedDataset_it_should_be_mapped_properly(PackagesSearchResult result,
                List<SearchedDataset> expected) {
            final var actual = mapper.map(result);
            assertThat(actual)
                    .usingRecursiveComparison()
                    .isEqualTo(expected);
        }

        @Test
        void given_split_temporal_coverage_should_map_summary_start_and_end_on_search_result() {
            final var ckanPackage = CkanPackage.builder()
                    .id("dataset-id")
                    .title("Dataset title")
                    .notes("Dataset description")
                    .type(getCkanValueLabel("dataset", "dataset"))
                    .temporalCoverage(List.of(
                            CkanTimeWindow.builder()
                                    .start("2021-03-01T00:00:00+00:00")
                                    .end("2021-12-31T00:00:00+00:00")
                                    .build(),
                            CkanTimeWindow.builder()
                                    .start("2018-05-01T00:00:00+00:00")
                                    .build(),
                            CkanTimeWindow.builder()
                                    .end("2024-02-01T00:00:00+00:00")
                                    .build()))
                    .build();

            final var actual = mapper.mapToSearchedDataset(ckanPackage);

            assertThat(actual.getTemporalCoverageStart())
                    .isEqualTo(parse("2018-05-01T00:00:00Z"));
            assertThat(actual.getTemporalCoverageEnd())
                    .isEqualTo(parse("2024-02-01T00:00:00Z"));
        }

        @Test
        void given_null_temporal_coverage_should_map_null_summary_fields() {
            final var ckanPackage = CkanPackage.builder()
                    .id("dataset-id")
                    .title("Dataset title")
                    .notes("Dataset description")
                    .type(getCkanValueLabel("dataset", "dataset"))
                    .temporalCoverage(null)
                    .build();

            final var actual = mapper.mapToSearchedDataset(ckanPackage);

            assertThat(actual.getTemporalCoverage()).isEmpty();
            assertThat(actual.getTemporalCoverageStart()).isNull();
            assertThat(actual.getTemporalCoverageEnd()).isNull();
        }

        @Test
        void given_empty_temporal_coverage_should_map_null_summary_fields() {
            final var ckanPackage = CkanPackage.builder()
                    .id("dataset-id")
                    .title("Dataset title")
                    .notes("Dataset description")
                    .type(getCkanValueLabel("dataset", "dataset"))
                    .temporalCoverage(List.of())
                    .build();

            final var actual = mapper.mapToSearchedDataset(ckanPackage);

            assertThat(actual.getTemporalCoverageStart()).isNull();
            assertThat(actual.getTemporalCoverageEnd()).isNull();
        }

        @Test
        void given_temporal_coverage_without_valid_start_or_end_should_map_null_summary_fields() {
            final var temporalCoverage = new ArrayList<CkanTimeWindow>();
            temporalCoverage.add(null);
            temporalCoverage.add(CkanTimeWindow.builder().start(" ").end(" ").build());
            temporalCoverage.add(CkanTimeWindow.builder().start(null).end(null).build());

            final var ckanPackage = CkanPackage.builder()
                    .id("dataset-id")
                    .title("Dataset title")
                    .notes("Dataset description")
                    .type(getCkanValueLabel("dataset", "dataset"))
                    .temporalCoverage(temporalCoverage)
                    .build();

            final var actual = mapper.mapToSearchedDataset(ckanPackage);

            assertThat(actual.getTemporalCoverageStart()).isNull();
            assertThat(actual.getTemporalCoverageEnd()).isNull();
        }

        @Test
        void given_dcat_type_should_prefer_it_over_explicit_dataset_type() {
            final var ckanPackage = CkanPackage.builder()
                    .id("dataset-id")
                    .title("Dataset title")
                    .notes("Dataset description")
                    .datasetType("externally-governed")
                    .dcatType(List.of(getCkanValueLabel("Synthetic data",
                            "https://publications.europa.eu/resource/authority/dataset-type/SYNTHETIC_DATA")))
                    .build();

            final var actual = mapper.mapToSearchedDataset(ckanPackage);

            assertThat(actual.getDatasetType()).isEqualTo("Synthetic data");
        }

        @Test
        void given_missing_dcat_type_should_fallback_to_explicit_dataset_type() {
            final var ckanPackage = CkanPackage.builder()
                    .id("dataset-id")
                    .title("Dataset title")
                    .notes("Dataset description")
                    .datasetType("externally-governed")
                    .build();

            final var actual = mapper.mapToSearchedDataset(ckanPackage);

            assertThat(actual.getDatasetType()).isEqualTo("externally-governed");
        }

        @Test
        void given_publisher_type_without_value_or_label_should_map_type_as_null() {
            final var ckanPackage = CkanPackage.builder()
                    .id("dataset-id")
                    .title("Dataset title")
                    .notes("Dataset description")
                    .publisher(List.of(
                            CkanAgent.builder()
                                    .name("publisherName")
                                    .type(CkanValueLabel.builder().name(null).displayName(null)
                                            .build())
                                    .build()))
                    .build();

            final var actual = mapper.mapToSearchedDataset(ckanPackage);

            assertThat(actual.getPublishers())
                    .singleElement()
                    .extracting(Agent::getType)
                    .isNull();
        }

        @NotNull
        private static SearchedDataset buildSearchedDataset() {
            return SearchedDataset.builder()
                    .id("id")
                    .identifier("identifier")
                    .title("title")
                    .datasetType("type")
                    .isSeries(false)
                    .description("notes")
                    .publishers(List.of(Agent.builder().publisherType(List.of())
                            .openingHours(List.of())
                            .specialOpeningHours(List.of())
                            .name("publisherName")
                            .email("email")
                            .emails(List.of("email"))
                            .url("url")
                            .urls(List.of("url"))
                            .homepage("http://example.com/publisher1")
                            .identifier(List.of("publisherIdentifier"))
                            .type(getValueLabel("Publisher Type",
                                    "http://example.com/publisher/type"))
                            .country(List.of(getValueLabel("Netherlands",
                                    "http://publications.europa.eu/resource/authority/country/NLD")))
                            .actedOnBehalfOf(List.of())
                            .build(),
                            Agent.builder().publisherType(List.of())
                                    .openingHours(List.of())
                                    .specialOpeningHours(List.of())
                                    .name("publisherName2")
                                    .email("email2")
                                    .emails(List.of("email2"))
                                    .url("url2")
                                    .urls(List.of("url2"))
                                    .homepage("http://example.com/publisher2")
                                    .identifier(List.of("publisherIdentifier2"))
                                    .type(getValueLabel("Publisher Type 2",
                                            "http://example.com/publisher/type2"))
                                    .country(List.of(getValueLabel("Belgium",
                                            "http://publications.europa.eu/resource/authority/country/BEL")))
                                    .actedOnBehalfOf(List.of())
                                    .build()))
                    .themes(getValueLabels("theme", "theme-name", 3))
                    .keywords(List.of("key-tag"))
                    .modifiedAt(OffsetDateTime.parse("2024-07-02T22:00Z"))
                    .createdAt(OffsetDateTime.parse("2024-07-01T22:00Z"))
                    .distributionsCount(1)
                    .inSeriesCount(2)
                    .numberOfUniqueIndividuals(123456789)
                    .accessRights(getValueLabel("accessRights", "public", 10))
                    .conformsTo(
                            getValueLabels("DCAT-AP 3.0",
                                    "https://data.europa.eu/dcat-ap/3.0"))
                    .temporalCoverage(List.of(
                            TimeWindow.builder()
                                    .start(parse("2024-07-12T22:00Z"))
                                    .end(parse("2024-07-13T22:00Z"))
                                    .build()))
                    .temporalCoverageStart(parse("2024-07-12T22:00Z"))
                    .temporalCoverageEnd(parse("2024-07-13T22:00Z"))
                    .build();
        }
    }

    @Nested
    class QualifiedAttributionTest {

        @Test
        void given_qualified_attribution_role_label_is_mapped_to_value_label() {
            var role = CkanValueLabel.builder()
                    .name("http://inspire.ec.europa.eu/metadata-codelist/ResponsiblePartyRole/author")
                    .displayName("Author")
                    .build();
            var ckanPackage = CkanPackage.builder()
                    .id("package-id")
                    .qualifiedAttribution(List.of(
                            io.github.genomicdatainfrastructure.discovery.remote.ckan.model.CkanPackageQualifiedAttributionInner
                                    .builder()
                                    .role(List.of(role))
                                    .build()))
                    .build();

            var actual = mapper.map(ckanPackage).getQualifiedAttribution();

            var expectedRole = ValueLabel.builder()
                    .value("http://inspire.ec.europa.eu/metadata-codelist/ResponsiblePartyRole/author")
                    .label("Author")
                    .build();
            assertThat(actual).hasSize(1);
            assertThat(actual.get(0).getRole()).isEqualTo(expectedRole);
            assertThat(actual.get(0).getRoles()).containsExactly(expectedRole);
        }
    }

    @Nested
    class KeywordsTest {

        @Test
        void given_null_ckanPackage_returns_empty_list() {
            assertThat(mapper.keywords(null)).isEmpty();
        }

        @Test
        void given_ckanPackage_without_tags_returns_empty_list() {
            var ckanPackage = CkanPackage.builder().tags(null).build();

            assertThat(mapper.keywords(ckanPackage)).isEmpty();
        }

        @Test
        void given_ckanPackage_with_tags_returns_tags() {
            var ckanPackage = CkanPackage.builder()
                    .tags(List.of("tag1", "tag2", "tag3"))
                    .build();

            assertThat(mapper.keywords(ckanPackage)).containsExactly("tag1", "tag2", "tag3");
        }

        @Test
        void given_ckanPackage_with_blank_duplicate_and_spaced_tags_cleans_them() {
            var ckanPackage = CkanPackage.builder()
                    .tags(List.of("  spaced tag  ", "", "  ", "same", "same"))
                    .build();

            assertThat(mapper.keywords(ckanPackage)).containsExactly("spaced tag", "same");
        }

        @Test
        void given_tagsTranslated_in_other_languages_does_not_add_them() {
            var ckanPackage = CkanPackage.builder()
                    .tags(List.of("genomica"))
                    .tagsTranslated(Map.of(
                            "en", List.of("genomics"),
                            "nl", List.of("genomica")
                    ))
                    .build();

            assertThat(mapper.keywords(ckanPackage)).containsExactly("genomica");
        }
    }

    @Nested
    class IsDatasetSeriesTest {

        @Test
        void given_null_ckanPackage_returns_false() {
            assertThat(mapper.isDatasetSeries(null)).isFalse();
        }

        @Test
        void given_ckanPackage_without_type_returns_false() {
            var ckanPackage = CkanPackage.builder().build();

            assertThat(mapper.isDatasetSeries(ckanPackage)).isFalse();
        }

        @Test
        void given_dataset_series_type_name_returns_true() {
            var ckanPackage = CkanPackage.builder()
                    .type(getCkanValueLabel("dataset_series", "dataset_series"))
                    .build();

            assertThat(mapper.isDatasetSeries(ckanPackage)).isTrue();
        }

        @Test
        void given_dataset_series_type_display_name_returns_true() {
            var ckanPackage = CkanPackage.builder()
                    .type(CkanValueLabel.builder()
                            .name(" ")
                            .displayName("dataset_series")
                            .build())
                    .build();

            assertThat(mapper.isDatasetSeries(ckanPackage)).isTrue();
        }

        @Test
        void given_dataset_type_returns_false() {
            var ckanPackage = CkanPackage.builder()
                    .type(getCkanValueLabel("dataset", "dataset"))
                    .build();

            assertThat(mapper.isDatasetSeries(ckanPackage)).isFalse();
        }
    }

    private static @NotNull List<CkanResource> getCkanResourcesWithAccessService(
            CkanResourceAccessServicesInner accessService) {
        return List.of(
                CkanResource.builder()
                        .id("resource_id")
                        .name("resource_name")
                        .description("resource_description")
                        .format(getCkanValueLabel("format", "pdf", 1))
                        .accessUrl(List.of("https://accessUrl.com"))
                        .downloadUrl(List.of("https://downloadUrl.com"))
                        .issued("2025-03-19")
                        .modified("2025-03-19T13:37:05Z")
                        .compressFormat(getCkanValueLabel("gzip", "gzip"))
                        .hashAlgorithm(getCkanValueLabel("SHA-256", "sha-256"))
                        .accessServices(List.of(accessService))
                        .applicableLegislation(List.of(getCkanValueLabel("Regulation (EU) 2022/868",
                                "http://data.europa.eu/eli/reg/2022/868/oj")))
                        .language(getCkanValueLabels("language", "en", 2))
                        .conformsTo(getCkanValueLabels("DCAT-AP 3.0",
                                "https://data.europa.eu/dcat-ap/3.0"))
                        .documentation(List.of())
                        .build());
    }

    private static AccessServiceInner buildAccessService() {
        return AccessServiceInner.builder()
                .id("access-service-id")
                .conformsTo(getValueLabels("OGC API", "http://example.com/spec/ogc-api"))
                .license(getValueLabel("Service License", "http://example.com/license/service"))
                .theme(getValueLabels("Service Theme", "http://example.com/service/theme"))
                .applicableLegislation(List.of())
                .contact(List.of())
                .creator(List.of())
                .format(List.of())
                .languages(List.of())
                .publisher(List.of())
                .hvdCategory(List.of())
                .build();
    }

    private static CkanResourceAccessServicesInner buildCkanAccessService() {
        return CkanResourceAccessServicesInner.builder()
                .identifier("access-service-id")
                .conformsTo(
                        getCkanValueLabels("OGC API", "http://example.com/spec/ogc-api"))
                .license(getCkanValueLabel("Service License", "http://example.com/license/service"))
                .theme(getCkanValueLabels("Service Theme", "http://example.com/service/theme"))
                .build();
    }

    private static CkanResourceAccessServicesInner buildCkanAccessServiceWithoutTheme() {
        return CkanResourceAccessServicesInner.builder()
                .identifier("access-service-id")
                .conformsTo(
                        getCkanValueLabels("OGC API", "http://example.com/spec/ogc-api"))
                .license(getCkanValueLabel("Service License", "http://example.com/license/service"))
                .build();
    }

    private static CkanResourceAccessServicesInner buildCkanAccessServiceWithThemes() {
        return CkanResourceAccessServicesInner.builder()
                .identifier("access-service-id")
                .conformsTo(
                        getCkanValueLabels("OGC API", "http://example.com/spec/ogc-api"))
                .license(getCkanValueLabel("Service License", "http://example.com/license/service"))
                .theme(List.of(
                        getCkanValueLabel("Service Theme 1",
                                "http://example.com/service/theme/1"),
                        getCkanValueLabel("Service Theme 2",
                                "http://example.com/service/theme/2")
                ))
                .build();
    }

    private static CkanValueLabel getCkanValueLabel(String label, String value) {
        return getCkanValueLabel(label, value, null);
    }

    private static CkanValueLabel getCkanValueLabel(String label, String value, Integer count) {
        return CkanValueLabel.builder()
                .displayName(label)
                .name(value)
                .count(count)
                .build();
    }

    private static ValueLabel getValueLabel(String label, String value) {
        return getValueLabel(label, value, null);
    }

    private static ValueLabel getValueLabel(String label, String value, Integer count) {
        return ValueLabel.builder()
                .label(label)
                .value(value)
                .count(count)
                .build();
    }

    private static @NotNull List<String> getCkanTags() {
        return List.of("key-tag");
    }

    private static @NotNull List<CkanValueLabel> getCkanValueLabels(String label, String value) {
        return List.of(getCkanValueLabel(label, value));
    }

    private static @NotNull List<CkanValueLabel> getCkanValueLabels(String label, String value,
            Integer count) {
        return List.of(getCkanValueLabel(label, value, count));
    }

    private static @NotNull List<ValueLabel> getValueLabels(String label, String value) {
        return List.of(getValueLabel(label, value));
    }

    private static @NotNull List<ValueLabel> getValueLabels(String label, String value,
            Integer count) {
        return List.of(getValueLabel(label, value, count));
    }
}

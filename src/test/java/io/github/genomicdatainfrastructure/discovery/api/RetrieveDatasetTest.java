// SPDX-FileCopyrightText: 2024 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.api;

import org.junit.jupiter.api.Test;

import io.github.genomicdatainfrastructure.discovery.BaseTest;
import io.quarkus.test.junit.QuarkusTest;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.startsWith;

@QuarkusTest
class RetrieveDatasetTest extends BaseTest {

    @Test
    void can_anonymously_retrieve_dataset() {
        given()
                .when()
                .get("/api/v1/datasets/e1b3eff9-13eb-48b0-b180-7ecb76b84454")
                .then()
                .statusCode(200)
                .body("helpText.title.text", equalTo("A descriptive title for the dataset."))
                .body("helpText.title.link.label.size()", equalTo(0))
                .body("helpText.title.link.value.size()", equalTo(0))
                .body("helpText.accessRights.text",
                        equalTo("Information that indicates whether the dataset is open or restricted."))
                .body("helpText.inSeries.text", equalTo("Dataset series this dataset belongs to."))
                .body("helpText['distributions.title'].text",
                        equalTo("A descriptive title for the resource."))
                .body("helpText['samples.title'].text",
                        equalTo("A descriptive title for the resource."))
                .body("helpText['analytics.title'].text",
                        equalTo("A descriptive title for the resource."))
                .body("helpText['distributions.format'].text",
                        equalTo("File format. If not provided it will be guessed."))
                .body("helpText['distributions.accessService.title'].text",
                        equalTo("A title for the data service."))
                .body("helpText['inSeries.title'].text",
                        equalTo("A descriptive title for the dataset series."))
                .body("helpText['inSeries.frequency'].text",
                        equalTo("The frequency with which items are added to the dataset series collection."));
    }

    @Test
    void can_retrieve_dataset() {
        given()
                .auth()
                .oauth2(getAccessToken("alice"))
                .when()
                .get("/api/v1/datasets/e1b3eff9-13eb-48b0-b180-7ecb76b84454")
                .then()
                .statusCode(200)
                .body("distributions[0].createdAt", startsWith("2024-01-01T00:00:00"))
                .body("distributions[0].modifiedAt", startsWith("2024-02-02T00:00:00"))
                // gdi_current serves one URL: the field keeps the text of the API before lists
                .body("url", equalTo(
                        "https://covid19initiatives.health-ri.nl/p/Project/27866022694497975"))
                .body("urls", contains(
                        "https://covid19initiatives.health-ri.nl/p/Project/27866022694497975"));
    }

    @Test
    /*
     * A real enhanced_package_show response of dev (HealthDCAT-AP R8 example, harvested with
     * GDI_METADATA_PROFILES="gdi_current healthdcat_r8"): with gdi_current first, CKAN serves one
     * value where R8 allows several, and the R8-only properties next to them.
     */
    void retrieves_dataset_served_by_the_healthdcat_r8_profile() {
        given()
                .when()
                .get("/api/v1/datasets/cross-border-oncology-ehr-cohort-2024")
                .then()
                .statusCode(200)
                .body("title", equalTo("Cross-border oncology EHR cohort 2024"))
                .body("url", equalTo(
                        "https://healthdcat-ap.example.org/datasets/oncology-ehrs-2024"))
                .body("urls", contains(
                        "https://healthdcat-ap.example.org/datasets/oncology-ehrs-2024"))
                .body("dcatType.label", equalTo("Statistical data"))
                .body("dcatTypes.value", contains(
                        "http://publications.europa.eu/resource/authority/dataset-type/STATISTICAL"))
                .body("alternativeTitle", contains("EU Oncology Cohort 2024"))
                .body("hasStructuredData", equalTo(true))
                .body("relatedResource", contains(
                        "https://health.example.org/publications/oncology-cohort-methodology"))
                .body("publishers[0].name", equalTo("Belgian National Cancer Registry"))
                .body("publishers[0].email", equalTo("publisher-contact@example.org"))
                .body("publishers[0].emails", contains("publisher-contact@example.org"))
                .body("publishers[0].url", equalTo(
                        "https://healthdcat-ap.example.org/contacts/publisher"))
                .body("custodian[0].name", equalTo("National Hospital Data Custodian Service"))
                .body("hdabCoordinator[0].name", equalTo("European HDAB Coordination Office"))
                .body("hdabCoordinator[0].urls", contains(
                        "https://healthdcat-ap.example.org/contacts/hdab-coordinator"))
                .body("variables[0].title", equalTo("Oncology EHR cohort variables dictionary"))
                .body("variables[0].tables[0].columns[0].name", equalTo("encounterDate"))
                .body("variables[0].tables[0].columns[0].datatype", equalTo("dateTime"))
                .body("contacts[0].email", equalTo("oncology-dataset-support@example.org"));
    }

    @Test
    void retrieves_dataset_with_structured_in_series() {
        given()
                .when()
                .get("/api/v1/datasets/e1b3eff9-13eb-48b0-b180-7ecb76b84454")
                .then()
                .statusCode(200)
                .body("inSeries[0].id", equalTo("series-parent-1"))
                .body("inSeries[0].identifier", equalTo("series-parent-identifier"))
                .body("inSeries[0].title", equalTo("Parent series dataset"))
                .body("inSeries[0].description", equalTo("The parent series"))
                .body("inSeries[0].applicableLegislation[0].label", equalTo("Data Act"))
                .body("inSeries[0].contacts[0].name", equalTo("Series Desk"))
                .body("inSeries[0].frequency.label", equalTo("Monthly"))
                .body("inSeries[0].spatial[0].label", equalTo("Netherlands"))
                .body("inSeries[0].publishers[0].name", equalTo("Series Publisher"))
                .body("inSeries[0].temporalCoverage[0].start", equalTo("2020-01-01T00:00:00Z"))
                .body("inSeries[0].temporalCoverage[0].end", equalTo("2023-12-31T00:00:00Z"));
    }

    @Test
    void filters_out_null_or_blank_in_series_ids() {
        given()
                .when()
                .get("/api/v1/datasets/dataset-inseries-null-or-blank")
                .then()
                .statusCode(200)
                .body("inSeries.size()", equalTo(1))
                .body("inSeries[0].id", equalTo("series-valid-1"))
                .body("inSeries[0].identifier", equalTo("series-valid-1"))
                .body("inSeries[0].title", equalTo("series-valid-1"));
    }

    @Test
    void falls_back_when_package_show_returns_null_or_empty() {
        given()
                .when()
                .get("/api/v1/datasets/dataset-inseries-missing-series")
                .then()
                .statusCode(200)
                .body("inSeries.size()", equalTo(1))
                .body("inSeries[0].id", equalTo("series-missing-1"))
                .body("inSeries[0].identifier", equalTo("series-missing-1"))
                .body("inSeries[0].title", equalTo("series-missing-1"));
    }

    @Test
    void falls_back_when_package_show_throws_web_application_exception() {
        given()
                .when()
                .get("/api/v1/datasets/dataset-inseries-error-series")
                .then()
                .statusCode(200)
                .body("inSeries.size()", equalTo(1))
                .body("inSeries[0].id", equalTo("series-error-1"))
                .body("inSeries[0].identifier", equalTo("series-error-1"))
                .body("inSeries[0].title", equalTo("series-error-1"));
    }

    @Test
    void retrieves_404_when_not_found() {
        given()
                .auth()
                .oauth2(getAccessToken("alice"))
                .when()
                .get("/api/v1/datasets/dummy")
                .then()
                .statusCode(404)
                .body("title", equalTo("Dataset Not Found"))
                .body("status", equalTo(404))
                .body("detail", equalTo("Dataset dummy not found"));
    }

    @Test
    void retrieves_500_when_not_expected_status_code() {
        given()
                .auth()
                .oauth2(getAccessToken("alice"))
                .when()
                .get("/api/v1/datasets/dataset_with_error")
                .then()
                .statusCode(500)
                .body("title", equalTo("Not expected exception"))
                .body("status", equalTo(500))
                .body("detail", equalTo(
                        "Received: 'Server Error, status code 500' when invoking REST Client method: 'io.github.genomicdatainfrastructure.discovery.remote.ckan.api.CkanQueryApi#packageShow'"
                ));
    }

    @Test
    void can_anonymously_retrieve_dataset_in_format() {
        given()
                .when()
                .get("/api/v1/datasets/e1b3eff9-13eb-48b0-b180-7ecb76b84454.jsonld")
                .then()
                .statusCode(200);
    }

    @Test
    void can_retrieve_dataset_in_format() {
        given()
                .auth()
                .oauth2(getAccessToken("alice"))
                .when()
                .get("/api/v1/datasets/e1b3eff9-13eb-48b0-b180-7ecb76b84454.jsonld")
                .then()
                .statusCode(200);
    }

    @Test
    void retrieves_404_when_not_found_in_format() {
        given()
                .auth()
                .oauth2(getAccessToken("alice"))
                .when()
                .get("/api/v1/datasets/dummy.jsonld")
                .then()
                .statusCode(404)
                .body("title", equalTo("Dataset Not Found"))
                .body("status", equalTo(404))
                .body("detail", equalTo("Dataset dummy not found"));
    }

    @Test
    void retrieves_500_when_not_expected_status_code_in_format() {
        given()
                .auth()
                .oauth2(getAccessToken("alice"))
                .when()
                .get("/api/v1/datasets/dataset_with_error.jsonld")
                .then()
                .statusCode(500)
                .body("title", equalTo("Not expected exception"))
                .body("status", equalTo(500))
                .body("detail", equalTo(
                        "Received: 'Server Error, status code 500' when invoking REST Client method: 'io.github.genomicdatainfrastructure.discovery.remote.ckan.api.CkanQueryApi#retrieveDatasetInFormat'"
                ));
    }

    @Test
    void retrieves_400_when_not_expected_file_format() {
        given()
                .auth()
                .oauth2(getAccessToken("alice"))
                .when()
                .get("/api/v1/datasets/dataset_with_error.dummy")
                .then()
                .statusCode(400)
                .body("title", equalTo("Not expected argument"))
                .body("status", equalTo(400))
                .body("detail", equalTo("Unsupported format: dummy"));
    }
}

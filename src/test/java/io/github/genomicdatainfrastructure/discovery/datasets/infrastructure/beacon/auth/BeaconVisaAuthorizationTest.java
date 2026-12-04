// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth.BeaconVisaAuthorization.ACCEPTED_TERMS_AND_POLICIES;
import static io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth.BeaconVisaAuthorization.RESEARCHER_STATUS;
import static io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth.BeaconVisaAuthorization.isSatisfiedBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BeaconVisaAuthorizationTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final long FUTURE = NOW.plusSeconds(3600).getEpochSecond();
    private static final long PAST = NOW.minusSeconds(1).getEpochSecond();

    private static final Visa RESEARCHER = new Visa("iss", RESEARCHER_STATUS, "so", FUTURE);
    private static final Visa TERMS = new Visa("iss", ACCEPTED_TERMS_AND_POLICIES, "self", FUTURE);

    @Test
    void allowsUserWithBothVisas() {
        assertThat(isSatisfiedBy(List.of(RESEARCHER, TERMS), NOW)).isTrue();
    }

    @Test
    void deniesUserWithoutVisas() {
        assertThat(isSatisfiedBy(List.of(), NOW)).isFalse();
    }

    @Test
    void deniesUserWithoutResearcherStatus() {
        assertThat(isSatisfiedBy(List.of(TERMS), NOW)).isFalse();
    }

    @Test
    void deniesUserWithoutAcceptedTerms() {
        assertThat(isSatisfiedBy(List.of(RESEARCHER), NOW)).isFalse();
    }

    @Test
    void deniesExpiredResearcherStatus() {
        var expired = new Visa("iss", RESEARCHER_STATUS, "so", PAST);

        assertThat(isSatisfiedBy(List.of(expired, TERMS), NOW)).isFalse();
    }

    @Test
    void deniesResearcherStatusExpiringNow() {
        var expiringNow = new Visa("iss", RESEARCHER_STATUS, "so", NOW.getEpochSecond());

        assertThat(isSatisfiedBy(List.of(expiringNow, TERMS), NOW)).isFalse();
    }

    @Test
    void deniesResearcherStatusWithoutExpiry() {
        var noExpiry = new Visa("iss", RESEARCHER_STATUS, "so", null);

        assertThat(isSatisfiedBy(List.of(noExpiry, TERMS), NOW)).isFalse();
    }

    @Test
    void deniesResearcherStatusNotAssertedBySigningOfficial() {
        var byPeer = new Visa("iss", RESEARCHER_STATUS, "peer", FUTURE);

        assertThat(isSatisfiedBy(List.of(byPeer, TERMS), NOW)).isFalse();
    }

    @Test
    void deniesTermsNotAcceptedByUser() {
        var bySo = new Visa("iss", ACCEPTED_TERMS_AND_POLICIES, "so", FUTURE);

        assertThat(isSatisfiedBy(List.of(RESEARCHER, bySo), NOW)).isFalse();
    }

    @Test
    void reportsBadGatewayWhenVisasCannotBeRetrieved() {
        var fetcher = mock(VerifiedVisaFetcher.class);
        when(fetcher.fetch(any(), eq("token"), eq("Bearer lsaai")))
                .thenThrow(new ProcessingException("LS-AAI unreachable"));
        var underTest = new BeaconVisaAuthorization(fetcher);

        assertThatThrownBy(() -> underTest.isAuthorized("token", "Bearer lsaai"))
                .isInstanceOfSatisfying(WebApplicationException.class,
                        exception -> assertThat(exception.getResponse().getStatus())
                                .isEqualTo(502));
    }
}

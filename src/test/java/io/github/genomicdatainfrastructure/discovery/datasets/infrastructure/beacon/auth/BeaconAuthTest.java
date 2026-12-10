// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

import io.github.genomicdatainfrastructure.discovery.remote.keycloak.api.KeycloakQueryApi;
import io.github.genomicdatainfrastructure.discovery.remote.keycloak.model.KeycloakTokenResponse;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BeaconAuthTest {

    private KeycloakQueryApi keycloakQueryApi;
    private BeaconVisaAuthorization visaAuthorization;
    private BeaconAuth underTest;

    @BeforeEach
    void setUp() {
        keycloakQueryApi = mock(KeycloakQueryApi.class);
        visaAuthorization = mock(BeaconVisaAuthorization.class);
        underTest = new BeaconAuth(keycloakQueryApi, "LSAAI", visaAuthorization);
    }

    @Test
    void returnsLsAaiAuthorizationWhenUserHasVisas() {
        linkLsAaiAccount();
        when(visaAuthorization.isAuthorized("token", "Bearer lsaai")).thenReturn(true);

        assertThat(underTest.retrieveAuthorization("token")).isEqualTo("Bearer lsaai");
        assertThat(underTest.hasBeaconAccess("token")).isTrue();
    }

    @Test
    void deniesUserWithoutVisas() {
        linkLsAaiAccount();
        when(visaAuthorization.isAuthorized("token", "Bearer lsaai")).thenReturn(false);

        assertThatThrownBy(() -> underTest.retrieveAuthorization("token"))
                .isInstanceOf(ForbiddenException.class);
        assertThat(underTest.hasBeaconAccess("token")).isFalse();
    }

    @Test
    void skipsVisaCheckWithoutLinkedLsAaiAccount() {
        when(keycloakQueryApi.retriveIdpTokens(any(), any()))
                .thenThrow(new WebApplicationException(400));

        assertThat(underTest.retrieveAuthorization("token")).isNull();
        assertThat(underTest.hasBeaconAccess("token")).isFalse();
        verify(visaAuthorization, never()).isAuthorized(any(), any());
    }

    @Test
    void deniesAnonymousUser() {
        assertThat(underTest.retrieveAuthorization(null)).isNull();
        assertThat(underTest.hasBeaconAccess(null)).isFalse();
    }

    @Test
    void treatsVisaLookupFailureAsNoAccessForFilters() {
        linkLsAaiAccount();
        when(visaAuthorization.isAuthorized("token", "Bearer lsaai"))
                .thenThrow(new WebApplicationException(502));

        assertThat(underTest.hasBeaconAccess("token")).isFalse();
    }

    @Test
    void reportsBadGatewayWhenKeycloakIsUnreachable() {
        when(keycloakQueryApi.retriveIdpTokens(any(), any()))
                .thenThrow(new ProcessingException("Connection refused"));

        assertThatThrownBy(() -> underTest.retrieveAuthorization("token"))
                .isInstanceOfSatisfying(WebApplicationException.class,
                        exception -> assertThat(exception.getResponse().getStatus())
                                .isEqualTo(502));
        assertThat(underTest.hasBeaconAccess("token")).isFalse();
    }

    private void linkLsAaiAccount() {
        when(keycloakQueryApi.retriveIdpTokens("LSAAI", "Bearer token"))
                .thenReturn(KeycloakTokenResponse.builder().accessToken("lsaai").build());
    }
}

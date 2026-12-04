// SPDX-FileCopyrightText: 2024 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

import io.github.genomicdatainfrastructure.discovery.remote.keycloak.api.KeycloakQueryApi;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import lombok.extern.java.Log;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.rest.client.inject.RestClient;

import java.util.Set;
import java.util.logging.Level;

@Log
@ApplicationScoped
public class BeaconAuth {

    private static final String BEACON_ACCESS_TOKEN_INFO = "Skipping beacon search, user is not authorized or the token is invalid.";
    private static final String BEARER_PATTERN = "Bearer %s";
    private static final Set<Integer> SKIP_BEACON_QUERY_STATUS = Set.of(400, 401, 403);

    private static final String MISSING_VISAS = "Beacon access requires active ResearcherStatus and AcceptedTermsAndPolicies visas.";

    private final KeycloakQueryApi keycloakQueryApi;
    private final String beaconIdpAlias;
    private final BeaconVisaAuthorization visaAuthorization;

    public BeaconAuth(
            @RestClient KeycloakQueryApi keycloakQueryApi,
            @ConfigProperty(name = "quarkus.rest-client.keycloak_yaml.beacon_idp_alias") String beaconIdpAlias,
            BeaconVisaAuthorization visaAuthorization
    ) {
        this.keycloakQueryApi = keycloakQueryApi;
        this.beaconIdpAlias = beaconIdpAlias;
        this.visaAuthorization = visaAuthorization;
    }

    /**
     * Returns the {@code Bearer} header to query Beacon with, or {@code null} when the user has no
     * LS-AAI account linked.
     *
     * @throws ForbiddenException      when the user lacks the visas required by
     *                                 {@link BeaconVisaAuthorization}
     * @throws WebApplicationException when Keycloak or LS-AAI fail unexpectedly
     */
    public String retrieveAuthorization(String accessToken) {
        var authorization = retrieveLsAaiAuthorization(accessToken);
        if (authorization != null && !visaAuthorization.isAuthorized(accessToken, authorization)) {
            log.info(MISSING_VISAS);
            throw new ForbiddenException(MISSING_VISAS);
        }
        return authorization;
    }

    /**
     * Whether the user may see Beacon data. Failures to check are treated as no access.
     */
    public boolean hasBeaconAccess(String accessToken) {
        try {
            return retrieveAuthorization(accessToken) != null;
        } catch (WebApplicationException exception) {
            return false;
        }
    }

    private String retrieveLsAaiAuthorization(String accessToken) {
        if (accessToken == null) {
            return null;
        }

        var keycloakAuthorization = BEARER_PATTERN.formatted(accessToken);

        try {
            var response = keycloakQueryApi.retriveIdpTokens(beaconIdpAlias, keycloakAuthorization);
            return BEARER_PATTERN.formatted(response.getAccessToken());
        } catch (WebApplicationException exception) {
            if (SKIP_BEACON_QUERY_STATUS.contains(exception.getResponse().getStatus())) {
                log.log(Level.INFO, BEACON_ACCESS_TOKEN_INFO);
                log.log(Level.WARNING, exception, exception::getMessage);
                return null;
            }
            throw exception;
        } catch (ProcessingException exception) {
            log.log(Level.WARNING, exception, () -> "Could not reach Keycloak broker");
            throw new WebApplicationException("Could not reach Keycloak broker", exception,
                    Response.Status.BAD_GATEWAY);
        }
    }
}

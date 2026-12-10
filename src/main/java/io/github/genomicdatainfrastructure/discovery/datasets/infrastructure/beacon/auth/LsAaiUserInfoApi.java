// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.quarkus.runtime.annotations.RegisterForReflection;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.rest.client.inject.RegisterRestClient;

import java.util.List;

/**
 * LS-AAI userinfo endpoint, which returns the user's GA4GH Passport.
 */
@RegisterRestClient(configKey = "lsaai")
@Path("/userinfo")
public interface LsAaiUserInfoApi {

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    UserInfo retrieveUserInfo(@HeaderParam(HttpHeaders.AUTHORIZATION) String authorization);

    @RegisterForReflection
    @JsonIgnoreProperties(ignoreUnknown = true)
    record UserInfo(@JsonProperty("ga4gh_passport_v1") List<String> passport) {
    }
}

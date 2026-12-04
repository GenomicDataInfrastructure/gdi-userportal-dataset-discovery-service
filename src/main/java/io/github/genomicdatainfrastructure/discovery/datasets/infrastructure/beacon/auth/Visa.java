// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

/**
 * A GA4GH Visa whose issuer is trusted and whose signature has been verified.
 *
 * @param issuer    the {@code iss} claim
 * @param type      the {@code ga4gh_visa_v1.type} claim, e.g. {@code ResearcherStatus}
 * @param by        the {@code ga4gh_visa_v1.by} claim, e.g. {@code so} or {@code self}
 * @param expiresAt the {@code exp} claim in epoch seconds, or {@code null} when absent
 */
public record Visa(String issuer, String type, String by, Long expiresAt) {
}

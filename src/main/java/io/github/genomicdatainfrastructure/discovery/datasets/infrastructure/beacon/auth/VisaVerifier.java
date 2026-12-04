// SPDX-FileCopyrightText: 2026 PNED G.I.E.
//
// SPDX-License-Identifier: Apache-2.0

package io.github.genomicdatainfrastructure.discovery.datasets.infrastructure.beacon.auth;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import lombok.extern.java.Log;
import org.jose4j.jwa.AlgorithmConstraints;
import org.jose4j.jws.AlgorithmIdentifiers;
import org.jose4j.jws.JsonWebSignature;
import org.jose4j.jwt.JwtClaims;
import org.jose4j.jwt.NumericDate;
import org.jose4j.jwt.consumer.JwtConsumerBuilder;
import org.jose4j.jwx.JsonWebStructure;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static org.jose4j.jwa.AlgorithmConstraints.ConstraintType.PERMIT;

/**
 * Keeps the visas that are unexpired, come from a trusted issuer and carry a valid signature.
 * <p>
 * A visa's signature is checked against the JWKS at its {@code jku} header, which must share the
 * origin of its issuer.
 */
@Log
@ApplicationScoped
public class VisaVerifier {

    static final int MAX_VISAS = 100;

    private static final String VISA_CLAIM = "ga4gh_visa_v1";
    private static final String JKU_HEADER = "jku";
    private static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "[::1]",
            "localhost.localdomain");
    private static final AlgorithmConstraints ALGORITHMS = new AlgorithmConstraints(PERMIT,
            AlgorithmIdentifiers.RSA_USING_SHA256,
            AlgorithmIdentifiers.RSA_USING_SHA384,
            AlgorithmIdentifiers.RSA_USING_SHA512,
            AlgorithmIdentifiers.RSA_PSS_USING_SHA256,
            AlgorithmIdentifiers.RSA_PSS_USING_SHA384,
            AlgorithmIdentifiers.RSA_PSS_USING_SHA512,
            AlgorithmIdentifiers.ECDSA_USING_P256_CURVE_AND_SHA256,
            AlgorithmIdentifiers.ECDSA_USING_P384_CURVE_AND_SHA384,
            AlgorithmIdentifiers.ECDSA_USING_P521_CURVE_AND_SHA512);

    private final VisaConfig config;
    private final JwksResolver jwksResolver;
    private final Clock clock;

    @Inject
    public VisaVerifier(VisaConfig config, JwksResolver jwksResolver) {
        this(config, jwksResolver, Clock.systemUTC());
    }

    VisaVerifier(VisaConfig config, JwksResolver jwksResolver, Clock clock) {
        this.config = config;
        this.jwksResolver = jwksResolver;
        this.clock = clock;
    }

    public List<Visa> verify(List<String> visaJwts) {
        var trustedIssuers = config.trustedIssuers()
                .orElseGet(Set::of)
                .stream()
                .map(this::normalizeIssuer)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        return visaJwts.stream()
                .limit(MAX_VISAS)
                .map(jwt -> verify(jwt, trustedIssuers))
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<Visa> verify(String jwt, Set<String> trustedIssuers) {
        try {
            if (!(JsonWebStructure.fromCompactSerialization(
                    jwt) instanceof JsonWebSignature jws)) {
                return Optional.empty();
            }
            var claims = JwtClaims.parse(jws.getUnverifiedPayload());
            if (!(claims.getClaimValue(VISA_CLAIM) instanceof Map<?, ?>)) {
                return Optional.empty();
            }

            var issuer = claims.getIssuer();
            var type = visaField(claims, "type");
            var expiresAt = claims.getExpirationTime();
            if (expiresAt != null && expiresAt.getValue() <= clock.instant().getEpochSecond()) {
                log.fine(() -> "Skipping expired visa %s from %s".formatted(type, issuer));
                return Optional.empty();
            }

            var normalizedIssuer = normalizeIssuer(issuer);
            if (normalizedIssuer == null || !trustedIssuers.contains(normalizedIssuer)) {
                log.warning(() -> "Rejecting visa %s from untrusted issuer %s".formatted(type,
                        issuer));
                return Optional.empty();
            }

            return verifySignature(jwt, jws, issuer, normalizedIssuer)
                    .map(verified -> new Visa(issuer, visaField(verified, "type"),
                            visaField(verified, "by"), expiresAt == null ? null
                                    : expiresAt.getValue()));
        } catch (Exception exception) {
            log.warning(() -> "Rejecting unreadable visa: %s".formatted(exception.getMessage()));
            return Optional.empty();
        }
    }

    private Optional<JwtClaims> verifySignature(String jwt, JsonWebSignature jws, String issuer,
            String normalizedIssuer) {
        var jku = jws.getHeader(JKU_HEADER);
        var jkuUri = jku == null ? null : parseAllowedUri(jku);
        if (jkuUri == null || jkuUri.getRawUserInfo() != null || jkuUri.getRawFragment() != null) {
            log.warning(() -> "Rejecting visa from %s: missing or unsafe jku".formatted(issuer));
            return Optional.empty();
        }
        if (!origin(jkuUri).equals(origin(URI.create(normalizedIssuer)))) {
            log.warning(() -> "Rejecting visa from %s: jku origin %s does not match issuer"
                    .formatted(issuer, origin(jkuUri)));
            return Optional.empty();
        }

        var consumer = new JwtConsumerBuilder()
                .setVerificationKeyResolver(jwksResolver.resolve(jku))
                .setJwsAlgorithmConstraints(ALGORITHMS)
                .setExpectedIssuer(issuer)
                .setSkipDefaultAudienceValidation()
                .setEvaluationTime(NumericDate.fromMilliseconds(clock.millis()))
                .build();
        try {
            return Optional.of(consumer.processToClaims(jwt));
        } catch (Exception exception) {
            log.warning(() -> "Rejecting visa from %s: signature verification failed: %s"
                    .formatted(issuer, exception.getMessage()));
            return Optional.empty();
        }
    }

    /**
     * Returns the issuer as {@code origin + path} without trailing slashes, or {@code null} when it
     * is not a valid HTTPS URL.
     */
    String normalizeIssuer(String issuer) {
        if (issuer == null || issuer.isBlank()) {
            return null;
        }
        var uri = parseAllowedUri(issuer.trim());
        if (uri == null || uri.getRawUserInfo() != null || uri.getRawQuery() != null
                || uri.getRawFragment() != null) {
            return null;
        }
        var path = Objects.requireNonNullElse(uri.getRawPath(), "").replaceAll("/+$", "");
        return origin(uri) + path;
    }

    private URI parseAllowedUri(String value) {
        try {
            var uri = new URI(value);
            if (!uri.isAbsolute() || uri.getHost() == null) {
                return null;
            }
            var scheme = uri.getScheme().toLowerCase(Locale.ROOT);
            var isAllowedLocalhost = "http".equals(scheme)
                    && config.allowLocalhostHttp()
                    && LOCAL_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT));
            return "https".equals(scheme) || isAllowedLocalhost ? uri : null;
        } catch (URISyntaxException exception) {
            return null;
        }
    }

    private static String origin(URI uri) {
        var scheme = uri.getScheme().toLowerCase(Locale.ROOT);
        var port = uri.getPort();
        var isDefaultPort = port == -1
                || ("https".equals(scheme) && port == 443)
                || ("http".equals(scheme) && port == 80);
        return scheme + "://" + uri.getHost().toLowerCase(Locale.ROOT)
                + (isDefaultPort ? "" : ":" + port);
    }

    private static String visaField(JwtClaims claims, String field) {
        return claims.getClaimValue(VISA_CLAIM) instanceof Map<?, ?> visa
                && visa.get(field) instanceof String value ? value : null;
    }
}

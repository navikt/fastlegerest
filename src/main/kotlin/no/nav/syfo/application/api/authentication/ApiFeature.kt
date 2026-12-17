package no.nav.syfo.application.api.authentication

import com.auth0.jwk.JwkProviderBuilder
import io.ktor.client.plugins.*
import io.ktor.http.*
import io.ktor.serialization.jackson.*
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.metrics.micrometer.*
import io.ktor.server.plugins.callid.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.micrometer.core.instrument.distribution.DistributionStatisticConfig
import net.logstash.logback.argument.StructuredArguments
import no.nav.syfo.application.api.ForbiddenAPIConsumer
import no.nav.syfo.application.metric.METRICS_REGISTRY
import no.nav.syfo.fastlege.exception.*
import no.nav.syfo.util.*
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.net.URI
import java.time.Duration
import java.util.*
import java.util.concurrent.CancellationException
import java.util.concurrent.TimeUnit

private val log: Logger = LoggerFactory.getLogger("no.nav.syfo.application.api.authentication")

fun Application.installJwtAuthentication(jwtIssuerList: List<JwtIssuer>) {
    install(Authentication) {
        jwtIssuerList.forEach { jwtIssuer ->
            configureJwt(
                jwtIssuer = jwtIssuer,
            )
        }
    }
}

fun AuthenticationConfig.configureJwt(jwtIssuer: JwtIssuer) {
    val jwkProvider =
        JwkProviderBuilder(URI(jwtIssuer.wellKnown.jwks_uri).toURL())
            .cached(10, 24, TimeUnit.HOURS)
            .rateLimited(10, 1, TimeUnit.MINUTES)
            .build()
    jwt(name = jwtIssuer.jwtIssuerType.name) {
        verifier(jwkProvider, jwtIssuer.wellKnown.issuer)
        validate { credential ->
            if (hasExpectedAudience(credential, jwtIssuer.acceptedAudienceList)) {
                JWTPrincipal(credential.payload)
            } else {
                log.warn(
                    "Auth: Unexpected audience for jwt {}, {}, {}",
                    StructuredArguments.keyValue("issuer", credential.payload.issuer),
                    StructuredArguments.keyValue("credential audience", credential.payload.audience),
                    StructuredArguments.keyValue("expected audience", jwtIssuer.acceptedAudienceList),
                )
                null
            }
        }
    }
}

fun hasExpectedAudience(
    credentials: JWTCredential,
    expectedAudience: List<String>
): Boolean {
    return expectedAudience.any { credentials.payload.audience.contains(it) }
}

fun Application.installMetrics() {
    install(MicrometerMetrics) {
        registry = METRICS_REGISTRY
        distributionStatisticConfig =
            DistributionStatisticConfig.Builder()
                .percentilesHistogram(true)
                .maximumExpectedValue(Duration.ofSeconds(20).toNanos().toDouble())
                .build()
    }
}

fun Application.installCallId() {
    install(CallId) {
        retrieve { it.request.headers[NAV_CALL_ID_HEADER] }
        generate { UUID.randomUUID().toString() }
        verify { callId: String -> callId.isNotEmpty() }
        header(NAV_CALL_ID_HEADER)
    }
}

fun Application.installContentNegotiation() {
    install(ContentNegotiation) {
        jackson { configure() }
    }
}

fun Application.installStatusPages() {
    install(StatusPages) {
        // Client disconnected before the response was sent; rethrow so cancellation propagates
        exception<CancellationException> { call, cause ->
            call.application.log.debug("Request cancelled: ${cause.message}")
            throw cause
        }
        exception<Throwable> { call, cause ->
            val callId = call.getCallId()
            val consumerId = call.getConsumerId()
            val logExceptionMessage = "Caught exception, callId=$callId, consumerClientId=$consumerId"
            val log = call.application.log
            when (cause) {
                is HarIkkeTilgang -> {
                    log.warn(logExceptionMessage, cause)
                }
                is FastlegeIkkeFunnet, is FastlegevikarIkkeFunnet -> {
                    log.info(logExceptionMessage, cause)
                }
                else -> {
                    log.error(logExceptionMessage, cause)
                }
            }

            var isUnexpectedException = false

            val responseStatus: HttpStatusCode =
                when (cause) {
                    is ResponseException -> {
                        cause.response.status
                    }
                    is IllegalArgumentException -> {
                        HttpStatusCode.BadRequest
                    }
                    is FastlegeIkkeFunnet, is FastlegevikarIkkeFunnet -> {
                        HttpStatusCode.NotFound
                    }
                    is HarIkkeTilgang -> {
                        HttpStatusCode.Forbidden
                    }
                    is ForbiddenAPIConsumer -> {
                        HttpStatusCode.Forbidden
                    }
                    else -> {
                        isUnexpectedException = true
                        HttpStatusCode.InternalServerError
                    }
                }
            val message =
                if (isUnexpectedException) {
                    "The server reported an unexpected error and cannot complete the request."
                } else {
                    cause.message ?: "Unknown error"
                }
            call.respond(responseStatus, message)
        }
    }
}

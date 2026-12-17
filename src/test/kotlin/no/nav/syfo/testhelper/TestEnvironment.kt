package no.nav.syfo.testhelper

import no.nav.syfo.application.*
import no.nav.syfo.application.cache.ValkeyConfig
import no.nav.syfo.client.ClientEnvironment
import no.nav.syfo.client.ClientsEnvironment
import no.nav.syfo.client.azuread.AzureEnvironment
import no.nav.syfo.fastlege.api.system.access.PreAuthorizedClient
import no.nav.syfo.util.configuredJacksonMapper
import java.net.ServerSocket
import java.net.URI

fun testEnvironment(
    azureTokenEndpoint: String = "azureTokenEndpoint",
    pdlUrl: String = "pdl",
    istilgangskontrollUrl: String = "tilgangskontroll",
) = Environment(
    azure =
        AzureEnvironment(
            appClientId = "appClientId",
            appClientSecret = "appClientSecret",
            appPreAuthorizedApps = configuredJacksonMapper().writeValueAsString(testAzureAppPreAuthorizedApps),
            openidConfigTokenEndpoint = azureTokenEndpoint,
            appWellKnownUrl = "appWellKnownUrl",
        ),
    clients =
        ClientsEnvironment(
            pdl =
                ClientEnvironment(
                    clientId = "dev-fss.pdl.pdl-api",
                    baseUrl = pdlUrl,
                ),
            istilgangskontroll =
                ClientEnvironment(
                    clientId = "dev-gcp.teamsykefravr.istilgangskontroll",
                    baseUrl = istilgangskontrollUrl,
                )
        ),
    valkeyConfig =
        ValkeyConfig(
            valkeyUri = URI("http://localhost:6379"),
            valkeyDB = 0,
            valkeyUsername = "valkeyUser",
            valkeyPassword = "valkeyPassword",
            ssl = false,
        ),
    fastlegeUrl = "hhtp://fastlege",
    adresseregisterUrl = "http:/adressereg",
    nhnUsername = "nhnUser",
    nhnPassword = "nhnPw",
)

fun testAppState() =
    ApplicationState(
        alive = true,
        ready = true,
    )

fun getRandomPort() =
    ServerSocket(0).use {
        it.localPort
    }

const val TEST_ISDIALOGMELDING_CLIENT_ID = "isdialogmelding-client-id"
const val TEST_SYFOMODIAPERSON_CLIENT_ID = "syfomodiaperson-client-id"

val testAzureAppPreAuthorizedApps =
    listOf(
        PreAuthorizedClient(
            name = "dev-gcp:teamsykefravr:isdialogmelding",
            clientId = TEST_ISDIALOGMELDING_CLIENT_ID,
        ),
        PreAuthorizedClient(
            name = "dev-fss:teamsykefravr:syfomodiaperson",
            clientId = TEST_SYFOMODIAPERSON_CLIENT_ID,
        ),
    )

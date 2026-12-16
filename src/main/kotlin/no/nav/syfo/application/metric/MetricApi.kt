package no.nav.syfo.application.metric
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

const val POD_METRICS_PATH = "/internal/metrics"

fun Routing.registerMetricApi() {
    get(POD_METRICS_PATH) {
        call.respondText(METRICS_REGISTRY.scrape())
    }
}

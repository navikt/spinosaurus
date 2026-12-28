package no.nav.hag.spinosaurus

import io.ktor.server.engine.addShutdownHook
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import no.nav.hag.spinosaurus.api.inntektsmeldingModule
import no.nav.hag.spinosaurus.api.nais
import no.nav.helsearbeidsgiver.utils.log.logger
import no.nav.helsearbeidsgiver.utils.log.sikkerLogger

private val logger = "spinosaurus-main".logger()
private val sikkerlogger = sikkerLogger()

fun main() {
    val components = AppComponents()

    components.migrateDatabase()
    components.startBakgrunnsjobber()
    components.startConsumers()

    val server =
        embeddedServer(
            factory = Netty,
            port = 8080,
            module = {
                nais(components.health)
                inntektsmeldingModule(components.inntektsmeldingService)
            },
        ).also {
            it.addShutdownHook {
                components.stopBakgrunnsjobber()
                components.stopConsumers()
            }
        }.start(wait = false)

    Thread.currentThread().setUncaughtExceptionHandler { thread, err ->
        "Uncaught exception in thread ${thread.name}: ${err.message}".also {
            logger.error(it)
            sikkerlogger.error(it, err)
        }
    }

    Runtime.getRuntime().addShutdownHook(
        Thread {
            logger.info("Fikk shutdown-signal, avslutter...")
            server.stop(1000, 1000)
            logger.info("Avsluttet OK")
        },
    )
}

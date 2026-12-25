package no.nav.hag.spinosaurus

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import no.nav.hag.spinosaurus.client.AuthClient
import no.nav.hag.spinosaurus.client.LeaderElectionClient
import no.nav.hag.spinosaurus.client.Norg2Client
import no.nav.hag.spinosaurus.client.createHttpClient
import no.nav.hag.spinosaurus.consumer.InntektsmeldingConsumer
import no.nav.hag.spinosaurus.consumer.KubernetesProbeManager
import no.nav.hag.spinosaurus.consumer.UtsattOppgaveConsumer
import no.nav.hag.spinosaurus.consumer.commonAivenProps
import no.nav.hag.spinosaurus.consumer.inntektsmeldingAivenProps
import no.nav.hag.spinosaurus.consumer.utsattOppgaveAivenProps
import no.nav.hag.spinosaurus.producer.InntektsmeldingAivenProducer
import no.nav.hag.spinosaurus.recurring.FeiletUtsattOppgaveMeldingProsessor
import no.nav.hag.spinosaurus.recurring.UtgaattOppgaveJobb
import no.nav.hag.spinosaurus.repository.InntektsmeldingRepository
import no.nav.hag.spinosaurus.repository.UtsattOppgaveRepository
import no.nav.hag.spinosaurus.service.BehandlendeEnhetService
import no.nav.hag.spinosaurus.service.InntektsmeldingService
import no.nav.hag.spinosaurus.service.UtsattOppgaveService
import no.nav.hag.spinosaurus.service.oppgave.GosysOppgaveService
import no.nav.hag.utils.bakgrunnsjobb.BakgrunnsjobbService
import no.nav.hag.utils.bakgrunnsjobb.PostgresBakgrunnsjobbRepository
import no.nav.helsearbeidsgiver.oppgave.OppgaveClient
import no.nav.helsearbeidsgiver.pdl.Behandlingsgrunnlag
import no.nav.helsearbeidsgiver.pdl.PdlClient
import no.nav.helsearbeidsgiver.utils.cache.LocalCache
import no.nav.helsearbeidsgiver.utils.log.logger
import org.flywaydb.core.Flyway
import javax.sql.DataSource
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

class AppComponents {
    private val logger = logger()

    private val dataSource = createDataSource()
    private val clients = Clients()

    val inntektsmeldingService = createInntektsmeldingService(dataSource)
    private val utsattOppgaveService =
        createUtsattOppgaveService(
            dataSource,
            clients.pdl,
            clients.norg2,
            clients.oppgave,
            inntektsmeldingService,
        )
    private val inntektsmeldingConsumer =
        createInntektsmeldingConsumer(
            clients.pdl,
            inntektsmeldingService,
            utsattOppgaveService,
        )
    private val bakgrunnsjobbRepository = PostgresBakgrunnsjobbRepository(dataSource)
    private val bakgrunnsjobbService =
        BakgrunnsjobbService(
            bakgrunnsjobbRepository,
            leaderConfig = { clients.leaderElectionClient.isLeader() },
            vedEndeligFeil = { Metrikk.tellFeiletJobb() },
        ).also {
            it.registrer(
                FeiletUtsattOppgaveMeldingProsessor(utsattOppgaveService),
            )
        }
    private val utsattOppgaveConsumer =
        UtsattOppgaveConsumer(
            utsattOppgaveAivenProps(),
            Env.Kafka.topicUtsattOppgave,
            bakgrunnsjobbRepository,
            utsattOppgaveService,
        )
    private val utgaattOppgaveJobb =
        UtgaattOppgaveJobb(
            utsattOppgaveService,
        ) { clients.leaderElectionClient.isLeader() }

    fun migrateDatabase() {
        logger.info("Starter databasemigrering.")

        Flyway
            .configure()
            .baselineOnMigrate(true)
            .dataSource(dataSource)
            .load()
            .migrate()

        logger.info("Databasemigrering slutt.")
    }

    fun startConsumers() {
        logger.info("Starter lytting for UtsattOppgave hendelser...")
        thread(start = true) {
            utsattOppgaveConsumer.start()
        }

        logger.info("Starter lytting for mottak fra simba...")
        logger.info("InntektsmeldingConsumer = $inntektsmeldingConsumer")
        thread(start = true) {
            logger.info("Starter inntektsmeldingConsumer-tråd")
            inntektsmeldingConsumer.start()
        }

        logger.info("Registrerer helsesjekker for kafka konsumentene...")
        listOf(utsattOppgaveConsumer, inntektsmeldingConsumer).forEach {
            logger.info("Registrerer helsesjekker for ${it.javaClass}")
            KubernetesProbeManager.registerLivenessComponent(it)
            KubernetesProbeManager.registerReadynessComponent(it)
        }
    }

    fun stopConsumers() {
        utsattOppgaveConsumer.stop()
        inntektsmeldingConsumer.stop()
    }

    fun startBakgrunnsjobber() {
        utgaattOppgaveJobb.startAsync(true)
        bakgrunnsjobbService.startAsync(true)
    }

    fun stopBakgrunnsjobber() {
        utgaattOppgaveJobb.stop()

        // Et forsøk på at bakgrunnsjobber skal kunne ferdigstilles OK, før stopp. Ingen garantier.
        bakgrunnsjobbService.stop()

        60.seconds.inWholeMilliseconds.also {
            logger.info("Venter $it ms på at bakgrunnsjobbService stoppes!")
            Thread.sleep(it)
        }
    }
}

private fun createDataSource(): HikariDataSource =
    HikariDataSource(
        HikariConfig().apply {
            jdbcUrl = Env.Database.url
            username = Env.Database.username
            password = Env.Database.password
            minimumIdle = 1
            maximumPoolSize = 5
            maxLifetime = 30001
            connectionTimeout = 2000
            idleTimeout = 10001
            driverClassName = "org.postgresql.Driver"
        },
    )

private class Clients {
    private val httpClient = createHttpClient()

    private val authClient =
        AuthClient(
            tokenEndpoint = Env.Client.naisTokenEndpoint,
            httpClient = httpClient,
        )

    val norg2 =
        Norg2Client(
            url = Env.Client.urlNorg2,
            httpClient = httpClient,
        )

    val oppgave =
        OppgaveClient(
            url = Env.Client.urlOppgave,
            getToken = { authClient.hentAzureToken(Env.Client.scopeOppgave) },
        )

    val pdl =
        PdlClient(
            url = Env.Client.urlPdl,
            behandlingsgrunnlag = Behandlingsgrunnlag.SYKEPENGER,
            cacheConfig = LocalCache.Config(1.days, 30_000),
            getAccessToken = { authClient.hentAzureToken(Env.Client.scopePdl) },
        )

    val leaderElectionClient =
        LeaderElectionClient(
            url = Env.Client.urlElector,
            httpClient = httpClient,
        )
}

private fun createInntektsmeldingService(dataSource: DataSource): InntektsmeldingService {
    val repository = InntektsmeldingRepository(dataSource)
    return InntektsmeldingService(repository)
}

private fun createUtsattOppgaveService(
    dataSource: DataSource,
    pdlClient: PdlClient,
    norg2Client: Norg2Client,
    oppgaveClient: OppgaveClient,
    inntektsmeldingService: InntektsmeldingService,
): UtsattOppgaveService {
    val utsattOppgaveRepository = UtsattOppgaveRepository(dataSource)
    val behandlendeEnhetService = BehandlendeEnhetService(pdlClient, norg2Client)
    val gosysOppgaveService = GosysOppgaveService(oppgaveClient)
    return UtsattOppgaveService(
        utsattOppgaveRepository,
        behandlendeEnhetService,
        gosysOppgaveService,
        inntektsmeldingService,
    )
}

private fun createInntektsmeldingConsumer(
    pdlClient: PdlClient,
    inntektsmeldingService: InntektsmeldingService,
    utsattOppgaveService: UtsattOppgaveService,
): InntektsmeldingConsumer {
    val aivenProducer = InntektsmeldingAivenProducer(commonAivenProps())

    return InntektsmeldingConsumer(
        inntektsmeldingAivenProps(),
        Env.Kafka.topicInntektsmelding,
        pdlClient,
        inntektsmeldingService,
        utsattOppgaveService,
        aivenProducer,
    )
}

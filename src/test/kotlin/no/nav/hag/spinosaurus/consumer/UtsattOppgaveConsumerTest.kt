package no.nav.hag.spinosaurus.consumer

import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import no.nav.hag.spinosaurus.repository.DokumentType
import no.nav.hag.spinosaurus.repository.Oppdateringstype
import no.nav.hag.spinosaurus.repository.UtsattOppgaveDTO
import no.nav.hag.spinosaurus.service.UtsattOppgaveService
import no.nav.hag.utils.bakgrunnsjobb.BakgrunnsjobbRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.LocalDateTime
import java.util.UUID

class UtsattOppgaveConsumerTest {
    val bakgrunnsjobbRepo = mockk<BakgrunnsjobbRepository>(relaxed = true)
    val utsattOppgaveService = mockk<UtsattOppgaveService>(relaxed = true)
    val consumer =
        UtsattOppgaveConsumer(
            kafkaConsumerTestProps(),
            "topic",
            bakgrunnsjobbRepo,
            utsattOppgaveService,
        )

    val utsattOppgaveDto =
        UtsattOppgaveDTO(
            dokumentId = UUID.randomUUID(),
            dokumentType = DokumentType.Inntektsmelding,
            oppdateringstype = Oppdateringstype.Opprett,
            timeout = LocalDateTime.now(),
        )
    val raw = "raw"

    @BeforeEach
    fun setup() {
        clearAllMocks()
    }

    @Test
    fun `Skal behandle UtsattOppgave`() {
        consumer.behandle(utsattOppgaveDto, raw)
        verify(exactly = 1) {
            utsattOppgaveService.behandleUtsattOppgave(
                inntektsmeldingId = utsattOppgaveDto.dokumentId,
                oppdateringstype = utsattOppgaveDto.oppdateringstype,
                timeout = utsattOppgaveDto.timeout,
            )
        }
    }

    @Test
    fun `Skal opprette bakgrunnsjobb dersom behandling feiler`() {
        every {
            utsattOppgaveService.behandleUtsattOppgave(any(), any(), any())
        } throws RuntimeException("Feil!")
        consumer.behandle(utsattOppgaveDto, raw)
        verify(exactly = 1) { bakgrunnsjobbRepo.save(any()) }
    }

    @Test
    fun `Helsesjekk - isready - skal gi feilmelding før oppstart`() {
        assertThrows<IllegalStateException> {
            runBlocking {
                consumer.runReadynessCheck()
            }
        }
    }

    @Test
    fun `Helsesjekk - isready - skal ikke gi feilmelding etter oppstart`() {
        consumer.setIsReady(true)
        runBlocking {
            consumer.runReadynessCheck()
        }
    }

    @Test
    fun `Helsesjekk - liveness - skal gi feilmelding når feil oppstår`() {
        consumer.setHasError(true)
        assertThrows<IllegalStateException> {
            runBlocking {
                consumer.runLivenessCheck()
            }
        }
    }

    @Test
    fun `Helsesjekk - liveness - skal ikke gi feilmelding når alt virker`() {
        consumer.setHasError(false)
        runBlocking {
            consumer.runLivenessCheck()
        }
    }
}

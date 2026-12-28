package no.nav.hag.spinosaurus.consumer

import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifySequence
import no.nav.hag.spinosaurus.repository.DokumentType
import no.nav.hag.spinosaurus.repository.Oppdateringstype
import no.nav.hag.spinosaurus.repository.UtsattOppgaveDTO
import no.nav.hag.spinosaurus.service.UtsattOppgaveService
import no.nav.hag.utils.bakgrunnsjobb.BakgrunnsjobbRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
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

        verifySequence {
            utsattOppgaveService.behandleUtsattOppgave(
                inntektsmeldingId = utsattOppgaveDto.dokumentId,
                oppdateringstype = utsattOppgaveDto.oppdateringstype,
                timeout = utsattOppgaveDto.timeout,
            )
        }
        verify(exactly = 0) {
            bakgrunnsjobbRepo.save(any())
        }
    }

    @Test
    fun `Skal opprette bakgrunnsjobb dersom behandling feiler`() {
        every {
            utsattOppgaveService.behandleUtsattOppgave(any(), any(), any())
        } throws NullPointerException()

        consumer.behandle(utsattOppgaveDto, raw)

        verifySequence {
            utsattOppgaveService.behandleUtsattOppgave(any(), any(), any())
            bakgrunnsjobbRepo.save(any())
        }
    }

    @Test
    fun `Helsesjekk 'isReady' skal gi 'false' før oppstart`() {
        consumer.isReady.shouldBeFalse()
    }

    @Test
    fun `Helsesjekk 'isAlive' skal gi 'true' før oppstart`() {
        consumer.isAlive.shouldBeTrue()
    }
}

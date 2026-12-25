package no.nav.hag.spinosaurus.service

import io.kotest.assertions.throwables.shouldThrowExactly
import io.kotest.core.spec.style.FunSpec
import io.kotest.datatest.withData
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifySequence
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.spyk
import io.mockk.verify
import io.mockk.verifySequence
import no.nav.hag.spinosaurus.domain.BehandlingsKategori
import no.nav.hag.spinosaurus.domain.GosysOppgaveResultat
import no.nav.hag.spinosaurus.mockAktoerId
import no.nav.hag.spinosaurus.mockInntektsmeldingSpino
import no.nav.hag.spinosaurus.mockUtsattOppgave
import no.nav.hag.spinosaurus.randomFourDigitNumber
import no.nav.hag.spinosaurus.repository.Oppdateringstype
import no.nav.hag.spinosaurus.repository.Tilstand
import no.nav.hag.spinosaurus.repository.UtsattOppgaveRepository
import no.nav.hag.spinosaurus.service.oppgave.GosysOppgaveService
import no.nav.helsearbeidsgiver.utils.test.wrapper.genererGyldig
import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import java.time.LocalDateTime
import java.util.UUID

class UtsattOppgaveServiceTest :
    FunSpec({
        val utsattOppgaveRepo = mockk<UtsattOppgaveRepository>()
        val gosysOppgaveService = mockk<GosysOppgaveService>()
        val behandlendeEnhetService = mockk<BehandlendeEnhetService>()
        val inntektsmeldingService = mockk<InntektsmeldingService>()
        val utsattOppgaveService =
            spyk(
                UtsattOppgaveService(
                    utsattOppgaveRepo = utsattOppgaveRepo,
                    behandlendeEnhetService = behandlendeEnhetService,
                    gosysOppgaveService = gosysOppgaveService,
                    inntektsmeldingService = inntektsmeldingService,
                ),
            )

        beforeTest {
            clearAllMocks()
        }

        context(UtsattOppgaveService::opprett.name) {

            test("oppretter oppgave med utsatt timeout når inntektsmelding sendes til Spleis") {
                val oppgave = mockUtsattOppgave()
                val fnr = Fnr.genererGyldig()
                val aktoerId = mockAktoerId()

                every { utsattOppgaveRepo.opprett(any(), any(), fnr, any(), any()) } just Runs

                utsattOppgaveService.opprett(
                    inntektsmeldingId = oppgave.inntektsmeldingId,
                    journalpostId = oppgave.journalpostId,
                    fnr = fnr,
                    aktoerId = aktoerId,
                    skalSendesTilSpleis = true,
                )

                verifySequence {
                    utsattOppgaveRepo.opprett(
                        inntektsmeldingId = oppgave.inntektsmeldingId,
                        journalpostId = oppgave.journalpostId,
                        fnr = fnr,
                        aktoerId = aktoerId,
                        timeout =
                            match {
                                it.minusHours(OPPRETT_OPPGAVE_FORSINKELSE).isWithinOneMinuteOfNow()
                            },
                    )
                }
            }

            test("oppretter oppgave med umiddelbar timeout når inntektsmelding _ikke_ sendes til Spleis") {
                val oppgave = mockUtsattOppgave()
                val fnr = Fnr.genererGyldig()
                val aktoerId = mockAktoerId()

                every { utsattOppgaveRepo.opprett(any(), any(), fnr, any(), any()) } just Runs

                utsattOppgaveService.opprett(
                    inntektsmeldingId = oppgave.inntektsmeldingId,
                    journalpostId = oppgave.journalpostId,
                    fnr = fnr,
                    aktoerId = aktoerId,
                    skalSendesTilSpleis = false,
                )

                verifySequence {
                    utsattOppgaveRepo.opprett(
                        inntektsmeldingId = oppgave.inntektsmeldingId,
                        journalpostId = oppgave.journalpostId,
                        fnr = fnr,
                        aktoerId = aktoerId,
                        timeout =
                            match {
                                it.isWithinOneMinuteOfNow()
                            },
                    )
                }
            }
        }

        context(UtsattOppgaveService::hentUtgaatteOppgaver.name) {
            test("henter utsatte oppgaver") {
                val utsattOppgave = mockUtsattOppgave()

                every { utsattOppgaveRepo.hentUtgaatteOppgaver() } returns listOf(utsattOppgave)

                val utgaatteOppgaver = utsattOppgaveService.hentUtgaatteOppgaver()
                utgaatteOppgaver shouldContainExactly listOf(utsattOppgave)

                verifySequence {
                    utsattOppgaveRepo.hentUtgaatteOppgaver()
                }
            }

            test("tåler tom liste") {
                every { utsattOppgaveRepo.hentUtgaatteOppgaver() } returns emptyList()

                val utgaatteOppgaver = utsattOppgaveService.hentUtgaatteOppgaver()
                utgaatteOppgaver.shouldBeEmpty()

                verifySequence {
                    utsattOppgaveRepo.hentUtgaatteOppgaver()
                }
            }
        }

        context(UtsattOppgaveService::behandleUtsattOppgave.name) {

            test("tåler oppdatering på ukjent oppgave") {
                val inntektsmeldingId = UUID.randomUUID()

                every { utsattOppgaveRepo.hentOppgave(any()) } returns null

                utsattOppgaveService.behandleUtsattOppgave(
                    inntektsmeldingId = inntektsmeldingId,
                    oppdateringstype = Oppdateringstype.Opprett,
                    timeout = null,
                )

                verifySequence {
                    utsattOppgaveService.behandleUtsattOppgave(inntektsmeldingId, Oppdateringstype.Opprett, null)
                    utsattOppgaveRepo.hentOppgave(inntektsmeldingId)
                }
                verify(exactly = 0) {
                    utsattOppgaveService.behandle(any(), any())
                }
            }

            context("behandler oppgave med oppdatering 'opprett' eller 'opprett-speil-relatert'") {
                withData(
                    nameFn = { "'${it.first}' oppgave med handling '${it.second}'" },
                    Tilstand.Utsatt to Oppdateringstype.Opprett,
                    Tilstand.Utsatt to Oppdateringstype.OpprettSpeilRelatert,
                    Tilstand.Forkastet to Oppdateringstype.Opprett,
                    Tilstand.Forkastet to Oppdateringstype.OpprettSpeilRelatert,
                ) { (tilstand, oppdateringstype) ->
                    val oppgave = mockUtsattOppgave().copy(tilstand = tilstand)
                    val gjelderSpeil = oppdateringstype == Oppdateringstype.OpprettSpeilRelatert

                    every { utsattOppgaveRepo.hentOppgave(any()) } returns oppgave
                    every { utsattOppgaveService.behandle(any(), any()) } just Runs

                    utsattOppgaveService.behandleUtsattOppgave(
                        inntektsmeldingId = oppgave.inntektsmeldingId,
                        oppdateringstype = oppdateringstype,
                        timeout = null,
                    )

                    verifySequence {
                        utsattOppgaveService.behandleUtsattOppgave(oppgave.inntektsmeldingId, oppdateringstype, null)
                        utsattOppgaveRepo.hentOppgave(oppgave.inntektsmeldingId)
                        utsattOppgaveService.behandle(
                            oppgave,
                            if (gjelderSpeil) Handling.OpprettGosysGjelderSpeil else Handling.OpprettGosys,
                        )
                    }
                }

                test("behandler utsatt oppgave med ny timeout ved oppdatering 'utsett'") {
                    val utsattOppgave = mockUtsattOppgave()
                    val nyTimeout = LocalDateTime.now().plusDays(7)

                    every { utsattOppgaveRepo.hentOppgave(utsattOppgave.inntektsmeldingId) } returns utsattOppgave
                    every { utsattOppgaveService.behandle(any(), any()) } just Runs

                    utsattOppgaveService.behandleUtsattOppgave(
                        inntektsmeldingId = utsattOppgave.inntektsmeldingId,
                        oppdateringstype = Oppdateringstype.Utsett,
                        timeout = nyTimeout,
                    )

                    verifySequence {
                        utsattOppgaveService.behandleUtsattOppgave(utsattOppgave.inntektsmeldingId, Oppdateringstype.Utsett, nyTimeout)
                        utsattOppgaveRepo.hentOppgave(utsattOppgave.inntektsmeldingId)
                        utsattOppgaveService.behandle(utsattOppgave, Handling.Utsett(nyTimeout))
                    }
                }
            }

            test("behandler utsatt oppgave ved oppdatering 'ferdigbehandlet'") {
                val utsattOppgave = mockUtsattOppgave()

                every { utsattOppgaveRepo.hentOppgave(utsattOppgave.inntektsmeldingId) } returns utsattOppgave
                every { utsattOppgaveService.behandle(any(), any()) } just Runs

                utsattOppgaveService.behandleUtsattOppgave(
                    inntektsmeldingId = utsattOppgave.inntektsmeldingId,
                    oppdateringstype = Oppdateringstype.Ferdigbehandlet,
                    timeout = null,
                )

                verifySequence {
                    utsattOppgaveService.behandleUtsattOppgave(utsattOppgave.inntektsmeldingId, Oppdateringstype.Ferdigbehandlet, null)
                    utsattOppgaveRepo.hentOppgave(utsattOppgave.inntektsmeldingId)
                    utsattOppgaveService.behandle(utsattOppgave, Handling.Forkast)
                }
            }

            withData(
                nameFn = { "ignorerer oppdatering på opprettede oppgaver ('$it')" },
                Tilstand.Opprettet,
                Tilstand.OpprettetTimeout,
            ) { tilstand ->
                withData(
                    Oppdateringstype.entries,
                ) { ugyldigOppdateringstype ->
                    val oppgave = mockUtsattOppgave().copy(tilstand = tilstand)

                    every { utsattOppgaveRepo.hentOppgave(oppgave.inntektsmeldingId) } returns oppgave
                    every { utsattOppgaveService.behandle(any(), any()) } just Runs

                    utsattOppgaveService.behandleUtsattOppgave(
                        inntektsmeldingId = oppgave.inntektsmeldingId,
                        oppdateringstype = ugyldigOppdateringstype,
                        timeout = null,
                    )

                    verifySequence {
                        utsattOppgaveService.behandleUtsattOppgave(oppgave.inntektsmeldingId, ugyldigOppdateringstype, null)
                        utsattOppgaveRepo.hentOppgave(oppgave.inntektsmeldingId)
                        utsattOppgaveService.behandle(oppgave, Handling.Ignorer)
                    }
                }
            }

            withData(
                nameFn = { "ignorerer ugyldig oppdatering '$it' på forkastet oppgave" },
                Oppdateringstype.Utsett,
                Oppdateringstype.Ferdigbehandlet,
            ) { ugyldigOppdateringstype ->
                val forkastetOppgave = mockUtsattOppgave().copy(tilstand = Tilstand.Forkastet)

                every { utsattOppgaveRepo.hentOppgave(forkastetOppgave.inntektsmeldingId) } returns forkastetOppgave
                every { utsattOppgaveService.behandle(any(), any()) } just Runs

                utsattOppgaveService.behandleUtsattOppgave(
                    inntektsmeldingId = forkastetOppgave.inntektsmeldingId,
                    oppdateringstype = ugyldigOppdateringstype,
                    timeout = null,
                )

                verifySequence {
                    utsattOppgaveService.behandleUtsattOppgave(forkastetOppgave.inntektsmeldingId, ugyldigOppdateringstype, null)
                    utsattOppgaveRepo.hentOppgave(forkastetOppgave.inntektsmeldingId)
                    utsattOppgaveService.behandle(forkastetOppgave, Handling.Ignorer)
                }
            }
        }

        context(UtsattOppgaveService::behandle.name) {

            test("oppretter Gosys-oppgave - finner ikke inntektsmelding") {
                val oppgave = mockUtsattOppgave()

                every { inntektsmeldingService.hentInntektsmelding(any()) } returns null

                utsattOppgaveService.behandle(oppgave, Handling.OpprettGosys)

                verifySequence {
                    inntektsmeldingService.hentInntektsmelding(oppgave.inntektsmeldingId)
                }
                coVerify(exactly = 0) {
                    behandlendeEnhetService.gjelderUtland(any())
                    gosysOppgaveService.opprettOppgave(any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterGosysId(any(), any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterTimeout(any(), any())
                    utsattOppgaveRepo.oppdaterTilstandForkastet(any())
                }
            }

            context("oppretter Gosys-oppgave") {
                withData(
                    nameFn = { "'${it.first}' oppgave med handling '${it.second}'" },
                    Tilstand.Utsatt to Handling.OpprettGosys,
                    Tilstand.Utsatt to Handling.OpprettGosysGjelderSpeil,
                    Tilstand.Utsatt to Handling.OpprettGosysTimeout,
                    Tilstand.Forkastet to Handling.OpprettGosys,
                    Tilstand.Forkastet to Handling.OpprettGosysGjelderSpeil,
                ) { (tilstand, handling) ->
                    val oppgave = mockUtsattOppgave().copy(tilstand = tilstand)
                    val inntektsmelding = mockInntektsmeldingSpino()
                    val gosysOppgaveResultat =
                        GosysOppgaveResultat(
                            oppgaveId = randomFourDigitNumber(),
                            duplikat = false,
                            utbetalingBruker = false,
                        )
                    val behandlingskategori =
                        if (handling == Handling.OpprettGosysGjelderSpeil) BehandlingsKategori.SPEIL_RELATERT else BehandlingsKategori.UTLAND

                    every { inntektsmeldingService.hentInntektsmelding(any()) } returns inntektsmelding
                    every { behandlendeEnhetService.gjelderUtland(any()) } returns (handling != Handling.OpprettGosysGjelderSpeil)
                    coEvery {
                        gosysOppgaveService.opprettOppgave(any(), any(), any(), any())
                    } returns gosysOppgaveResultat
                    every {
                        utsattOppgaveRepo.oppdaterGosysId(any(), any(), any(), any(), any())
                    } just Runs

                    utsattOppgaveService.behandle(oppgave, handling)

                    coVerifySequence {
                        inntektsmeldingService.hentInntektsmelding(oppgave.inntektsmeldingId)
                        behandlendeEnhetService.gjelderUtland(inntektsmelding.fnr)
                        gosysOppgaveService.opprettOppgave(
                            journalpostId = oppgave.journalpostId,
                            aktoerId = inntektsmelding.aktorId,
                            behandlingsKategori = behandlingskategori,
                            inntektsmelding = inntektsmelding,
                        )
                        utsattOppgaveRepo.oppdaterGosysId(
                            inntektsmeldingId = oppgave.inntektsmeldingId,
                            gosysOppgaveId = gosysOppgaveResultat.oppgaveId,
                            tilstand = if (handling == Handling.OpprettGosysTimeout) Tilstand.OpprettetTimeout else Tilstand.Opprettet,
                            gjelderSpeil = handling == Handling.OpprettGosysGjelderSpeil,
                            gjelderUtbetalingBruker = false,
                        )
                    }
                    verify(exactly = 0) {
                        utsattOppgaveRepo.oppdaterTimeout(any(), any())
                        utsattOppgaveRepo.oppdaterTilstandForkastet(any())
                    }
                }
            }

            test("forkaster oppgave dersom ikke fravær i AGP") {
                val utsattOppgave = mockUtsattOppgave()
                val inntektsmelding = mockInntektsmeldingSpino().copy(begrunnelseRedusert = "IkkeFravaer")

                every { inntektsmeldingService.hentInntektsmelding(any()) } returns inntektsmelding
                every { behandlendeEnhetService.gjelderUtland(any()) } returns false
                every { utsattOppgaveRepo.oppdaterTilstandForkastet(any()) } just Runs

                utsattOppgaveService.behandle(utsattOppgave, Handling.OpprettGosys)

                verifySequence {
                    inntektsmeldingService.hentInntektsmelding(utsattOppgave.inntektsmeldingId)
                    behandlendeEnhetService.gjelderUtland(inntektsmelding.fnr)
                    utsattOppgaveRepo.oppdaterTilstandForkastet(utsattOppgave.inntektsmeldingId)
                }
                coVerify(exactly = 0) {
                    gosysOppgaveService.opprettOppgave(any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterGosysId(any(), any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterTimeout(any(), any())
                }
            }

            test("forkaster _ikke_ oppgave dersom ikke fravær i AGP, men oppgave ikke utsatt") {
                val forkastetOppgave =
                    mockUtsattOppgave().copy(
                        tilstand = Tilstand.Forkastet,
                    )
                val inntektsmelding = mockInntektsmeldingSpino().copy(begrunnelseRedusert = "IkkeFravaer")

                every { inntektsmeldingService.hentInntektsmelding(any()) } returns inntektsmelding
                every { behandlendeEnhetService.gjelderUtland(any()) } returns false

                utsattOppgaveService.behandle(forkastetOppgave, Handling.OpprettGosys)

                verifySequence {
                    inntektsmeldingService.hentInntektsmelding(forkastetOppgave.inntektsmeldingId)
                    behandlendeEnhetService.gjelderUtland(inntektsmelding.fnr)
                }
                coVerify(exactly = 0) {
                    gosysOppgaveService.opprettOppgave(any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterGosysId(any(), any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterTimeout(any(), any())
                    utsattOppgaveRepo.oppdaterTilstandForkastet(any())
                }
            }

            test("viderefører exception fra feilende opprettelse av Gosys-oppgave ") {
                val utsattOppgave = mockUtsattOppgave()
                val inntektsmelding = mockInntektsmeldingSpino()

                every { inntektsmeldingService.hentInntektsmelding(any()) } returns inntektsmelding
                every { behandlendeEnhetService.gjelderUtland(any()) } returns true
                coEvery { gosysOppgaveService.opprettOppgave(any(), any(), any(), any()) } throws NullPointerException()

                shouldThrowExactly<NullPointerException> {
                    utsattOppgaveService.behandle(utsattOppgave, Handling.OpprettGosys)
                }

                coVerifySequence {
                    inntektsmeldingService.hentInntektsmelding(utsattOppgave.inntektsmeldingId)
                    behandlendeEnhetService.gjelderUtland(inntektsmelding.fnr)
                    gosysOppgaveService.opprettOppgave(utsattOppgave.journalpostId, inntektsmelding.aktorId, BehandlingsKategori.UTLAND, inntektsmelding)
                }
                coVerify(exactly = 0) {
                    utsattOppgaveRepo.oppdaterGosysId(any(), any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterTimeout(any(), any())
                    utsattOppgaveRepo.oppdaterTilstandForkastet(any())
                }
            }

            test("oppdater utsatt oppgave med ny timeout") {
                val utsattOppgave = mockUtsattOppgave()
                val nyTimeout = LocalDateTime.now().plusDays(14)

                every { utsattOppgaveRepo.oppdaterTimeout(any(), any()) } just Runs

                utsattOppgaveService.behandle(utsattOppgave, Handling.Utsett(nyTimeout))

                verifySequence {
                    utsattOppgaveRepo.oppdaterTimeout(utsattOppgave.inntektsmeldingId, nyTimeout)
                }
                coVerify(exactly = 0) {
                    gosysOppgaveService.opprettOppgave(any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterGosysId(any(), any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterTilstandForkastet(any())
                }
            }

            test("forkaster oppgave") {
                val utsattOppgave = mockUtsattOppgave()

                every { utsattOppgaveRepo.oppdaterTilstandForkastet(any()) } just Runs

                utsattOppgaveService.behandle(utsattOppgave, Handling.Forkast)

                verifySequence {
                    utsattOppgaveRepo.oppdaterTilstandForkastet(utsattOppgave.inntektsmeldingId)
                }
                coVerify(exactly = 0) {
                    gosysOppgaveService.opprettOppgave(any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterGosysId(any(), any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterTimeout(any(), any())
                }
            }

            test("ignorerer") {
                val opprettetOppgave =
                    mockUtsattOppgave().copy(
                        tilstand = Tilstand.Opprettet,
                    )

                utsattOppgaveService.behandle(opprettetOppgave, Handling.Ignorer)

                coVerify(exactly = 0) {
                    gosysOppgaveService.opprettOppgave(any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterGosysId(any(), any(), any(), any(), any())
                    utsattOppgaveRepo.oppdaterTimeout(any(), any())
                    utsattOppgaveRepo.oppdaterTilstandForkastet(any())
                }
            }
        }
    })

private fun LocalDateTime.isWithinOneMinuteOfNow(): Boolean =
    this in
        LocalDateTime
            .now()
            .let { it.minusMinutes(1)..it.plusMinutes(1) }

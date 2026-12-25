package no.nav.hag.spinosaurus.service

import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.mockk
import no.nav.hag.spinosaurus.client.Norg2Client
import no.nav.helsearbeidsgiver.pdl.PdlClient
import no.nav.helsearbeidsgiver.pdl.domene.FullPerson
import no.nav.helsearbeidsgiver.pdl.domene.PersonNavn
import no.nav.helsearbeidsgiver.utils.test.date.januar
import no.nav.helsearbeidsgiver.utils.test.wrapper.genererGyldig
import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class BehandlendeEnhetServiceTest {
    val pdlClient = mockk<PdlClient>()
    val norg2Client = mockk<Norg2Client>()

    val behandlendeEnhetService = BehandlendeEnhetService(pdlClient, norg2Client)

    @BeforeEach
    fun setup() {
        clearAllMocks()
    }

    @Test
    fun `behandlende enhet gjelder utland`() {
        val fnr = Fnr.genererGyldig()

        coEvery { pdlClient.fullPerson(fnr.toString()) } returns mockPerson(fnr)
        coEvery { norg2Client.hentBehandlendeEnhet(any(), any()) } returns "4474"

        behandlendeEnhetService.gjelderUtland(fnr.toString()).shouldBeTrue()
    }

    @Test
    fun `behandlende enhet gjelder _ikke_ utland`() {
        val fnr = Fnr.genererGyldig()

        coEvery { pdlClient.fullPerson(fnr.toString()) } returns mockPerson(fnr)
        coEvery { norg2Client.hentBehandlendeEnhet(any(), any()) } returns "0123"

        behandlendeEnhetService.gjelderUtland(fnr.toString()).shouldBeFalse()
    }

    @Test
    fun `finner ikke behandlende enhet`() {
        val fnr = Fnr.genererGyldig()

        coEvery { pdlClient.fullPerson(fnr.toString()) } returns mockPerson(fnr)
        coEvery { norg2Client.hentBehandlendeEnhet(any(), any()) } returns null

        assertThrows<RuntimeException> {
            behandlendeEnhetService.gjelderUtland(fnr.toString())
        }
    }
}

private fun mockPerson(fnr: Fnr): FullPerson =
    FullPerson(
        navn = PersonNavn("Jeppe", "På", "Bjerget"),
        foedselsdato = 1.januar(1986),
        ident = fnr.verdi,
        diskresjonskode = "SPFO",
        geografiskTilknytning = "1851",
    )

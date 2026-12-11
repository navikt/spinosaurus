package no.nav.hag.spinosaurus.mapping

import no.nav.hag.spinosaurus.domain.inntektsmelding.EndringIRefusjon
import no.nav.hag.spinosaurus.domain.inntektsmelding.Refusjon
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.RefusjonEndring
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.LocalDate
import no.nav.helsearbeidsgiver.domene.inntektsmelding.v1.Refusjon as Refusjonskrav

class MapRefusjonskravTest {
    @Test
    fun `kun beloep gir tom endringsliste`() {
        val resultat =
            tilRefusjonskrav(
                refusjon = Refusjon(beloepPrMnd = 1000.0, opphoersdato = null),
                endringerIRefusjon = emptyList(),
                inntektsmeldingId = "id",
            )
        assertEquals(Refusjonskrav(1000.0, emptyList()), resultat)
    }

    @Test
    fun `endringer sorteres paa startdato`() {
        val resultat =
            tilRefusjonskrav(
                refusjon = Refusjon(1000.0, null),
                endringerIRefusjon =
                    listOf(
                        EndringIRefusjon(300.0, LocalDate.of(2024, 3, 1)),
                        EndringIRefusjon(200.0, LocalDate.of(2024, 2, 1)),
                    ),
                inntektsmeldingId = "id",
            )
        assertEquals(
            listOf(
                RefusjonEndring(200.0, LocalDate.of(2024, 2, 1)),
                RefusjonEndring(300.0, LocalDate.of(2024, 3, 1)),
            ),
            resultat?.endringer,
        )
    }

    @Test
    fun `opphoersdato blir endring med beloep 0`() {
        val resultat =
            tilRefusjonskrav(
                refusjon = Refusjon(1000.0, LocalDate.of(2024, 5, 1)),
                endringerIRefusjon = listOf(EndringIRefusjon(200.0, LocalDate.of(2024, 2, 1))),
                inntektsmeldingId = "id",
            )
        assertEquals(
            listOf(
                RefusjonEndring(200.0, LocalDate.of(2024, 2, 1)),
                RefusjonEndring(0.0, LocalDate.of(2024, 5, 1)),
            ),
            resultat?.endringer,
        )
    }

    @Test
    fun `opphoer ignoreres naar endring har samme dato`() {
        val dato = LocalDate.of(2024, 5, 1)
        val resultat =
            tilRefusjonskrav(
                refusjon = Refusjon(1000.0, dato),
                endringerIRefusjon = listOf(EndringIRefusjon(200.0, dato)),
                inntektsmeldingId = "id",
            )
        assertEquals(listOf(RefusjonEndring(200.0, dato)), resultat?.endringer)
    }

    @Test
    fun `ingen refusjon gir null`() {
        val resultat =
            tilRefusjonskrav(
                refusjon = Refusjon(),
                endringerIRefusjon = emptyList(),
                inntektsmeldingId = "id",
            )
        assertNull(resultat)
    }

    // Dette er ikke mulig i praksis, men spinosauruskontrakten tillater det.
    @Test
    fun `endringer uten beloep per maaned gir null`() {
        val resultat =
            tilRefusjonskrav(
                refusjon = Refusjon(null, LocalDate.of(2024, 5, 1)),
                endringerIRefusjon = listOf(EndringIRefusjon(200.0, LocalDate.of(2024, 2, 1))),
                inntektsmeldingId = "id",
            )
        assertNull(resultat)
    }
}

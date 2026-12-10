package no.nav.syfo.repository

import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.string.shouldContain
import no.nav.helsearbeidsgiver.utils.json.toJson
import no.nav.helsearbeidsgiver.utils.test.wrapper.genererGyldig
import no.nav.helsearbeidsgiver.utils.wrapper.Fnr
import no.nav.syfo.domain.inntektsmelding.Inntektsmelding
import no.nav.syfo.dto.InntektsmeldingEntitet
import no.nav.syfo.mockInntektsmeldingSpino
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.time.LocalDateTime
import java.util.UUID

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class InntektsmeldingRepositorySpec : WithPostgresContainer() {
    val repository = InntektsmeldingRepository(dataSource)

    @BeforeEach
    fun setup() {
        deleteAll()
    }

    @Test
    fun findByUuids() {
        val ids = (1..3).map { UUID.randomUUID() }
        ids.forEachIndexed { i, id ->
            repository.lagreInntektsmelding(
                InntektsmeldingEntitet(
                    inntektsmeldingId = id,
                    fnr = Fnr.genererGyldig(),
                    aktoerId = "aktorId1",
                    data = "{}",
                ),
                journalpostId = "jp-uuids-$i",
                behandlet = LocalDateTime.of(2019, 10, 1, 5, 18, 45, 0),
                orgnr = "orgnr",
            )
        }
        val resultat = repository.hentInntektsmeldinger(setOf(ids[0], ids[2], UUID.randomUUID()))
        resultat.map { it.inntektsmeldingId } shouldContainExactly listOf(ids[0], ids[2])
        repository.hentInntektsmeldinger(emptySet()).shouldBeEmpty()
    }

    @Test
    fun lagre_inntektsmelding_som_json() {
        val im = mockInntektsmeldingSpino()
        val imEntitet =
            InntektsmeldingEntitet(
                inntektsmeldingId = UUID.randomUUID(),
                fnr = Fnr.genererGyldig(),
                aktoerId = "aktorId-repo-test",
                data = im.toJson(Inntektsmelding.serializer()).toString(),
            )
        repository.lagreInntektsmelding(
            imEntitet,
            journalpostId = "journalpostId",
            behandlet = LocalDateTime.now(),
            orgnr = "orgnr",
        )

        val i = repository.hentInntektsmeldinger(setOf(imEntitet.inntektsmeldingId)).first()

        listOf(
            "\"fnr\": \"${im.fnr}\"",
            "\"aktorId\": \"aktør-123\"",
            "\"arkivRefereranse\": \"ar-123\"",
            "\"mottattDato\": \"2018-05-04T12:13:14\"",
            "\"arsakTilInnsending\": \"Ingen årsak\"",
            "\"begrunnelseRedusert\": \"Grunn til reduksjon\"",
            "\"inntektsdato\": \"2018-04-06\"",
            """"refusjon": {"beloepPrMnd": 23000.0, "opphoersdato": null}""",
        ).forEach { jsonFelt ->
            i.data shouldContain jsonFelt
        }
    }

    fun deleteAll() {
        val deleteStatement = "DELETE FROM INNTEKTSMELDING;"
        dataSource.connection.use {
            it.prepareStatement(deleteStatement).executeUpdate()
        }
    }
}

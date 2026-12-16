@file:UseSerializers(UuidSerializer::class, LocalDateTimeSerializer::class)

package no.nav.hag.spinosaurus.repository

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import no.nav.helsearbeidsgiver.utils.json.serializer.LocalDateTimeSerializer
import no.nav.helsearbeidsgiver.utils.json.serializer.UuidSerializer
import java.time.LocalDateTime
import java.util.UUID

@Serializable
data class UtsattOppgaveDTO(
    val dokumentId: UUID,
    val dokumentType: DokumentType,
    val oppdateringstype: Oppdateringstype,
    val timeout: LocalDateTime? = null,
)

enum class DokumentType {
    Inntektsmelding,
    Søknad,
}

enum class Oppdateringstype {
    Opprett,
    OpprettSpeilRelatert,
    Utsett,
    Ferdigbehandlet,
}

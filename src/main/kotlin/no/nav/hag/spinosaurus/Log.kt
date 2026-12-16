package no.nav.hag.spinosaurus

import java.util.UUID

object Log {
    fun <T : Any> klasse(value: T) = "hag_class" to value::class.simpleName.orEmpty()

    fun inntektsmeldingId(value: UUID) = "hag_inntektsmelding_id" to value.toString()
}

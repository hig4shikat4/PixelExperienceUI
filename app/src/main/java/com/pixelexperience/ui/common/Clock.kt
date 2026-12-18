package com.pixelexperience.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.time.ZonedDateTime

/** Relógio que só recompõe uma vez por minuto, alinhado à virada do minuto. */
@Composable
fun rememberNow(): State<ZonedDateTime> = produceState(initialValue = ZonedDateTime.now()) {
    while (true) {
        value = ZonedDateTime.now()
        delay(60_000L - (System.currentTimeMillis() % 60_000L) + 30L)
    }
}

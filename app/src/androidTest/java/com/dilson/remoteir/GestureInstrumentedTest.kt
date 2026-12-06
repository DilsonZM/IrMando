package com.dilson.remoteir

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import com.dilson.remoteir.core.ir.IrAvailability
import com.dilson.remoteir.core.ir.IrSignal
import com.dilson.remoteir.core.ir.IrTransmissionManager
import com.dilson.remoteir.core.ir.IrTransmitter
import com.dilson.remoteir.domain.model.ButtonShape
import com.dilson.remoteir.domain.model.ButtonStyle
import com.dilson.remoteir.ui.components.IrButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Transmisor de prueba: registra cada envío sin tocar el hardware.
 * Ninguna prueba de estas emite infrarrojos reales.
 */
class FakeIrTransmitter : IrTransmitter {
    val calls = CopyOnWriteArrayList<Long>()

    override fun availability(): IrAvailability =
        IrAvailability(true, true, listOf(38_000..38_000))

    override fun transmit(frequency: Int, pattern: IntArray): Result<Unit> {
        calls += System.currentTimeMillis()
        return Result.success(Unit)
    }
}

/**
 * Pruebas instrumentadas de gestos.
 *
 * Verifican el contrato que falló antes: un toque transmite una vez, un
 * deslizamiento no transmite nada, y mantener pulsado repite de verdad.
 */
class GestureInstrumentedTest {

    @get:Rule
    val rule = createComposeRule()

    private val transmitter = FakeIrTransmitter()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val manager = IrTransmissionManager(transmitter, scope)

    private val signal = IrSignal.Nec(0x807F12EDL)
    private val style = ButtonStyle.DEFAULT.copy(shape = ButtonShape.CIRCLE)

    @After
    fun tearDown() {
        manager.stopRepeating()
        scope.cancel()
    }

    /** Botón conectado al gestor real de transmisión. */
    @androidx.compose.runtime.Composable
    private fun Harness(
        tag: String,
        holdDelayMs: Long = 0L,
        inputEnabled: Boolean = true
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF0C0F14)),
            contentAlignment = Alignment.Center
        ) {
            IrButton(
                style = style,
                label = "Vol",
                icon = "add",
                modifier = Modifier.size(120.dp).testTag(tag),
                inputEnabled = inputEnabled,
                holdDelayMs = holdDelayMs,
                availableSize = androidx.compose.ui.unit.DpSize(120.dp, 120.dp),
                onPress = {
                    if (holdDelayMs > 0L) {
                        // Igual que el ViewModel: mantener pulsado repite.
                        manager.startRepeating(signal, "test")
                    } else {
                        // Igual que el ViewModel: un clic transmite una vez.
                        scope.launch { manager.transmit(signal) }
                    }
                },
                onRelease = { manager.stopRepeating() }
            )
        }
    }

    @Test
    fun toqueSimpleTransmiteExactamenteUnaVez() {
        rule.setContent { Harness("btn") }
        rule.onNodeWithTag("btn").performTouchInput { down(center) }
        rule.onNodeWithTag("btn").performTouchInput { up() }
        rule.waitForIdle()
        Thread.sleep(250)
        assertEquals(1, transmitter.calls.size)
    }

    @Test
    fun deslizarSobreElBotonNoTransmite() {
        rule.setContent { Harness("btn") }
        // Deslizamiento que supera el touchSlop dentro del propio botón.
        rule.onNodeWithTag("btn").performTouchInput {
            swipe(start = center - Offset(40f, 40f), end = center + Offset(40f, 40f), durationMillis = 250)
        }
        rule.waitForIdle()
        Thread.sleep(250)
        assertEquals(0, transmitter.calls.size)
    }

    @Test
    fun deslizarSobreDiezBotonesNoTransmite() {
        rule.setContent {
            Column(
                Modifier.fillMaxSize().background(Color(0xFF0C0F14)),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                repeat(10) { index ->
                    Box(Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
                        IrButton(
                            style = style,
                            label = "B$index",
                            icon = "add",
                            modifier = Modifier.size(56.dp).testTag("row$index"),
                            availableSize = androidx.compose.ui.unit.DpSize(56.dp, 56.dp),
                            onPress = {
                                scope.launch { manager.transmit(signal) }
                            },
                            onRelease = { manager.stopRepeating() }
                        )
                    }
                }
            }
        }
        // Un único gesto que atraviesa toda la columna de botones.
        rule.onNodeWithTag("row0").performTouchInput {
            swipe(
                start = Offset(center.x, 0f),
                end = Offset(center.x, 2000f),
                durationMillis = 400
            )
        }
        rule.waitForIdle()
        Thread.sleep(300)
        assertEquals("Un deslizamiento no debe activar ningún botón", 0, transmitter.calls.size)
    }

    @Test
    fun mantenerPulsadoRepiteYSoltarDetiene() {
        rule.setContent { Harness("btn", holdDelayMs = 350L) }

        rule.onNodeWithTag("btn").performTouchInput { down(center) }
        // El gesto sigue pulsado: el gestor debe transmitir la trama inicial y
        // repetir mientras no se suelte.
        rule.waitUntil(timeoutMillis = 3_000) { transmitter.calls.size >= 3 }
        val duringHold = transmitter.calls.size
        assertTrue("Debe haber repeticiones durante la pulsación (fue $duringHold)", duringHold >= 3)

        rule.onNodeWithTag("btn").performTouchInput { up() }
        rule.waitForIdle()
        Thread.sleep(500)
        assertEquals("No debe transmitir tras soltar", duringHold, transmitter.calls.size)
    }

    @Test
    fun cancelarElGestoNoTransmite() {
        rule.setContent { Harness("btn") }
        rule.onNodeWithTag("btn").performTouchInput {
            down(center)
            // Un movimiento amplio cancela el clic (el contenedor reclamaría el
            // gesto) y no debe emitir ninguna transmisión.
            moveBy(Offset(0f, 400f))
            up()
        }
        rule.waitForIdle()
        Thread.sleep(250)
        assertEquals(0, transmitter.calls.size)
    }

    @Test
    fun modoEdicionNoTransmiteNada() {
        rule.setContent { Harness("btn", inputEnabled = false) }
        rule.onNodeWithTag("btn").performTouchInput { down(center) }
        rule.onNodeWithTag("btn").performTouchInput { up() }
        rule.waitForIdle()
        Thread.sleep(250)
        assertEquals("El modo edición no debe transmitir", 0, transmitter.calls.size)
    }
}

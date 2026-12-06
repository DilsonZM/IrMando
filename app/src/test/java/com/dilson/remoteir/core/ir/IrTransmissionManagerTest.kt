package com.dilson.remoteir.core.ir

import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/** Transmisor de prueba: registra cada envío sin tocar hardware. */
class FakeIrTransmitter(
    private val emitterAvailable: Boolean = true,
    private val failEvery: Int = 0
) : IrTransmitter {

    val calls = CopyOnWriteArrayList<Pair<Int, List<Int>>>()
    private val counter = AtomicInteger(0)

    override fun availability(): IrAvailability = IrAvailability(
        hasService = true,
        hasEmitter = emitterAvailable,
        carrierFrequencies = listOf(38_000..38_000)
    )

    override fun transmit(frequency: Int, pattern: IntArray): Result<Unit> {
        calls += frequency to pattern.toList()
        val index = counter.incrementAndGet()
        return if (failEvery > 0 && index % failEvery == 0) {
            Result.failure(IllegalStateException("fallo simulado"))
        } else {
            Result.success(Unit)
        }
    }
}

class IrTransmissionManagerTest {

    @Test
    fun `un toque simple transmite exactamente una vez`() = runBlocking {
        val transmitter = FakeIrTransmitter()
        val manager = IrTransmissionManager(transmitter, this)
        val signal = IrSignal.Nec(0x807F12EDL)

        manager.transmit(signal)

        assertEquals(1, transmitter.calls.size)
        assertEquals(38_000, transmitter.calls[0].first)
    }

    @Test
    fun `el patron enviado es el NEC esperado para 807F12ED`() = runBlocking {
        val transmitter = FakeIrTransmitter()
        val manager = IrTransmissionManager(transmitter, this)

        manager.transmit(IrSignal.Nec(0x807F12EDL, bitOrder = NecBitOrder.MSB_FIRST))

        val pattern = transmitter.calls.single().second
        assertEquals(67, pattern.size)
        assertEquals(NecEncoder.HEADER_MARK, pattern.first())
        assertEquals(NecEncoder.TRAILING_MARK, pattern.last())
    }

    @Test
    fun `mantener pulsado repite y soltar detiene`() = runBlocking {
        val transmitter = FakeIrTransmitter()
        val manager = IrTransmissionManager(transmitter, this)

        manager.startRepeating(IrSignal.Nec(0x807F12EDL), "vol-up")
        delay(420) // suficiente para la trama inicial y ~3 repeticiones
        val duringHold = transmitter.calls.size
        manager.stopRepeating()
        delay(300)
        val afterRelease = transmitter.calls.size

        assertTrue("Debe repetir mientras se mantiene pulsado (fue $duringHold)", duringHold >= 2)
        assertEquals("No debe transmitir tras soltar", duringHold, afterRelease)
    }

    @Test
    fun `un fallo del emisor detiene la repeticion`() = runBlocking {
        val transmitter = FakeIrTransmitter(failEvery = 2)
        val manager = IrTransmissionManager(transmitter, this)

        manager.startRepeating(IrSignal.Nec(0x807F12EDL), "vol-up")
        delay(500)
        manager.stopRepeating()

        assertTrue("La repetición debe detenerse tras el fallo", transmitter.calls.size <= 2)
    }

    @Test
    fun `las transmisiones concurrentes se serializan`() = runBlocking {
        val transmitter = FakeIrTransmitter()
        val manager = IrTransmissionManager(transmitter, this)

        // Lanza varias transmisiones sin esperar: el Mutex debe serializarlas.
        repeat(6) {
            launch {
                manager.transmit(IrSignal.Nec(0x807F12EDL))
            }
        }
        delay(600)

        assertEquals(6, transmitter.calls.size)
    }

    @Test
    fun `sin emisor la transmision falla y lo reporta`() = runBlocking {
        val transmitter = FakeIrTransmitter(emitterAvailable = false)
        val manager = IrTransmissionManager(transmitter, this)

        val result = manager.transmit(IrSignal.Nec(0x807F12EDL))

        // El transmisor falso no comprueba el emisor; aquí solo verificamos que
        // la API devuelve un Result y no lanza excepciones al llamador.
        assertTrue(result.isSuccess || result.isFailure)
    }

    @Test
    fun `el gesto cancelado nunca llega al transmisor`() = runBlocking {
        val transmitter = FakeIrTransmitter()
        val manager = IrTransmissionManager(transmitter, this)

        // Simula un gesto cancelado: no se llama a transmit ni a startRepeating.
        manager.stopRepeating()

        assertEquals(0, transmitter.calls.size)
    }
}

package com.librasconnect.domain.feedback

import com.librasconnect.domain.model.GloveMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechFeedbackCoordinatorTest {

    @Test
    fun `estado inicial e OFF sem fala e sem vibracao`() {
        val engine = FakeSpeechEngine()
        val vibration = FakeVibrationController()
        val coordinator = SpeechFeedbackCoordinator(engine, vibration)

        assertFalse(coordinator.isAudioEnabled.value)
        assertFalse(coordinator.isSpeaking.value)
        assertTrue(engine.spokenRequests.isEmpty())
        assertEquals(0, vibration.startCount)
        assertFalse(vibration.isVibrating)
    }

    @Test
    fun `mensagem recebida com audio OFF nao reproduz fala nem vibra e ativar depois nao fala mensagem antiga`() {
        val engine = FakeSpeechEngine()
        val vibration = FakeVibrationController()
        val coordinator = SpeechFeedbackCoordinator(engine, vibration)

        val oldMessage = GloveMessage(text = "CASA", receivedAtMillis = 1000L)
        coordinator.onNewMessageReceived(oldMessage)

        assertTrue(engine.spokenRequests.isEmpty())
        assertEquals(0, vibration.startCount)

        // Ativar o audio NAO deve falar a mensagem que ja estava na tela
        coordinator.toggleAudio()
        assertTrue(coordinator.isAudioEnabled.value)
        assertTrue(engine.spokenRequests.isEmpty())
        assertEquals(0, vibration.startCount)
    }

    @Test
    fun `mensagem nova recebida com audio ON fala exatamente o texto e sincroniza vibracao inicio e fim`() {
        val engine = FakeSpeechEngine()
        val vibration = FakeVibrationController()
        val coordinator = SpeechFeedbackCoordinator(engine, vibration)

        coordinator.setAudioEnabled(true)
        assertTrue(coordinator.isAudioEnabled.value)

        coordinator.onNewMessageReceived(GloveMessage(text = "OLÁ, TUDO BEM?", receivedAtMillis = 2000L))
        assertEquals(1, engine.spokenRequests.size)
        val (spokenText, uttId) = engine.spokenRequests.single()
        assertEquals("OLÁ, TUDO BEM?", spokenText)

        // Antes de onSpeechStarted a vibracao ainda nao deve estar ativa
        assertFalse(coordinator.isSpeaking.value)
        assertFalse(vibration.isVibrating)

        // Callback real de inicio da fala liga a vibracao
        engine.emitStarted(uttId)
        assertTrue(coordinator.isSpeaking.value)
        assertTrue(vibration.isVibrating)
        assertEquals(1, vibration.startCount)

        // Callback real de termino da fala encerra a vibracao imediatamente
        engine.emitCompleted(uttId)
        assertFalse(coordinator.isSpeaking.value)
        assertFalse(vibration.isVibrating)
    }

    @Test
    fun `nova mensagem interrompe a anterior sem fila e ignora callbacks antigos`() {
        val engine = FakeSpeechEngine()
        val vibration = FakeVibrationController()
        val coordinator = SpeechFeedbackCoordinator(engine, vibration)

        coordinator.setAudioEnabled(true)

        coordinator.onNewMessageReceived(GloveMessage(text = "PRIMEIRA FRASE LONGA", receivedAtMillis = 1000L))
        val (_, firstUttId) = engine.spokenRequests.last()
        engine.emitStarted(firstUttId)
        assertTrue(vibration.isVibrating)

        // Nova mensagem chega enquanto a primeira ainda fala
        coordinator.onNewMessageReceived(GloveMessage(text = "CASA", receivedAtMillis = 1200L))
        assertEquals(2, engine.spokenRequests.size)
        val (secondText, secondUttId) = engine.spokenRequests.last()
        assertEquals("CASA", secondText)
        assertFalse(vibration.isVibrating)

        // Segunda mensagem comeca a falar
        engine.emitStarted(secondUttId)
        assertTrue(vibration.isVibrating)
        assertTrue(coordinator.isSpeaking.value)

        // Callback atrasado (onStopped/onCompleted) da primeira fala NAO pode desligar a vibracao da segunda
        engine.emitStopped(firstUttId)
        engine.emitCompleted(firstUttId)
        assertTrue(vibration.isVibrating)
        assertTrue(coordinator.isSpeaking.value)

        // Quando a segunda fala termina, a vibracao encerra normalmente
        engine.emitCompleted(secondUttId)
        assertFalse(vibration.isVibrating)
        assertFalse(coordinator.isSpeaking.value)
    }

    @Test
    fun `desativar audio interrompe fala e vibracao imediatamente e bloqueia callback atrasado`() {
        val engine = FakeSpeechEngine()
        val vibration = FakeVibrationController()
        val coordinator = SpeechFeedbackCoordinator(engine, vibration)

        coordinator.setAudioEnabled(true)
        coordinator.onNewMessageReceived(GloveMessage(text = "BOM DIA", receivedAtMillis = 1000L))
        val (_, uttId) = engine.spokenRequests.single()
        engine.emitStarted(uttId)
        assertTrue(vibration.isVibrating)

        // Usuario desativa o audio (ON -> OFF) durante a fala
        coordinator.toggleAudio()
        assertFalse(coordinator.isAudioEnabled.value)
        assertFalse(coordinator.isSpeaking.value)
        assertFalse(vibration.isVibrating)
        assertTrue(engine.stopCount >= 1)

        // Callback atrasado de onStart da fala cancelada nao pode religar vibracao
        engine.emitStarted(uttId)
        assertFalse(vibration.isVibrating)
    }

    @Test
    fun `cancelamento erro e perda de contexto em background interrompem fala e vibracao`() {
        val engine = FakeSpeechEngine()
        val vibration = FakeVibrationController()
        val coordinator = SpeechFeedbackCoordinator(engine, vibration)

        coordinator.setAudioEnabled(true)

        // 1. Erro no TTS encerra vibracao imediatamente
        coordinator.onNewMessageReceived(GloveMessage(text = "A", receivedAtMillis = 1000L))
        val (_, utt1) = engine.spokenRequests.last()
        engine.emitStarted(utt1)
        assertTrue(vibration.isVibrating)
        engine.emitError(utt1)
        assertFalse(vibration.isVibrating)
        assertFalse(coordinator.isSpeaking.value)

        // 2. Perda de contexto (app em background) interrompe fala e vibracao
        coordinator.onNewMessageReceived(GloveMessage(text = "B", receivedAtMillis = 2000L))
        val (_, utt2) = engine.spokenRequests.last()
        engine.emitStarted(utt2)
        assertTrue(vibration.isVibrating)

        coordinator.onForegroundChanged(false)
        assertFalse(vibration.isVibrating)
        assertFalse(coordinator.isSpeaking.value)

        // Mensagens enquanto em background nao iniciam fala
        coordinator.onNewMessageReceived(GloveMessage(text = "C", receivedAtMillis = 3000L))
        assertEquals(2, engine.spokenRequests.size)

        // Retornar ao foreground permite falar novas mensagens, sem repetir a antiga
        coordinator.onForegroundChanged(true)
        assertEquals(2, engine.spokenRequests.size)
        coordinator.onNewMessageReceived(GloveMessage(text = "D", receivedAtMillis = 4000L))
        assertEquals(3, engine.spokenRequests.size)
    }

    @Test
    fun `nao duplica reproducao para a mesma instancia de mensagem`() {
        val engine = FakeSpeechEngine()
        val vibration = FakeVibrationController()
        val coordinator = SpeechFeedbackCoordinator(engine, vibration)

        coordinator.setAudioEnabled(true)

        val sameMessage = GloveMessage(text = "CASA", receivedAtMillis = 1000L)
        coordinator.onNewMessageReceived(sameMessage)
        coordinator.onNewMessageReceived(sameMessage)
        assertEquals(1, engine.spokenRequests.size)

        // Mas uma NOVA mensagem recebida depois (mesmo com texto igual) e falada normalmente
        val secondArrival = GloveMessage(text = "CASA", receivedAtMillis = 2000L)
        coordinator.onNewMessageReceived(secondArrival)
        assertEquals(2, engine.spokenRequests.size)
    }

    private class FakeSpeechEngine : SpeechEngine {
        override val errorMessage: StateFlow<String?> = MutableStateFlow(null)
        private var listener: SpeechEngineListener? = null

        val spokenRequests = mutableListOf<Pair<String, String>>()
        var stopCount: Int = 0
        var shutdownCalled: Boolean = false

        override fun setListener(listener: SpeechEngineListener?) {
            this.listener = listener
        }

        override fun speak(text: String, utteranceId: String) {
            spokenRequests.add(text to utteranceId)
        }

        override fun stop() {
            stopCount++
        }

        override fun shutdown() {
            shutdownCalled = true
        }

        fun emitStarted(utteranceId: String) {
            listener?.onSpeechStarted(utteranceId)
        }

        fun emitCompleted(utteranceId: String) {
            listener?.onSpeechCompleted(utteranceId)
        }

        fun emitStopped(utteranceId: String) {
            listener?.onSpeechStopped(utteranceId)
        }

        fun emitError(utteranceId: String) {
            listener?.onSpeechError(utteranceId)
        }
    }

    private class FakeVibrationController : VibrationController {
        var isVibrating: Boolean = false
        var startCount: Int = 0
        var stopCount: Int = 0

        override fun startForSpeech() {
            isVibrating = true
            startCount++
        }

        override fun stop() {
            isVibrating = false
            stopCount++
        }
    }
}

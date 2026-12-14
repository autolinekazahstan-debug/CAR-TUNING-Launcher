package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandParserTest {
    @Test
    fun parsesRussianNavigationAndMediaCommands() {
        assertEquals(VoiceCommand.NAVIGATION, VoiceCommandParser.parse("Открой навигатор!", VoiceLanguage.RU))
        assertEquals(VoiceCommand.NEXT_TRACK, VoiceCommandParser.parse("Следующая песня", VoiceLanguage.RU))
        assertEquals(VoiceCommand.PREVIOUS_TRACK, VoiceCommandParser.parse("Предыдущий трек", VoiceLanguage.RU))
        assertEquals(VoiceCommand.PLAY_PAUSE, VoiceCommandParser.parse("Пауза", VoiceLanguage.RU))
    }

    @Test
    fun parsesParkingAndLauncherCommandsInBothLanguages() {
        assertEquals(VoiceCommand.SAVE_PARKING, VoiceCommandParser.parse("Сохрани парковку", VoiceLanguage.RU))
        assertEquals(VoiceCommand.HOME, VoiceCommandParser.parse("Басты экран", VoiceLanguage.KK))
        assertEquals(VoiceCommand.SHOW_PARKING, VoiceCommandParser.parse("Тұрақты көрсет", VoiceLanguage.KK))
    }

    @Test
    fun unknownSpeechDoesNotTriggerAnAction() {
        assertEquals(VoiceCommand.UNKNOWN, VoiceCommandParser.parse("", VoiceLanguage.RU))
        assertEquals(VoiceCommand.UNKNOWN, VoiceCommandParser.parse("поговорим о погоде", VoiceLanguage.RU))
    }

    @Test
    fun grammarContainsOnlyExplicitCommandsAndUnknownFallback() {
        val russian = VoiceCommandParser.grammarPhrases(VoiceLanguage.RU)
        assertTrue(russian.contains("открой навигатор"))
        assertTrue(russian.contains("[unk]"))
    }
}

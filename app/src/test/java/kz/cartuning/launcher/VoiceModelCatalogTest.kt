package kz.cartuning.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceModelCatalogTest {
    @Test
    fun russianAndKazakhModelsUseOfficialHttpsDownloads() {
        val russian = VoiceModelCatalog.info(VoiceLanguage.RU)
        val kazakh = VoiceModelCatalog.info(VoiceLanguage.KK)
        assertTrue(russian.downloadUrl.startsWith("https://alphacephei.com/"))
        assertTrue(kazakh.downloadUrl.startsWith("https://alphacephei.com/"))
        assertEquals(45, russian.estimatedDownloadMb)
        assertEquals(58, kazakh.estimatedDownloadMb)
    }

    @Test
    fun eachLanguageHasAnIndependentModelDirectory() {
        assertTrue(
            VoiceModelCatalog.info(VoiceLanguage.RU).modelDirectoryName !=
                VoiceModelCatalog.info(VoiceLanguage.KK).modelDirectoryName
        )
    }
}

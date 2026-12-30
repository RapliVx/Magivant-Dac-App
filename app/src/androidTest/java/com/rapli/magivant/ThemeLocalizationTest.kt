package com.rapli.magivant

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.rapli.magivant.i18n.AppLanguage
import com.rapli.magivant.ui.theme.AppSettings
import com.rapli.magivant.ui.theme.MAGIVANTDACTheme
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test

class ThemeLocalizationTest {
    @get:Rule
    val compose = createComposeRule()

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Test
    fun switchingLanguageKeepsActivityResultRegistryOwnerAndLocalizesStrings() {
        var registryOwnerPresent = false
        compose.setContent {
            MAGIVANTDACTheme(appSettings = AppSettings(language = AppLanguage.INDONESIAN)) {
                registryOwnerPresent = LocalActivityResultRegistryOwner.current != null
                rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { }
                Text(stringResource(R.string.tab_settings))
            }
        }

        compose.runOnIdle {
            assertNotNull(if (registryOwnerPresent) Unit else null)
        }
        compose.onNodeWithText("Pengaturan").assertIsDisplayed()
    }
}

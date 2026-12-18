package com.mgta.bobotalk

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.mgta.bobotalk.domain.model.CharacterState
import com.mgta.bobotalk.presentation.components.BoboCharacter
import com.mgta.bobotalk.ui.theme.BoBoTalkTheme
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun boboCharacterIsDisplayed() {
        composeRule.setContent {
            BoBoTalkTheme {
                BoboCharacter(state = CharacterState.IDLE, mouthOpen = 0f)
            }
        }
        composeRule.onNodeWithContentDescription("BOBO, your talking pet")
            .assertIsDisplayed()
    }

    @Test
    fun talkingCharacterIsDisplayed() {
        composeRule.setContent {
            BoBoTalkTheme {
                BoboCharacter(state = CharacterState.TALKING, mouthOpen = 0.8f)
            }
        }
        composeRule.onNodeWithContentDescription("BOBO, your talking pet")
            .assertIsDisplayed()
    }
}

class MainActivityTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun appShowsTitleAndMicrophone() {
        composeRule.setContent { BoBoTalkApp() }
        composeRule.onNodeWithText("Bo Bo Talk").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Start talking").assertIsDisplayed()
    }
}

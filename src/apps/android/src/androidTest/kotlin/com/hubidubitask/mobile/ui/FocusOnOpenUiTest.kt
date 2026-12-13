package com.hubidubitask.mobile.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A sheet or dialog opened to type something opens with the cursor already
 * in its field, on a real screen, in the windows the app really uses.
 */
@RunWith(AndroidJUnit4::class)
class FocusOnOpenUiTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aSheetOpensWithTheCursorInItsField() {
        compose.setContent {
            HubidubiTaskTheme {
                AppSheet(onDismiss = {}) {
                    var first by remember { mutableStateOf("") }
                    var second by remember { mutableStateOf("") }
                    OutlinedTextField(first, { first = it },
                        Modifier.fillMaxWidth().testTag("first").focusRequester(rememberFocusOnOpen()))
                    OutlinedTextField(second, { second = it }, Modifier.fillMaxWidth().testTag("second"))
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("first").assertIsFocused()
        compose.onNodeWithTag("second").assertIsNotFocused()
    }

    @Test
    fun aDialogOpensWithTheCursorInItsField() {
        compose.setContent {
            HubidubiTaskTheme {
                AlertDialog(
                    onDismissRequest = {},
                    title = { Text("New project") },
                    text = {
                        var name by remember { mutableStateOf("") }
                        OutlinedTextField(name, { name = it },
                            Modifier.fillMaxWidth().testTag("name").focusRequester(rememberFocusOnOpen()))
                    },
                    confirmButton = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("name").assertIsFocused()
    }
}

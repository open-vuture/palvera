package com.openvuture.palvera.ui.components

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.openvuture.palvera.ui.theme.PalveraTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TextInputDialogTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val application =
        InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application

    /** Fills every new instance as it is created, as an activity's own onCreate would. */
    private val showDialog = object : Application.ActivityLifecycleCallbacks {
        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
            (activity as? ComponentActivity)?.setContent {
                PalveraTheme {
                    TextInputDialog(title = "Rename", initialValue = "Clock", label = "Name", onConfirm = {}, onDismiss = {})
                }
            }
        }

        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    @Before
    fun setUp() = application.registerActivityLifecycleCallbacks(showDialog)

    @After
    fun tearDown() = application.unregisterActivityLifecycleCallbacks(showDialog)

    @Test
    fun fieldIsFocusedAgainAfterTheActivityIsRecreated() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            compose.onNode(hasSetTextAction()).assertIsFocused()
            scenario.recreate()
            compose.onNode(hasSetTextAction()).assertIsFocused()
        }
    }
}

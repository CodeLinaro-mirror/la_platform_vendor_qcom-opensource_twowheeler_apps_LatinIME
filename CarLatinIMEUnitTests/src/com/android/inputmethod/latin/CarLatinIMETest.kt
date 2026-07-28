/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.inputmethod.latin

import android.car.Car
import android.car.drivingstate.CarUxRestrictionsManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.text.TextUtils
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import androidx.test.platform.app.InstrumentationRegistry
import com.android.inputmethod.latin.car.KeyboardView
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify

@SmallTest
@RunWith(AndroidJUnit4::class)
class CarLatinIMETest {

    private lateinit var carLatinIME: CarLatinIME
    private lateinit var inputView: View
    private lateinit var keyboardView: KeyboardView

    @Before
    fun setUp() {
        val targetContext = ApplicationProvider.getApplicationContext<Context>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            carLatinIME = CarLatinIME()

            val attachMethod =
                ContextWrapper::class
                    .java
                    .getDeclaredMethod("attachBaseContext", Context::class.java)
            attachMethod.isAccessible = true
            attachMethod.invoke(carLatinIME, targetContext)

            carLatinIME.onCreate()
            inputView = carLatinIME.onCreateInputView()
            keyboardView = inputView.findViewById(R.id.keyboard)
        }
    }

    // Tests for onStartInputView(EditorInfo editorInfo, boolean restarting)

    @Test
    fun testOnStartInputView_initialCapsModeSet_setsKeyboardShiftedTrue() {
        // Arrange: EditorInfo configured with sentence capitalization mode
        val editorInfo = EditorInfo().apply { initialCapsMode = TextUtils.CAP_MODE_SENTENCES }

        // Act: onStartInputView is called
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            carLatinIME.onStartInputView(editorInfo, /* restarting= */ false)
        }

        // Assert: KeyboardView shift state is enabled
        assertThat(keyboardView.isShifted).isTrue()
    }

    @Test
    fun testOnStartInputView_initialCapsModeZero_setsKeyboardShiftedFalse() {
        // Arrange: EditorInfo configured without capitalization flags
        val editorInfo = EditorInfo().apply { initialCapsMode = 0 }

        // Act: onStartInputView is called
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            carLatinIME.onStartInputView(editorInfo, /* restarting= */ false)
        }

        // Assert: KeyboardView shift state is disabled
        assertThat(keyboardView.isShifted).isFalse()
    }

    @Test
    fun testOnStartInputView_attachesQweKeyboard() {
        // Arrange: EditorInfo configuration for an active input field
        val editorInfo = EditorInfo()

        // Act: Input view starts receiving focus
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            carLatinIME.onStartInputView(editorInfo, /* restarting= */ false)
        }

        // Assert: QWERTY keyboard is attached to KeyboardView
        assertThat(keyboardView.keyboard).isNotNull()
    }

    // Test for onDestroy

    @Test
    fun testOnDestroy_unregistersUxRestrictionsListenerAndDisconnectsCar() {
        // Arrange: CarLatinIME initialized with mock Car and CarUxRestrictionsManager instances
        val mockCar = mock(Car::class.java)
        val mockUxManager = mock(CarUxRestrictionsManager::class.java)

        carLatinIME.setCar(mockCar)
        carLatinIME.setCarUxRestrictionsManager(mockUxManager)

        // Act: onDestroy is called
        InstrumentationRegistry.getInstrumentation().runOnMainSync { carLatinIME.onDestroy() }

        // Assert: Listener is unregistered, mUxRManager is reset to null, and Car service is
        // disconnected
        verify(mockUxManager).unregisterListener()
        verify(mockCar).disconnect()

        val uxManagerAfterDestroy = carLatinIME.getCarUxRestrictionsManager()
        assertThat(uxManagerAfterDestroy).isNull()
    }

    // Tests for updateKeyboardState(boolean enabled)

    @Test
    fun testUpdateKeyboardState_disabled_showsLockoutView() {
        // Arrange: Lockout view initially present in hierarchy
        val lockoutView = inputView.findViewById<View>(R.id.lockout)

        // Act: Keyboard disabled due to driving restrictions
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            carLatinIME.updateKeyboardState(/* enabled= */ false)
        }

        // Assert: Lockout view becomes visible
        assertThat(lockoutView.visibility).isEqualTo(View.VISIBLE)
    }

    @Test
    fun testUpdateKeyboardState_enabled_hidesLockoutView() {
        // Arrange: Keyboard starts in disabled/lockout state
        val lockoutView = inputView.findViewById<View>(R.id.lockout)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            carLatinIME.updateKeyboardState(/* enabled= */ false)
        }

        // Act: Keyboard is re-enabled when vehicle is parked
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            carLatinIME.updateKeyboardState(/* enabled= */ true)
        }

        // Assert: Lockout view is hidden
        assertThat(lockoutView.visibility).isEqualTo(View.GONE)
    }

    // Test for onCreateInputView()

    @Test
    fun testOnCreateInputView_whenKeyboardDisabled_initializesLockoutViewVisible() {
        // Arrange: Keyboard state set to disabled prior to view creation
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            carLatinIME.updateKeyboardState(/* enabled= */ false)
        }

        // Act: Input view is created
        var inflatedView: View? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            inflatedView = carLatinIME.onCreateInputView()
        }

        // Assert: Inflated lockout view immediately defaults to View.VISIBLE
        val lockoutView = inflatedView?.findViewById<View>(R.id.lockout)
        assertThat(lockoutView?.visibility).isEqualTo(View.VISIBLE)
    }

    // Tests for onEvaluateFullscreenMode()

    @Test
    fun testOnEvaluateFullscreenMode_defaultState_returnsFalse() {
        // Arrange: CarLatinIME instance initialized

        // Act: Evaluate fullscreen mode
        val isFullscreen = carLatinIME.onEvaluateFullscreenMode()

        // Assert: Automotive IME never enters fullscreen mode
        assertThat(isFullscreen).isFalse()
    }

    @Test
    fun testOnEvaluateFullscreenMode_landscapeOrientation_returnsFalse() {
        // Arrange: Apply landscape orientation configuration to context resources
        val originalConfig = Configuration(carLatinIME.resources.configuration)
        val config = Configuration(originalConfig)
        config.orientation = Configuration.ORIENTATION_LANDSCAPE
        carLatinIME.resources.updateConfiguration(config, carLatinIME.resources.displayMetrics)

        try {
            // Act: Evaluate fullscreen mode in landscape orientation
            val isFullscreen = carLatinIME.onEvaluateFullscreenMode()

            // Assert: Automotive IME continues to enforce non-fullscreen mode
            assertThat(isFullscreen).isFalse()
        } finally {
            carLatinIME.resources.updateConfiguration(
                originalConfig,
                carLatinIME.resources.displayMetrics
            )
        }
    }

    @Test
    fun testOnEvaluateFullscreenMode_afterStartInputView_returnsFalse() {
        // Arrange: Input view started with active EditorInfo
        val editorInfo = EditorInfo()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            carLatinIME.onStartInputView(editorInfo, /* restarting= */ false)
        }

        // Act: Evaluate fullscreen mode during active input
        val isFullscreen = carLatinIME.onEvaluateFullscreenMode()

        // Assert: Fullscreen mode remains disabled
        assertThat(isFullscreen).isFalse()
    }
}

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

package com.android.inputmethod.latin.car

import android.content.Context
import android.content.res.Configuration
import android.inputmethodservice.Keyboard
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.MotionEvent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SmallTest
import androidx.test.platform.app.InstrumentationRegistry
import com.android.inputmethod.latin.R
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.anyInt
import org.mockito.Mockito.inOrder
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify

@SmallTest
@RunWith(AndroidJUnit4::class)
class KeyboardViewTest {

    private lateinit var keyboardView: KeyboardView
    private lateinit var keyboard: Keyboard
    private lateinit var mockListener: KeyboardView.OnKeyboardActionListener

    @Before
    fun setUp() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val inflater = LayoutInflater.from(context)
            val root = inflater.inflate(R.layout.input_keyboard, null)
            keyboardView = root.findViewById(R.id.keyboard)

            val configuration = Configuration(context.resources.configuration)
            configuration.setLocale(Locale("en"))
            val localizedContext = context.createConfigurationContext(configuration)
            keyboard =
                Keyboard(
                    localizedContext,
                    localizedContext.resources.getIdentifier(
                        "input_keyboard_layout",
                        "xml",
                        context.packageName,
                    ),
                )
            keyboardView.setKeyboard(keyboard, Locale("en"))

            mockListener = mock(KeyboardView.OnKeyboardActionListener::class.java)
            keyboardView.setOnKeyboardActionListener(mockListener)
        }
    }

    @Test
    fun testOnTouchEvent_actionDownOnKey_triggersOnPressWithCorrectCode() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val firstKey = keyboard.keys[0]
            val keyX = (firstKey.x + firstKey.width / 2).toFloat()
            val keyY = (firstKey.y + firstKey.height / 2).toFloat()

            val now = SystemClock.uptimeMillis()
            val downEvent = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, keyX, keyY, 0)
            keyboardView.onTouchEvent(downEvent)

            verify(mockListener).onPress(firstKey.codes[0])
        }
    }

    @Test
    fun testOnTouchEvent_actionDownOutsideKeyBounds_doesNotTriggerOnPress() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val now = SystemClock.uptimeMillis()
            val outsideEvent =
                MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, -100f, -100f, 0)
            keyboardView.onTouchEvent(outsideEvent)

            verify(mockListener, never()).onPress(anyInt())
        }
    }

    @Test
    fun testOnTouchEvent_actionUp_invokesOnKeyBeforeOnRelease() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val firstKey = keyboard.keys[0]
            val keyX = (firstKey.x + firstKey.width / 2).toFloat()
            val keyY = (firstKey.y + firstKey.height / 2).toFloat()

            val now = SystemClock.uptimeMillis()
            val downEvent = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, keyX, keyY, 0)
            val upEvent = MotionEvent.obtain(now, now + 50, MotionEvent.ACTION_UP, keyX, keyY, 0)

            keyboardView.onTouchEvent(downEvent)
            keyboardView.onTouchEvent(upEvent)

            val inOrderSequence = inOrder(mockListener)
            inOrderSequence.verify(mockListener).onKey(eq(firstKey.codes[0]), any())
            inOrderSequence.verify(mockListener).onRelease(firstKey.codes[0])
        }
    }

    @Test
    fun testOnGenericMotionEvent_actionScroll_triggersStopInputOnListener() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val now = SystemClock.uptimeMillis()
            val scrollEvent = MotionEvent.obtain(now, now, MotionEvent.ACTION_SCROLL, 0f, 0f, 0)
            val handled = keyboardView.onGenericMotionEvent(scrollEvent)

            assertThat(handled).isTrue()
            verify(mockListener).stopInput()
        }
    }

    @Test
    fun testOnHoverEvent_whenTouchExplorationDisabled_returnsTrueWithoutAction() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val now = SystemClock.uptimeMillis()
            val hoverEvent =
                MotionEvent.obtain(now, now, MotionEvent.ACTION_HOVER_ENTER, 10f, 10f, 0)
            val handled = keyboardView.onHoverEvent(hoverEvent)

            assertThat(handled).isTrue()
            verify(mockListener, never()).onPress(anyInt())
        }
    }
}

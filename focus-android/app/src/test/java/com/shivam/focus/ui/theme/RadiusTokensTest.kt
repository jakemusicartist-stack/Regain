package com.shivam.focus.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class RadiusTokensTest {
    @Test
    fun concentricInner_computesOuterMinusPadding_andClampsAt4dp() {
        assertEquals(4.dp, FocusRadii.concentricInner(20.dp, 16.dp))
        assertEquals(12.dp, FocusRadii.concentricInner(24.dp, 12.dp))
        assertEquals(4.dp, FocusRadii.concentricInner(10.dp, 14.dp))
    }
}

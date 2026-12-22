package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OptionalClientIdTest {
    @Test fun missingResourceSkipsLookup() {
        assertNull(optionalClientId(0) { error("missing resources must not be read") })
    }

    @Test fun blankConfigurationDoesNotEnableGoogleLogin() {
        assertNull(optionalClientId(1) { "  " })
        assertEquals("configured", optionalClientId(1) { " configured " })
    }
}

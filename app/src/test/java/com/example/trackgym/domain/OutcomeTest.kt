package com.example.trackgym.domain

import com.example.trackgym.domain.result.Outcome
import org.junit.Assert.assertTrue
import org.junit.Test

class OutcomeTest {
    @Test
    fun success_holdsValue() {
        val outcome: Outcome<Int> = Outcome.Success(42)
        assertTrue(outcome is Outcome.Success && outcome.value == 42)
    }
}

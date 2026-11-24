package com.cauri.core.parsing

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

internal class AccountNumbersTest {
    @Nested
    inner class AccountKey {
        @ParameterizedTest
        @CsvSource(
            "912XXXXXXX83, 912…83",
            "912--483, 912…83",
        )
        fun `should keep the first three and last two digits of a masked number`(masked: String, key: String) {
            // when & then
            accountKey(masked) shouldBe key
        }

        @Test
        fun `should give nothing for a text that is no masked number`() {
            // when & then
            accountKey("ORANGEMONEYCM").shouldBeNull()
        }
    }

    @Nested
    inner class AccountKeyIn {
        @Test
        fun `should find the masked number an account's name holds`() {
            // when & then
            accountKeyIn("UBA UBA 912--483") shouldBe "912…83"
        }

        @Test
        fun `should give nothing for a name without number`() {
            // when & then
            accountKeyIn("UBA").shouldBeNull()
        }
    }
}

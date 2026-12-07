package com.example.concertx.util

import java.security.SecureRandom

object OtpGenerator {

    private const val CODE_LENGTH = 6
    private val random = SecureRandom()

    fun generate(): String = buildString {
        repeat(CODE_LENGTH) { append(random.nextInt(10)) }
    }
}

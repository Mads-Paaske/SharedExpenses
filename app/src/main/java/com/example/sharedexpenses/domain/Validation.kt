package com.example.sharedexpenses.domain

/** Inline form validation for log in, create profile and edit profile (S-02, S-03, S-16). Plain Kotlin, unit tested. */
object Validation {
    private val EMAIL = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""")
    const val MIN_PASSWORD_LENGTH = 6

    fun isValidName(name: String): Boolean = name.trim().length >= 2

    fun isValidEmail(email: String): Boolean = EMAIL.matches(email.trim())

    /** Digits, spaces, "+" and "-" only, with 8-15 digits. */
    fun isValidPhone(phone: String): Boolean =
        phone.trim().all { it.isDigit() || it in "+ -" } && phone.count { it.isDigit() } in 8..15

    fun isValidPassword(password: String): Boolean = password.length >= MIN_PASSWORD_LENGTH
}

/** true = this field has an error. */
data class ProfileFieldErrors(
    val name: Boolean = false,
    val email: Boolean = false,
    val phone: Boolean = false,
    val password: Boolean = false,
) {
    val any: Boolean get() = name || email || phone || password
}

fun validateProfile(name: String, email: String, phone: String, password: String? = null) = ProfileFieldErrors(
    name = !Validation.isValidName(name),
    email = !Validation.isValidEmail(email),
    phone = !Validation.isValidPhone(phone),
    // null = the form has no password field (edit profile)
    password = password != null && !Validation.isValidPassword(password),
)

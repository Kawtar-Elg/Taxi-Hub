package com.taxihub.models

data class DriverInfo(
    val name: String,
    val age: String,
    val license: String,
    val experience: String,
    val phone: String,
    val rating: String
) {
    fun toQRString(): String {
        return """
            Driver: $name
            Age: $age
            License: $license
            Experience: $experience
            Phone: $phone
            Rating: $rating
        """.trimIndent()
    }
}

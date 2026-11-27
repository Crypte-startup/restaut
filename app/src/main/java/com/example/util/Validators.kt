package com.example.util

object Validators {
    private val congoPhoneRegex = Regex("^\\+243[89][0-9]{8}$")
    private val otpRegex = Regex("^[0-9]{6}$")
    private val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    /**
     * Normalizes DRC numbers into strict +243XXXXXXXXX E.164 format.
     * Supports user inputs like "+243 81 234 56 78", "0812345678", "243812345678", or "812345678".
     */
    fun normalizeCongoPhone(raw: String): String {
        val digitsOnly = raw.filter { it.isDigit() }
        return when {
            raw.trim().startsWith("+243") && digitsOnly.startsWith("243") -> "+$digitsOnly"
            digitsOnly.startsWith("243") && digitsOnly.length == 12 -> "+$digitsOnly"
            digitsOnly.startsWith("0") && digitsOnly.length == 10 -> "+243${digitsOnly.drop(1)}"
            digitsOnly.length == 9 && (digitsOnly.startsWith("8") || digitsOnly.startsWith("9")) -> "+243$digitsOnly"
            else -> raw.trim().replace(" ", "").replace("-", "")
        }
    }

    fun isValidCongoPhone(raw: String): Boolean {
        val normalized = normalizeCongoPhone(raw)
        return congoPhoneRegex.matches(normalized)
    }

    fun validateCongoPhoneError(raw: String): String? {
        if (raw.isBlank()) return "Veuillez saisir votre numéro de téléphone."
        val normalized = normalizeCongoPhone(raw)
        if (!normalized.startsWith("+243")) {
            return "Le numéro doit commencer par l'indicatif +243 (RDC)."
        }
        if (!congoPhoneRegex.matches(normalized)) {
            return "Numéro congolais invalide (ex. +243 81 234 56 78)."
        }
        return null
    }

    fun validateOtpError(otp: String): String? {
        val trimmed = otp.trim()
        if (trimmed.isEmpty()) return "Veuillez saisir le code OTP à 6 chiffres."
        if (!otpRegex.matches(trimmed)) return "Le code OTP doit contenir exactement 6 chiffres."
        return null
    }

    fun validateFullNameError(name: String): String? {
        val trimmed = name.trim()
        if (trimmed.length < 2) return "Veuillez entrer votre nom complet (min. 2 caractères)."
        return null
    }

    fun validateEmailError(email: String): String? {
        val trimmed = email.trim()
        if (trimmed.isEmpty()) return null // Email is optional in phone-first onboarding
        if (!emailRegex.matches(trimmed)) return "Adresse e-mail invalide."
        return null
    }

    fun validateLikasiAddressError(
        neighborhood: String,
        avenue: String,
        landmark: String,
        phone: String
    ): String? {
        if (neighborhood.isBlank()) return "Veuillez indiquer le quartier à Likasi."
        if (landmark.isBlank() && avenue.isBlank()) {
            return "Indiquez une avenue ou un point de repère pour faciliter la livraison."
        }
        if (phone.isNotBlank() && !isValidCongoPhone(phone)) {
            return "Numéro de contact invalide (+243...)."
        }
        return null
    }
}

package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.example.domain.model.Order
import com.example.domain.model.SupportConfig
import com.example.domain.model.User

object SupportWhatsAppHelper {

    fun normalizeWhatsAppDigits(whatsappNumber: String): String {
        val digits = whatsappNumber.filter { it.isDigit() }
        if (digits.isBlank()) return ""
        return when {
            digits.startsWith("00") && digits.length > 2 -> digits.drop(2)
            digits.startsWith("0") && digits.length > 1 -> "243${digits.drop(1)}"
            else -> digits
        }
    }

    fun buildSupportMessage(
        order: Order?,
        user: User? = null
    ): String {
        if (order == null) {
            return buildString {
                append("Bonjour l'équipe support CRYPTY (Likasi),")
                append("\nJ'ai besoin d'assistance concernant mon compte ou ma commande.")
                if (user != null) {
                    append("\n• Client : ${user.fullName} (${user.phoneNumber})")
                }
            }
        }
        return buildString {
            append("Bonjour l'équipe support CRYPTY (Likasi),")
            append("\nJ'ai besoin d'assistance SAV pour ma commande :")
            append("\n• Numéro de commande : ${order.reference}")
            append("\n• Restaurant : ${order.restaurantName}")
            append("\n• Statut actuel : ${order.orderStatus.labelFr}")
            if (order.deliveryAddress.neighborhood.isNotBlank()) {
                append("\n• Quartier (Likasi) : ${order.deliveryAddress.neighborhood}")
            }
            if (user != null) {
                append("\n• Client : ${user.fullName} (${user.phoneNumber})")
            }
        }
    }

    fun buildWhatsAppUri(whatsappNumber: String, message: String): Uri {
        val cleanDigits = normalizeWhatsAppDigits(whatsappNumber)
        val encodedText = Uri.encode(message)
        return if (cleanDigits.isNotBlank()) {
            Uri.parse("https://wa.me/$cleanDigits?text=$encodedText")
        } else {
            Uri.parse("https://wa.me/?text=$encodedText")
        }
    }

    fun buildCandidateIntents(
        supportConfig: SupportConfig,
        message: String
    ): List<Intent> {
        val cleanDigits = normalizeWhatsAppDigits(supportConfig.whatsappNumber)
        val waUri = buildWhatsAppUri(supportConfig.whatsappNumber, message)
        return if (cleanDigits.isNotBlank()) {
            listOf(
                Intent(Intent.ACTION_VIEW, waUri).apply { `package` = "com.whatsapp" },
                Intent(Intent.ACTION_VIEW, waUri).apply { `package` = "com.whatsapp.w4b" },
                Intent(Intent.ACTION_VIEW, waUri)
            )
        } else {
            val sendBase = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            listOf(
                Intent(sendBase).apply { `package` = "com.whatsapp" },
                Intent(sendBase).apply { `package` = "com.whatsapp.w4b" },
                Intent(Intent.ACTION_VIEW, waUri),
                Intent.createChooser(sendBase, "Contacter le support CRYPTY via WhatsApp")
            )
        }
    }

    fun openWhatsAppSupport(
        context: Context,
        supportConfig: SupportConfig = SupportConfig(whatsappNumber = BuildConfig.SUPPORT_WHATSAPP),
        order: Order? = null,
        user: User? = null
    ): Result<String> = runCatching {
        val message = buildSupportMessage(order, user)
        val candidates = buildCandidateIntents(supportConfig, message)
        var launched = false
        var lastError: Throwable? = null
        for (intent in candidates) {
            try {
                context.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                launched = true
                break
            } catch (e: ActivityNotFoundException) {
                lastError = e
            }
        }
        if (!launched) {
            throw (lastError ?: ActivityNotFoundException("Aucune application WhatsApp ou navigateur disponible."))
        }
        message
    }
}

package com.example.tempmail

enum class TempMailProvider(
    val id: String,
    val label: String,
    val baseUrl: String
) {
    MAIL_TM(
        id = "mail_tm",
        label = "Mail.tm",
        baseUrl = "https://api.mail.tm"
    ),
    MAIL_GW(
        id = "mail_gw",
        label = "Mail.gw",
        baseUrl = "https://api.mail.gw"
    );

    companion object {
        fun fromId(id: String?): TempMailProvider =
            entries.firstOrNull { it.id == id } ?: MAIL_TM
    }
}

data class TempMailAccount(
    val id: String,
    val address: String,
    val password: String,
    val token: String,
    val provider: TempMailProvider,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class TempMailMessage(
    val id: String,
    val fromName: String,
    val fromAddress: String,
    val subject: String,
    val intro: String,
    val textBody: String,
    val seen: Boolean,
    val createdAt: String,
    val detectedOtp: String?
)

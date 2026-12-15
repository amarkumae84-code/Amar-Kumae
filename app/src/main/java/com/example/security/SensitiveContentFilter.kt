package com.example.security

object SensitiveContentFilter {
    private val forbiddenPatterns = listOf(
        Regex("\\bpassword\\b\\s*[:=]", RegexOption.IGNORE_CASE),
        Regex("\\bपासवर्ड\\b"),
        Regex("\\botp\\b\\s*[:=]?\\s*\\d{4,8}", RegexOption.IGNORE_CASE),
        Regex("\\bpin\\b\\s*[:=]\\s*\\d{4,8}", RegexOption.IGNORE_CASE),
        Regex("AIza[0-9A-Za-z\\-_]{20,}"),
        Regex("sk-[0-9A-Za-z]{20,}"),
        Regex("ghp_[0-9A-Za-z]{20,}"),
        Regex("-----BEGIN (RSA |EC |OPENSSH )?PRIVATE KEY-----"),
        Regex("\\bbearer\\s+[A-Za-z0-9\\-._~+/]+=*", RegexOption.IGNORE_CASE)
    )

    fun containsSensitiveSecret(text: String): Boolean {
        return forbiddenPatterns.any { it.containsMatchIn(text) }
    }

    fun validateForMemory(title: String, content: String): Result<Unit> {
        if (title.isBlank()) {
            return Result.failure(IllegalArgumentException("Memory title cannot be empty."))
        }
        if (content.isBlank()) {
            return Result.failure(IllegalArgumentException("Memory content cannot be empty."))
        }
        if (containsSensitiveSecret(title) || containsSensitiveSecret(content)) {
            return Result.failure(
                SecurityException("Passwords, OTPs, API keys, and auth tokens cannot be stored as ordinary memories.")
            )
        }
        return Result.success(Unit)
    }
}

package com.example.smart_campus.model

// Match backend/src/utils/account.js. The server owns the domain allowlist.
private val emailAtom = Regex("""[a-z0-9!#$%&'*+/=?^_`{|}~-]+""")
private val domainLabel = Regex("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
private val topLevelDomain = Regex("[a-z]{2,63}")

internal fun normalizeAccountEmail(raw: String?): String? {
    val text = raw?.trim() ?: return null
    if (text.length > 254 || text.any { it !in '!'..'~' }) return null
    val email = text.lowercase()
    val at = email.indexOf('@')
    if (at !in 1..64 || at != email.lastIndexOf('@')) return null
    if (!email.substring(0, at).split('.').all(emailAtom::matches)) return null
    val domain = email.substring(at + 1).split('.')
    if (domain.size < 2 || !topLevelDomain.matches(domain.last()) || !domain.all(domainLabel::matches)) return null
    return email
}

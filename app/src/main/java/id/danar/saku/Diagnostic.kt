package id.danar.saku

import java.io.IOException

fun endpoint(path:String) = when(path) {
    "/auth/v1/token?grant_type=password" -> "/auth/v1/token (login)"
    "/auth/v1/token?grant_type=refresh_token" -> "/auth/v1/token (refresh)"
    else -> path.substringBefore('?')
}

fun safeCode(value:String) = value.takeIf { it.matches(Regex("[a-zA-Z0-9_]{1,60}")) }.orEmpty()

class ApiFailure(val status:Int, val code:String, val retry:Long?) : IOException(
    when(code) {
        "over_email_send_rate_limit" -> "Batas pengiriman email tercapai. Gunakan email terakhir atau tunggu sebelum meminta lagi."
        "email_not_confirmed" -> "Email belum dikonfirmasi. Gunakan email terbaru atau minta kirim ulang."
        "otp_expired", "otp_disabled_or_expired" -> "Kode atau tautan salah atau kedaluwarsa. Gunakan email terbaru."
        "invalid_credentials" -> "Email atau kata sandi salah."
        "weak_password" -> "Gunakan kata sandi yang lebih kuat."
        else -> if(status==429) "Terlalu banyak permintaan. Tunggu sebelum mencoba lagi." else "Permintaan gagal. Periksa data akun."
    } + (retry?.let { " Coba lagi setelah $it detik." } ?: "") + " (HTTP $status)"
)

fun validOtp(code:String) = code.length in 6..10 && code.all { it in '0'..'9' }

fun remainingSeconds(deadline:Long, now:Long):Long =
    ((deadline-now).coerceAtLeast(0L)+999)/1000

// Never navigate to a pasted URL or follow its redirect_to value.
internal const val base = "https://mmzotwbdofqijfyrzsck.supabase.co"
fun signupHash(input:String):String? {
    if(input.length !in 40..4096 || !input.startsWith("$base/auth/v1/verify?")) return null
    val uri=runCatching { java.net.URI(input) }.getOrNull() ?: return null
    if(uri.rawFragment!=null) return null
    val parts=uri.rawQuery.split('&')
    if(parts.filter { it.startsWith("type=") }.singleOrNull()!="type=signup") return null
    return parts.filter { it.startsWith("token=") }.singleOrNull()
        ?.removePrefix("token=")?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{32,256}")) }
}

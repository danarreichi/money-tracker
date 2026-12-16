package id.danar.saku

import java.io.IOException

fun endpoint(path:String) = when(path) {
    "/auth/v1/token?grant_type=password" -> "/auth/v1/token (login)"
    "/auth/v1/token?grant_type=refresh_token" -> "/auth/v1/token (refresh)"
    else -> path.substringBefore('?')
}

fun safeCode(value:String) = value.takeIf { it.matches(Regex("[a-zA-Z0-9_]{1,60}")) }.orEmpty()

class ApiFailure(status:Int, code:String, retry:Long?) : IOException(
    when(code) {
        "over_email_send_rate_limit" -> "Batas pengiriman email tercapai. Cek inbox atau spam untuk tautan konfirmasi sebelumnya. Setelah konfirmasi, pilih Masuk."
        "email_not_confirmed" -> "Email belum dikonfirmasi. Buka tautan di inbox atau spam, lalu pilih Masuk."
        "invalid_credentials" -> "Email atau kata sandi salah."
        "weak_password" -> "Gunakan kata sandi yang lebih kuat."
        else -> if(status==429) "Terlalu banyak permintaan. Tunggu sebelum mencoba lagi." else "Permintaan gagal. Periksa data akun."
    } + (retry?.let { " Coba lagi setelah $it detik." } ?: "") + " (HTTP $status)"
)

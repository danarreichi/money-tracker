package id.danar.saku

const val ERASE="⌫"
fun enterDigits(current:String,key:String,replace:Boolean=false):String {
    if(key==ERASE) return current.dropLast(1)
    if(key.isEmpty() || !key.all { it in '0'..'9' }) return current
    val digits=((if(replace) "" else current)+key).trimStart('0').ifEmpty {"0"}
    return if(digits.length<=12) digits else current
}

fun amountLabel(digits:String):String = "Rp"+digits.ifEmpty {"0"}.reversed().chunked(3).joinToString(".").reversed()

fun difference(income:String,part:String):String {
    val value=income.toLongOrNull() ?: return ""
    return (value-(part.toLongOrNull()?:0L)).takeIf {it>=0}?.toString().orEmpty()
}

fun dropLastLetter(text:String):String =
    if(text.isEmpty()) text else text.substring(0,text.offsetByCodePoints(text.length,-1))

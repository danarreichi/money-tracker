package id.danar.saku

// Supabase IDs are UUIDs. This identifier belongs only to the device.
const val DEVICE = "device"
fun ledgerFor(uid:String) = uid.ifBlank { DEVICE }
fun canSync(ledger:String, uid:String) = uid.isNotBlank() && ledger != DEVICE && ledger == uid

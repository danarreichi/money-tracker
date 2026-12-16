package id.danar.saku

data class Budget(val available: Long, val tomorrow: Long?, val balance: Long)

fun budget(limit: Long, prior: Long, today: Long, days: Int): Budget {
    require(days > 0)
    val opening = limit - prior
    val balance = opening - today
    return Budget(opening.coerceAtLeast(0) / days - today,
        if (days == 1) null else balance.coerceAtLeast(0) / (days - 1), balance)
}

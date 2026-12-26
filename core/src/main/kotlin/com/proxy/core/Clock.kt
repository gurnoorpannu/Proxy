package com.proxy.core

import java.util.Locale

/** Minutes and seconds, such as 1:07. */
fun clock(millis: Long): String =
    String.format(Locale.ROOT, "%d:%02d", millis / 60_000, millis / 1000 % 60)

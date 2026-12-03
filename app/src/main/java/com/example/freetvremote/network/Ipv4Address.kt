package com.example.freetvremote.network

internal fun isValidIpv4Address(value: String): Boolean {
    val octets = value.split('.')
    return octets.size == 4 && octets.all { octet ->
        octet.isNotEmpty() &&
            octet.all { it in '0'..'9' } &&
            octet.toIntOrNull()?.let { it in 0..255 } == true
    }
}

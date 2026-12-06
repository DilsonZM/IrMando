package com.dilson.remoteir.data.serialization

import kotlinx.serialization.json.Json

/** Configuración única de JSON, tolerante a campos desconocidos. */
object AppJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
        isLenient = true
        explicitNulls = false
    }
}

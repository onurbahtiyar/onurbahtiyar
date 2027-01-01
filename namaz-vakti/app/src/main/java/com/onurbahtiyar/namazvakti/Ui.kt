package com.onurbahtiyar.namazvakti

import android.content.Context
import android.content.res.Configuration

/**
 * Yazılar zaten çok büyük; telefonun yazı boyutu da en üstteyse satırlar ekrana sığmaz
 * ve saatler kesilir. Bu yüzden ek büyütme %30 ile sınırlanır.
 */
fun Context.withReadableFont(): Context {
    val config = Configuration(resources.configuration)
    if (config.fontScale in 1f..1.3f) return this
    config.fontScale = config.fontScale.coerceIn(1f, 1.3f)
    return createConfigurationContext(config)
}

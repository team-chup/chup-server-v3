package team.themoment.thup.global.util

import java.net.URI
import java.net.URISyntaxException

/** 화면에 링크로 노출되는 주소에 javascript: 같은 스킴이 저장되지 않도록 http(s) 주소인지 확인한다. */
object HttpUrlValidator {
    fun isHttpUrl(url: String): Boolean =
        try {
            val uri = URI(url)
            (uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)) &&
                !uri.host.isNullOrBlank()
        } catch (e: URISyntaxException) {
            false
        }
}

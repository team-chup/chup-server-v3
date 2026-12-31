package team.themoment.thup.domain.externaljob.client

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "external-job")
data class ExternalJobProperties(
    val saramin: Saramin = Saramin(),
) {
    data class Saramin(
        val accessKey: String? = null,
        val baseUrl: String = "https://oapi.saramin.co.kr",
    ) {
        // 로그에 인증키가 남지 않게 한다
        override fun toString(): String = "Saramin(baseUrl=$baseUrl)"
    }
}

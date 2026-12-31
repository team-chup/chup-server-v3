package team.themoment.thup.domain.externaljob.client

import org.springframework.stereotype.Component
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform

@Component
class ExternalJobClients(
    clients: List<ExternalJobClient>,
) {
    private val clientByPlatform = clients.associateBy { it.platform }

    /** 연동이 구현되어 있고 인증키도 설정된 플랫폼의 클라이언트. 수집할 수 없으면 null을 반환한다. */
    fun findAvailable(platform: ExternalPlatform): ExternalJobClient? = clientByPlatform[platform]?.takeIf { it.isAvailable }
}

package team.themoment.thup.domain.externaljob.dto

import team.themoment.thup.domain.externaljob.entity.ExternalJobSettingJpaEntity
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import java.time.LocalDateTime

data class ExternalJobSettingResponse(
    val platform: ExternalPlatform,
    // 연동이 준비되어 수집을 켤 수 있는지 여부
    val available: Boolean,
    val enabled: Boolean,
    val keywords: List<String>,
    val jobCodes: List<String>,
    val regionCodes: List<String>,
    val entryLevel: Boolean,
    val intern: Boolean,
    val intervalHours: Int,
    val notifyDiscord: Boolean,
    // 설정을 저장한 적이 없으면 null
    val updatedAt: LocalDateTime?,
) {
    companion object {
        fun of(
            platform: ExternalPlatform,
            available: Boolean,
            setting: ExternalJobSettingJpaEntity?,
        ): ExternalJobSettingResponse =
            ExternalJobSettingResponse(
                platform = platform,
                available = available,
                enabled = setting?.enabled ?: false,
                keywords = setting?.keywords.orEmpty(),
                jobCodes = setting?.jobCodes.orEmpty(),
                regionCodes = setting?.regionCodes.orEmpty(),
                entryLevel = setting?.entryLevel ?: false,
                intern = setting?.intern ?: false,
                intervalHours = setting?.intervalHours ?: ExternalJobSettingJpaEntity.DEFAULT_INTERVAL_HOURS,
                notifyDiscord = setting?.notifyDiscord ?: false,
                updatedAt = setting?.updatedAt,
            )
    }
}

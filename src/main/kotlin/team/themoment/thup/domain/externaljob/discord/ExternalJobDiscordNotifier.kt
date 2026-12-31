package team.themoment.thup.domain.externaljob.discord

import org.springframework.stereotype.Component
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.global.discord.DiscordEmbed
import team.themoment.thup.global.discord.DiscordProperties
import team.themoment.thup.global.discord.DiscordWebhookClient

/** 한 번에 여러 건이 수집되므로 공고마다 보내지 않고 수집 한 번에 하나로 묶어 알린다. */
@Component
class ExternalJobDiscordNotifier(
    private val client: DiscordWebhookClient,
    private val properties: DiscordProperties,
) {
    fun notifyCollected(
        platform: ExternalPlatform,
        createdCount: Int,
    ) {
        client.send(
            properties.jobWebhookUrl,
            DiscordEmbed(
                title = "🌐 ${labelOf(platform)}에서 새 채용 공고 ${createdCount}건을 가져왔어요!",
                description = null,
                url = properties.clientJobsUrl,
                color = null,
                fields = listOf(DiscordEmbed.Field.of("🔗 링크", "[채용 공고 바로가기](${properties.clientJobsUrl})")),
                footer = DiscordEmbed.Footer("[${properties.envLabel}]"),
                timestamp = null,
            ),
        )
    }

    private fun labelOf(platform: ExternalPlatform): String =
        when (platform) {
            ExternalPlatform.JOBKOREA -> "잡코리아"
            ExternalPlatform.WANTED -> "원티드"
            ExternalPlatform.SARAMIN -> "사람인"
            ExternalPlatform.ETC -> "기타 플랫폼"
        }
}

package team.themoment.thup.domain.program.service

import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionalEventListener
import team.themoment.thup.global.discord.DiscordEmbed
import team.themoment.thup.global.discord.DiscordProperties
import team.themoment.thup.global.discord.DiscordWebhookClient
import java.time.LocalDateTime

data class ProgramCreated(
    val id: Long,
    val title: String,
    val startAt: LocalDateTime,
    val capacity: Int,
)

@Component
class ProgramDiscordNotifier(
    private val client: DiscordWebhookClient,
    private val properties: DiscordProperties,
) {
    @TransactionalEventListener
    fun notifyCreated(event: ProgramCreated) {
        val url = properties.clientProgramsUrl?.trimEnd('/')?.let { "$it/${event.id}" }
        client.send(
            properties.jobWebhookUrl,
            DiscordEmbed(
                title = "취업 프로그램 등록 · ${event.title}",
                description = null,
                url = url,
                color = null,
                fields =
                    listOf(
                        DiscordEmbed.Field.of("진행 일시", event.startAt.toString().replace('T', ' ')),
                        DiscordEmbed.Field.of("정원", "${event.capacity}명"),
                    ),
                footer = DiscordEmbed.Footer(properties.envLabel),
                timestamp = null,
            ),
        )
    }
}

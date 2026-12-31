package team.themoment.thup.domain.externaljob.dto

import team.themoment.thup.domain.externaljob.entity.ExternalJobCollectionJpaEntity
import team.themoment.thup.domain.externaljob.entity.constant.CollectionStatus
import team.themoment.thup.domain.externaljob.entity.constant.CollectionTrigger
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import java.time.LocalDateTime

data class ExternalJobCollectionResponse(
    val id: Long?,
    val platform: ExternalPlatform,
    val trigger: CollectionTrigger,
    val status: CollectionStatus,
    val startedAt: LocalDateTime,
    // 수집 중이면 null
    val finishedAt: LocalDateTime?,
    val createdCount: Int,
    val updatedCount: Int,
    val closedCount: Int,
    val failedCount: Int,
    // 중단되지 않았으면 null
    val errorMessage: String?,
) {
    companion object {
        fun from(collection: ExternalJobCollectionJpaEntity): ExternalJobCollectionResponse =
            ExternalJobCollectionResponse(
                id = collection.id,
                platform = collection.platform,
                trigger = collection.trigger,
                status = collection.status,
                startedAt = collection.startedAt,
                finishedAt = collection.finishedAt,
                createdCount = collection.createdCount,
                updatedCount = collection.updatedCount,
                closedCount = collection.closedCount,
                failedCount = collection.failedCount,
                errorMessage = collection.errorMessage,
            )
    }
}

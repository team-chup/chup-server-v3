package team.themoment.thup.domain.externaljob.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.Table
import team.themoment.thup.domain.externaljob.entity.constant.CollectionStatus
import team.themoment.thup.domain.externaljob.entity.constant.CollectionTrigger
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import java.time.LocalDateTime

/** 외부 공고 수집 이력. 실행할 때마다 한 행을 남긴다. */
@Entity
@Table(
    name = "tb_external_job_collection",
    indexes = [Index(name = "idx_external_job_collection_platform", columnList = "platform, id")],
)
class ExternalJobCollectionJpaEntity(
    @Enumerated(EnumType.STRING)
    @Column(name = "platform", nullable = false, columnDefinition = "VARCHAR(20) NOT NULL")
    var platform: ExternalPlatform,
    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, columnDefinition = "VARCHAR(20) NOT NULL")
    var trigger: CollectionTrigger,
    @Column(name = "started_at", nullable = false)
    var startedAt: LocalDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "VARCHAR(20) NOT NULL")
    var status: CollectionStatus = CollectionStatus.RUNNING
        protected set

    @Column(name = "finished_at")
    var finishedAt: LocalDateTime? = null
        protected set

    @Column(name = "created_count", nullable = false)
    var createdCount: Int = 0
        protected set

    @Column(name = "updated_count", nullable = false)
    var updatedCount: Int = 0
        protected set

    // 원문이 내려가 마감한 공고 수
    @Column(name = "closed_count", nullable = false)
    var closedCount: Int = 0
        protected set

    @Column(name = "failed_count", nullable = false)
    var failedCount: Int = 0
        protected set

    // 관리자에게 보여줄 중단 사유. 외부 응답 본문이나 요청 주소는 담지 않는다
    @Column(name = "error_message", length = 255)
    var errorMessage: String? = null
        protected set

    fun finish(
        counts: Counts,
        errorMessage: String?,
        finishedAt: LocalDateTime,
    ) {
        createdCount = counts.created
        updatedCount = counts.updated
        closedCount = counts.closed
        failedCount = counts.failed
        this.errorMessage = errorMessage
        this.finishedAt = finishedAt
        status = if (errorMessage == null) CollectionStatus.SUCCESS else CollectionStatus.FAILED
    }

    data class Counts(
        val created: Int = 0,
        val updated: Int = 0,
        val closed: Int = 0,
        val failed: Int = 0,
    )
}

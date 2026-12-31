package team.themoment.thup.domain.externaljob.entity

import jakarta.persistence.Column
import jakarta.persistence.Convert
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import jakarta.persistence.UniqueConstraint
import org.hibernate.annotations.UpdateTimestamp
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.user.entity.UserJpaEntity
import java.time.LocalDateTime

/** 플랫폼별 외부 공고 수집 설정. 저장한 적 없는 플랫폼은 행이 없고 꺼진 것으로 본다. */
@Entity
@Table(
    name = "tb_external_job_setting",
    uniqueConstraints = [UniqueConstraint(name = "uq_external_job_setting_platform", columnNames = ["platform"])],
)
class ExternalJobSettingJpaEntity(
    @Enumerated(EnumType.STRING)
    @Column(name = "platform", nullable = false, columnDefinition = "VARCHAR(20) NOT NULL")
    var platform: ExternalPlatform,
    // 마지막으로 설정을 저장한 관리자. 자동 수집한 공고의 등록자로도 쓴다
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by_id", nullable = false)
    var updatedBy: UserJpaEntity,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @Column(name = "enabled", nullable = false)
    var enabled: Boolean = false
        protected set

    @Convert(converter = StringListConverter::class)
    @Column(name = "keywords", nullable = false, length = 600)
    var keywords: List<String> = emptyList()
        protected set

    // 직무·지역은 플랫폼마다 코드 체계가 달라 해당 플랫폼의 코드를 그대로 저장한다
    @Convert(converter = StringListConverter::class)
    @Column(name = "job_codes", nullable = false, length = 200)
    var jobCodes: List<String> = emptyList()
        protected set

    @Convert(converter = StringListConverter::class)
    @Column(name = "region_codes", nullable = false, length = 200)
    var regionCodes: List<String> = emptyList()
        protected set

    @Column(name = "entry_level", nullable = false)
    var entryLevel: Boolean = false
        protected set

    @Column(name = "intern", nullable = false)
    var intern: Boolean = false
        protected set

    @Column(name = "interval_hours", nullable = false)
    var intervalHours: Int = DEFAULT_INTERVAL_HOURS
        protected set

    @Column(name = "notify_discord", nullable = false)
    var notifyDiscord: Boolean = false
        protected set

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime? = null
        protected set

    fun update(
        updatedBy: UserJpaEntity,
        enabled: Boolean,
        keywords: List<String>,
        jobCodes: List<String>,
        regionCodes: List<String>,
        entryLevel: Boolean,
        intern: Boolean,
        intervalHours: Int,
        notifyDiscord: Boolean,
    ) {
        this.updatedBy = updatedBy
        this.enabled = enabled
        this.keywords = keywords
        this.jobCodes = jobCodes
        this.regionCodes = regionCodes
        this.entryLevel = entryLevel
        this.intern = intern
        this.intervalHours = intervalHours
        this.notifyDiscord = notifyDiscord
    }

    companion object {
        const val DEFAULT_INTERVAL_HOURS = 24
    }
}
